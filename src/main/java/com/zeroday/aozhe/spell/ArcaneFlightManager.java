package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 精良-奥法飞行运行时：
 * - 等级 15 自动解锁（精良品质、Lv.1 不可升级）；
 * - 释放切换：开启时授予临时飞行能力，再次释放关闭并恢复原有飞行权限；
 * - 只有实际处于飞行状态时才累计连续飞行时间并按秒扣蓝，落地/不飞行时计时清零且不扣蓝；
 * - 连续飞行每满 1 秒扣一次：基础 20；达到 5 分钟 +20；10 分钟再 +20；15 分钟再 +2% 最大法力；
 * - 法力不足、死亡、退出、服务器停止或模式切换导致不再允许飞行时自动关闭并恢复能力。
 */
public final class ArcaneFlightManager {
	public static final int UNLOCK_LEVEL = 15;
	public static final double BASE_MANA_PER_SECOND = 20.0;
	public static final double EXTRA_MANA_PER_STEP = 20.0;
	public static final double LATE_MANA_PERCENT_PER_SECOND = 2.0;
	public static final long STEP_ONE_TICKS = 5L * 60L * 20L;
	public static final long STEP_TWO_TICKS = 10L * 60L * 20L;
	public static final long STEP_THREE_TICKS = 15L * 60L * 20L;
	public static final long TICKS_PER_SECOND = 20L;

	private static final Map<UUID, FlightState> ACTIVE = new HashMap<>();

	private ArcaneFlightManager() {
	}

	private static final class FlightState {
		private final ServerPlayer player;
		private final boolean hadFlightBefore;
		private long continuousFlightTicks;

		private FlightState(ServerPlayer player, boolean hadFlightBefore) {
			this.player = player;
			this.hadFlightBefore = hadFlightBefore;
		}
	}

	private enum DisableReason {
		TOGGLED_OFF,
		NO_MANA,
		SILENT
	}

	/** 连续飞行时长的纯计算：飞行中 +1 tick，落地/不飞行立即清零。 */
	public static long advanceFlightTicks(long currentTicks, boolean activelyFlying) {
		if (!activelyFlying) {
			return 0L;
		}
		long safe = Math.max(0L, currentTicks);
		return safe >= Long.MAX_VALUE - 1L ? Long.MAX_VALUE : safe + 1L;
	}

	/** 每满 1 秒（20t）结算一次法力消耗。 */
	public static boolean shouldChargeThisTick(long continuousFlightTicks) {
		return continuousFlightTicks > 0L && continuousFlightTicks % TICKS_PER_SECOND == 0L;
	}

	/**
	 * 本次每秒耗蓝：20 +（达到 5 分钟 +20）+（达到 10 分钟 +20）+（达到 15 分钟 + 2% 最大法力）。
	 * 2% 以施法者的最大法力为基数；所有档位加法叠加。
	 */
	public static double manaDrainPerSecond(long continuousFlightTicks, double maxMana) {
		double drain = BASE_MANA_PER_SECOND;
		if (continuousFlightTicks >= STEP_ONE_TICKS) {
			drain += EXTRA_MANA_PER_STEP;
		}
		if (continuousFlightTicks >= STEP_TWO_TICKS) {
			drain += EXTRA_MANA_PER_STEP;
		}
		if (continuousFlightTicks >= STEP_THREE_TICKS) {
			double safeMaxMana = Double.isFinite(maxMana) ? Math.max(0.0, maxMana) : 0.0;
			drain += safeMaxMana * LATE_MANA_PERCENT_PER_SECOND / 100.0;
		}
		return drain;
	}

	/**
	 * 结算刚刚结束的这一秒（在 continuousFlightTicks 为 20 的倍数时调用）：
	 * 使用该秒开始时刻的连续飞行时长选档，避免 5/10/15 分钟整点的前一秒被提前按更高档扣蓝。
	 */
	public static double drainForSecondEndingAt(long continuousFlightTicks, double maxMana) {
		return manaDrainPerSecond(Math.max(0L, continuousFlightTicks - 1L), maxMana);
	}

	public static boolean isUnlockLevel(int playerLevel) {
		return playerLevel >= UNLOCK_LEVEL;
	}

	public static boolean shouldAutoLearn(int playerLevel, boolean alreadyLearned) {
		return !alreadyLearned && isUnlockLevel(playerLevel);
	}

	public static boolean isActive(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		FlightState state = ACTIVE.get(player.getUUID());
		return state != null && state.player == player;
	}

	/** 等级达标时自动学习精良品质的奥法飞行；只发放一次，等级下降不会回收。 */
	public static boolean grantIfEligible(ServerPlayer player) {
		if (player == null || !shouldAutoLearn(AozheLevelService.data(player).level,
				AozheLevelService.hasLearnedSpell(player, ArcaneFlightSpell.ID.toString()))) {
			return false;
		}
		if (!AozheLevelService.learnSpell(player, ArcaneFlightSpell.ID.toString(), WandQuality.FINE)) {
			return false;
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_flight.unlocked", UNLOCK_LEVEL));
		if (player.level() instanceof ServerLevel level) {
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
					SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.35F);
		}
		return true;
	}

	/** 切换奥法飞行：返回切换后的状态（true=已开启，false=已关闭）；无法切换时返回 null。 */
	public static Boolean toggle(ServerPlayer player) {
		if (player == null || !player.isAlive() || !(player.level() instanceof ServerLevel level)) {
			return null;
		}
		if (isActive(player)) {
			deactivate(player.getUUID(), DisableReason.TOGGLED_OFF);
			return Boolean.FALSE;
		}
		// 创造/旁观的原生飞行权限不纳入“原有权限”快照：若之后切回生存，关闭效果时不应继续保留飞行。
		boolean hadFlight = player.getAbilities().mayfly && !player.isCreative() && !player.isSpectator();
		FlightState state = new FlightState(player, hadFlight);
		ACTIVE.put(player.getUUID(), state);
		player.getAbilities().mayfly = true;
		player.onUpdateAbilities();
		double cost = manaDrainPerSecond(0L, AozheLevelService.maxMana(AozheLevelService.data(player)));
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_flight.on",
				WandServiceFmt.fmt(cost)), true);
		level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 1.45F);
		return Boolean.TRUE;
	}

	/** 服务器每 tick 调用：同步飞行权限、累计连续飞行时长并扣蓝。 */
	public static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		for (Map.Entry<UUID, FlightState> entry : new ArrayList<>(ACTIVE.entrySet())) {
			UUID playerId = entry.getKey();
			FlightState state = entry.getValue();
			ServerPlayer player = state.player;
			ServerPlayer online = player == null || server.getPlayerList() == null ? null
					: server.getPlayerList().getPlayer(playerId);
			if (player == null || online != player || !player.isAlive() || player.isRemoved()) {
				if (player != null) {
					restoreFlight(player, state.hadFlightBefore);
				}
				ACTIVE.remove(playerId);
				continue;
			}
			if (!player.getAbilities().mayfly) {
				// 效果存续期间保持可飞行权限（如模式切换后原版权限被清掉）
				player.getAbilities().mayfly = true;
				player.onUpdateAbilities();
			}
			boolean activelyFlying = player.getAbilities().flying && !player.onGround();
			state.continuousFlightTicks = advanceFlightTicks(state.continuousFlightTicks, activelyFlying);
			if (!activelyFlying || !shouldChargeThisTick(state.continuousFlightTicks)) {
				continue;
			}
			double maxMana = AozheLevelService.maxMana(AozheLevelService.data(player));
			double cost = drainForSecondEndingAt(state.continuousFlightTicks, maxMana);
			if (cost > 0.0 && !AozheLevelService.consumeMana(player, cost)) {
				deactivate(playerId, DisableReason.NO_MANA);
			}
		}
	}

	public static void onPlayerDeath(ServerPlayer player) {
		if (player == null) {
			return;
		}
		deactivate(player.getUUID(), DisableReason.SILENT);
	}

	public static void onPlayerLeave(ServerPlayer player) {
		if (player == null) {
			return;
		}
		deactivate(player.getUUID(), DisableReason.SILENT);
	}

	public static void clearAll() {
		for (FlightState state : new ArrayList<>(ACTIVE.values())) {
			if (state.player != null) {
				restoreFlight(state.player, state.hadFlightBefore);
			}
		}
		ACTIVE.clear();
	}

	private static void deactivate(UUID playerId, DisableReason reason) {
		FlightState state = ACTIVE.remove(playerId);
		if (state == null || state.player == null) {
			return;
		}
		ServerPlayer player = state.player;
		restoreFlight(player, state.hadFlightBefore);
		if (reason == DisableReason.TOGGLED_OFF) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_flight.off"), true);
			if (player.level() instanceof ServerLevel level) {
				level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
						SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.55F, 0.85F);
			}
		} else if (reason == DisableReason.NO_MANA) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_flight.no_mana"), true);
		}
	}

	private static void restoreFlight(ServerPlayer player, boolean hadFlightBefore) {
		if (player == null) {
			return;
		}
		var abilities = player.getAbilities();
		boolean allowedByMode = player.isCreative() || player.isSpectator();
		abilities.mayfly = hadFlightBefore || allowedByMode;
		if (!abilities.mayfly) {
			abilities.flying = false;
		}
		player.onUpdateAbilities();
	}
}
