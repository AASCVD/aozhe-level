package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.guild.GuildManager;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 圣光炮与透支/超频/极限运行时管理。
 * - 右键长按吟唱 5 秒后：0.3 秒内松开 = 立即释放 1 秒粗激光（300 格，每 0.1 秒 3 + 0.2%）；
 * - 继续按住 = 持续粗激光（400 格，每 0.1 秒 4 + 0.3%），每秒 -3% 最大法力；
 *   持续 5 秒：超频（每秒 -0.5% 最大生命）；持续 10 秒：极限（每秒 -2% 最大生命、+3% 耗蓝）；
 *   结束时持续 >15 秒：透支 4 分钟（回蓝/治疗/法伤 -90%，移速 -30%，攻击力 -60%）。
 */
public final class HolyCannonManager {
	public static final int GRACE_TICKS = 6; // 吟唱完成后 0.3 秒内松开按“立即释放”处理
	public static final double RANGE_IMMEDIATE = 300.0;
	public static final double RANGE_CHANNEL = 400.0;
	public static final double BEAM_RADIUS_IMMEDIATE = 1.35;
	public static final double BEAM_RADIUS_CHANNEL = 2.0;
	public static final int IMMEDIATE_TICKS = 20;
	public static final int IMMEDIATE_HITS = 10;
	public static final double CHANNEL_MANA_DRAIN_PER_SEC = 0.03;
	public static final double EXTREME_EXTRA_MANA_DRAIN_PER_SEC = 0.03;
	public static final double OVERCLOCK_HP_DRAIN_PER_SEC = 0.005;
	public static final double EXTREME_HP_DRAIN_PER_SEC = 0.02;
	public static final int OVERCLOCK_AFTER_TICKS = 100;
	public static final int EXTREME_AFTER_TICKS = 200;
	public static final int OVERDRAFT_TICKS = 4800; // 4 分钟
	public static final int OVERDRAFT_AFTER_CHANNEL_TICKS = 300; // 超过 15 秒
	public static final double CHANNEL_MOVE_SLOW = -0.50;

	private static final Identifier CHANNEL_MOVE_ID = AozheMod.id("holy_cannon_channel_move");
	private static final Identifier OVERDRAFT_SPEED_ID = AozheMod.id("overdraft_speed");
	private static final Identifier OVERDRAFT_ATTACK_ID = AozheMod.id("overdraft_attack");

	private static final Map<UUID, ChargeState> CHARGES = new HashMap<>();
	private static final List<BeamState> BEAMS = new ArrayList<>();
	private static final Map<UUID, Long> OVERDRAFT_UNTIL = new HashMap<>();
	private static final Set<UUID> SKIP_RELEASE = new HashSet<>();

	private HolyCannonManager() {
	}

	private static final class ChargeState {
		private final UUID playerId;
		private final CastRuntime runtime;
		private final int wandLevel;
		private final double spellPower;
		private final double healBonus;
		private final double bladeBonus;
		private boolean channeling;
		private long channelStartTick;
		private long nextDamageTick;
		private long nextDotTick;
		private long nextStatusTick;
		private boolean overclockAnnounced;
		private boolean extremeAnnounced;
		private SpellVfxEntity vfx;

		private ChargeState(UUID playerId, CastRuntime runtime, int wandLevel, double spellPower, double healBonus, double bladeBonus) {
			this.playerId = playerId;
			this.runtime = runtime;
			this.wandLevel = wandLevel;
			this.spellPower = spellPower;
			this.healBonus = healBonus;
			this.bladeBonus = bladeBonus;
		}
	}

	private static final class BeamState {
		private final UUID casterId;
		private final CastRuntime runtime;
		private final long endTick;
		private long nextDamageTick;
		private SpellVfxEntity vfx;

		private BeamState(UUID casterId, CastRuntime runtime, long endTick, long nextDamageTick, SpellVfxEntity vfx) {
			this.casterId = casterId;
			this.runtime = runtime;
			this.endTick = endTick;
			this.nextDamageTick = nextDamageTick;
			this.vfx = vfx;
		}
	}

	// ============================== 右键长按入口 ==============================

	public static void onWandUseTick(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (player == null || !(stack.getItem() instanceof WandItem)) {
			return;
		}
		Spell spell = SpellRegistry.get(HolyCannonSpell.ID);
		if (spell == null) {
			return;
		}
		WandData data = WandComponents.getOrDefault(stack);
		long required = SpellCastManager.requiredChantTicksFor(spell, data, true, player);
		ChargeState cs = CHARGES.get(player.getUUID());
		if (cs == null) {
			if (ticksUsed < required) {
				if (ticksUsed <= 1 || ticksUsed % 4 == 0) {
					SpellCastManager.sendChargeStatus(player, stack, ticksUsed);
				}
				return;
			}
			if (!tryBeginAwaiting(player, data, (int) required)) {
				abortUse(player);
				return;
			}
			cs = CHARGES.get(player.getUUID());
		}
		if (cs != null && !cs.channeling) {
			long now = player.level().getServer().getTickCount();
			if (ticksUsed >= required + GRACE_TICKS) {
				startChannel(cs, player, now);
			} else if (ticksUsed % 4 == 0) {
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.ready_hold"), true);
			}
		}
	}

	/** 松手回调（WandItem.releaseUsing 对圣光炮专用入口）。 */
	public static void onWandRelease(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (player == null) {
			return;
		}
		if (SKIP_RELEASE.remove(player.getUUID())) {
			return;
		}
		ChargeState cs = CHARGES.remove(player.getUUID());
		if (cs != null) {
			if (cs.channeling) {
				endChannel(cs, player, false, true);
			} else {
				// 吟唱完毕立即释放：1 秒粗激光
				fireImmediateBeam(player, cs.runtime, true);
				GuildManager.onSpellCast(player, HolyCannonSpell.ID, cs.runtime);
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.cast_immediate"));
			}
			return;
		}
		// 极端情况（未在 onUseTick 中完成起手）：按普通吟唱释放规则补结算
		if (FlashTrapManager.isBlinded(player)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_blinded"), true);
			return;
		}
		Spell spell = SpellRegistry.get(HolyCannonSpell.ID);
		if (spell == null) {
			return;
		}
		if (!AozheLevelService.hasLearnedSpell(player, HolyCannonSpell.ID.toString())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.not_learned", SpellRegistry.displayName(HolyCannonSpell.ID)));
			return;
		}
		WandData data = WandComponents.getOrDefault(stack);
		long required = SpellCastManager.requiredChantTicksFor(spell, data, true, player);
		if ((long) ticksUsed + 1L < required) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.release_early",
					WandServiceFmt.fmt(ticksUsed / 20.0), WandServiceFmt.fmt(required / 20.0)), true);
			return;
		}
		if (!tryBeginAwaiting(player, data, ticksUsed)) {
			return;
		}
		ChargeState created = CHARGES.remove(player.getUUID());
		if (created != null) {
			fireImmediateBeam(player, created.runtime, true);
			GuildManager.onSpellCast(player, HolyCannonSpell.ID, created.runtime);
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.cast_immediate"));
		}
	}

	private static boolean tryBeginAwaiting(ServerPlayer player, WandData data, int ticksUsed) {
		if (FlashTrapManager.isBlinded(player)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_blinded"), true);
			return false;
		}
		if (!AozheLevelService.hasLearnedSpell(player, HolyCannonSpell.ID.toString())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.not_learned", SpellRegistry.displayName(HolyCannonSpell.ID)));
			return false;
		}
		Spell spell = SpellRegistry.get(HolyCannonSpell.ID);
		if (spell == null) {
			return false;
		}
		MinecraftServer server = player.level().getServer();
		long now = server.getTickCount();
		long remaining = SpellCastManager.remainingCooldownTicks(player, HolyCannonSpell.ID);
		if (remaining > 0L) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.cooldown", WandServiceFmt.fmt(remaining / 20.0)), true);
			SpellCastManager.notifyCooldown(player, HolyCannonSpell.ID, remaining);
			return false;
		}
		double cost = SpellCastManager.spellCost(player, spell, data, true);
		if (!AozheLevelService.consumeMana(player, cost)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.no_mana", WandServiceFmt.fmt(cost)), true);
			return false;
		}
		CastRuntime runtime = SpecialAttrEngine.prepareCast(player, spell, data, Math.max(30, ticksUsed), true);
		long cooldownTicks = Math.max(1L, Math.round(SpellCastManager.cooldownTicks(spell, data) * runtime.cooldownMultiplier()));
		SpellCastManager.setCooldown(player, HolyCannonSpell.ID, now + cooldownTicks);
		SpellCastManager.notifyCooldown(player, HolyCannonSpell.ID, cooldownTicks);
		ChargeState state = new ChargeState(player.getUUID(), runtime, data.level(),
				SpellCastManager.totalSpellPower(data), data.special(com.zeroday.aozhe.wand.WandSpecialAttr.HEAL),
				data.special(com.zeroday.aozhe.wand.WandSpecialAttr.BLADE));
		CHARGES.put(player.getUUID(), state);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.ready"), true);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT,
				SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	private static void abortUse(ServerPlayer player) {
		SKIP_RELEASE.add(player.getUUID());
		if (player.isUsingItem() && player.getMainHandItem().getItem() instanceof WandItem) {
			player.stopUsingItem();
		}
	}

	private static void startChannel(ChargeState cs, ServerPlayer player, long now) {
		cs.channeling = true;
		cs.channelStartTick = now;
		cs.nextDamageTick = now;
		cs.nextDotTick = now + OVERCLOCK_AFTER_TICKS;
		cs.nextStatusTick = now;
		cs.overclockAnnounced = false;
		cs.extremeAnnounced = false;
		ServerLevel level = (ServerLevel) player.level();
		cs.vfx = spawnBeamVfx(level, player, (int) RANGE_CHANNEL * 2 + 1);
		updateBeamVfx(cs.vfx, player, 1, RANGE_CHANNEL);
		applyModifier(player, Attributes.MOVEMENT_SPEED, CHANNEL_MOVE_ID, CHANNEL_MOVE_SLOW);
		ServerPlayNetworking.send(player, new WandPayloads.HolyCannonState(true));
		GuildManager.onSpellCast(player, HolyCannonSpell.ID, cs.runtime);
		SpellCastManager.damageWandOnCast(player, player.getMainHandItem());
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.channel_start"));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE,
				SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	/** G 界面/API 自动吟唱完毕立即释放（不在此处扣法杖耐久，SpellCastManager 会处理）。 */
	public static void fireImmediate(ServerPlayer player, int wandLevel, double spellPower, double healBonus,
			double bladeBonus, CastRuntime runtime) {
		if (player == null) {
			return;
		}
		fireImmediateBeam(player, runtime, false);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.cast_immediate"));
	}

	private static void fireImmediateBeam(ServerPlayer player, CastRuntime runtime, boolean damageWand) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		SpellVfxEntity vfx = spawnBeamVfx(level, player, (int) RANGE_IMMEDIATE * 2);
		updateBeamVfx(vfx, player, 0, RANGE_IMMEDIATE);
		BEAMS.add(new BeamState(player.getUUID(), runtime, now + IMMEDIATE_TICKS, now, vfx));
		if (damageWand) {
			SpellCastManager.damageWandOnCast(player, player.getMainHandItem());
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE,
				SoundSource.PLAYERS, 1.0F, 1.1F);
	}

	private static SpellVfxEntity spawnBeamVfx(ServerLevel level, ServerPlayer player, int style) {
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.HOLY_BEAM_VFX, level);
		Vec3 dir = player.getViewVector(1.0F).normalize();
		vfx.setPos(player.getEyePosition().add(dir.scale(1.2)));
		vfx.setOldPosAndRot();
		vfx.setDir(dir);
		vfx.setVfxStyle(style);
		vfx.ownerRef = player;
		level.addFreshEntity(vfx);
		return vfx;
	}

	private static void updateBeamVfx(SpellVfxEntity vfx, ServerPlayer player, int mode, double maxRange) {
		if (vfx == null || vfx.isRemoved()) {
			return;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getViewVector(1.0F).normalize();
		// 炮口前移 1.2 格，避免第一人称视角被炮口光球/厚重辉光糊满屏幕
		vfx.setPos(eye.add(dir.scale(1.2)));
		vfx.setDir(dir);
		if (player.level() instanceof ServerLevel level) {
			double clipped = GuildManager.clipBeamByShield(player, level, eye, dir, maxRange, null);
			double visual = Math.max(0.5, Math.min(maxRange, clipped) - 1.2);
			int styleRange = (int) Math.max(1, Math.round(visual));
			int style = styleRange * 2 + mode;
			if (vfx.syncedVfxStyle() != style) {
				vfx.setVfxStyle(style);
			}
		}
	}

	private static void endChannel(ChargeState cs, ServerPlayer player, boolean stopUsingItem, boolean releaseEvent) {
		CHARGES.remove(cs.playerId, cs);
		if (cs.vfx != null && !cs.vfx.isRemoved()) {
			cs.vfx.discard();
		}
		cs.vfx = null;
		if (player != null) {
			removeModifier(player, Attributes.MOVEMENT_SPEED, CHANNEL_MOVE_ID);
			ServerPlayNetworking.send(player, new WandPayloads.HolyCannonState(false));
		}
		long now = player != null && player.level().getServer() != null ? player.level().getServer().getTickCount() : 0L;
		long duration = player == null ? 0L : Math.max(0L, now - cs.channelStartTick);
		if (player != null && player.isAlive() && duration > OVERDRAFT_AFTER_CHANNEL_TICKS) {
			applyOverdraft(player, now);
		}
		if (player != null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.channel_end",
					WandServiceFmt.fmt(duration / 20.0)));
		}
		if (stopUsingItem && player != null && player.isUsingItem() && player.getMainHandItem().getItem() instanceof WandItem) {
			SKIP_RELEASE.add(cs.playerId);
			player.stopUsingItem();
		}
	}

	public static void interruptCasting(ServerPlayer player, boolean sendState) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		ChargeState cs = CHARGES.remove(id);
		if (cs != null) {
			if (cs.vfx != null && !cs.vfx.isRemoved()) {
				cs.vfx.discard();
			}
			removeModifier(player, Attributes.MOVEMENT_SPEED, CHANNEL_MOVE_ID);
			if (sendState) {
				ServerPlayNetworking.send(player, new WandPayloads.HolyCannonState(false));
			}
		}
		for (Iterator<BeamState> it = BEAMS.iterator(); it.hasNext(); ) {
			BeamState beam = it.next();
			if (beam.casterId.equals(id)) {
				if (beam.vfx != null && !beam.vfx.isRemoved()) {
					beam.vfx.discard();
				}
				it.remove();
			}
		}
		if (player.isUsingItem() && player.getMainHandItem().getItem() instanceof WandItem) {
			SKIP_RELEASE.add(id);
			player.stopUsingItem();
		}
	}

	// ============================== 服务器 tick ==============================

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		// 透支到期与修饰符维护
		for (Iterator<Map.Entry<UUID, Long>> it = OVERDRAFT_UNTIL.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Long> entry = it.next();
			if (entry.getValue() <= now) {
				it.remove();
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player != null) {
					updateOverdraftModifiers(player, false);
					player.sendSystemMessage(Component.translatable("message.aozhe.spell.overdraft.end"));
				}
			}
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			updateOverdraftModifiers(player, OVERDRAFT_UNTIL.containsKey(player.getUUID()));
		}

		for (ChargeState cs : new ArrayList<>(CHARGES.values())) {
			ServerPlayer player = server.getPlayerList().getPlayer(cs.playerId);
			if (player == null || !player.isAlive()) {
				if (cs.vfx != null && !cs.vfx.isRemoved()) {
					cs.vfx.discard();
				}
				CHARGES.remove(cs.playerId);
				continue;
			}
			if (!cs.channeling) {
				if (!player.isUsingItem()) {
					CHARGES.remove(cs.playerId);
				}
				continue;
			}
			if (!player.isUsingItem() || !(player.getMainHandItem().getItem() instanceof WandItem)) {
				endChannel(cs, player, true, false);
				continue;
			}
			long elapsed = Math.max(0L, now - cs.channelStartTick);
			boolean overclock = elapsed >= OVERCLOCK_AFTER_TICKS;
			boolean extreme = elapsed >= EXTREME_AFTER_TICKS;
			if (overclock && !cs.overclockAnnounced) {
				cs.overclockAnnounced = true;
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.overclock"));
			}
			if (extreme && !cs.extremeAnnounced) {
				cs.extremeAnnounced = true;
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.extreme"));
			}
			// 每秒持续耗蓝：基础 3% 最大法力/秒；极限 +3% 最大法力/秒（创造模式同样消耗，与施法起手扣蓝一致）
			double maxMana = AozheLevelService.maxMana(AozheLevelService.data(player));
			double perTickDrain = maxMana * ((extreme ? 0.06 : 0.03) / 20.0);
			if (perTickDrain > 0.0 && !AozheLevelService.consumeMana(player, perTickDrain)) {
				AozheLevelService.setMana(player, 0.0);
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.mana_empty"), true);
				endChannel(cs, player, true, false);
				continue;
			}
			// 超频/极限 生命流失（每 20 tick）
			if (now >= cs.nextDotTick) {
				double pct = healthDrainFractionAt(elapsed);
				if (pct > 0.0) {
					player.setHealth(healthAfterSelfDrain(player.getHealth(), player.getMaxHealth(), elapsed));
					if (player.getHealth() <= 0.0F) {
						player.die(player.level().damageSources().magic());
						endChannel(cs, player, false, false);
						continue;
					}
				}
				cs.nextDotTick = now + 20;
			}
			// 每 0.1 秒（2 tick）激光伤害
			if (now >= cs.nextDamageTick) {
				applyBeamDamage(player, cs.runtime, true, RANGE_CHANNEL, BEAM_RADIUS_CHANNEL);
				cs.nextDamageTick = now + 2;
			}
			updateBeamVfx(cs.vfx, player, 1, RANGE_CHANNEL);
			if (now >= cs.nextStatusTick) {
				cs.nextStatusTick = now + 20;
				String debuffs = extreme ? "极限+超频" : (overclock ? "超频" : "无");
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_cannon.channel_status",
						WandServiceFmt.fmt(elapsed / 20.0), WandServiceFmt.fmt(AozheLevelService.data(player).mana), debuffs), true);
			}
		}

		for (BeamState beam : new ArrayList<>(BEAMS)) {
			ServerPlayer player = server.getPlayerList().getPlayer(beam.casterId);
			if (player == null || !player.isAlive() || !(player.getMainHandItem().getItem() instanceof WandItem)) {
				if (beam.vfx != null && !beam.vfx.isRemoved()) {
					beam.vfx.discard();
				}
				BEAMS.remove(beam);
				continue;
			}
			if (now >= beam.endTick) {
				if (beam.vfx != null && !beam.vfx.isRemoved()) {
					beam.vfx.discard();
				}
				BEAMS.remove(beam);
				continue;
			}
			updateBeamVfx(beam.vfx, player, 0, RANGE_IMMEDIATE);
			if (now >= beam.nextDamageTick) {
				applyBeamDamage(player, beam.runtime, false, RANGE_IMMEDIATE, BEAM_RADIUS_IMMEDIATE);
				beam.nextDamageTick = now + 2;
			}
		}
	}

	/** 超频/极限每秒直接扣血比例（按最大生命）：5 秒起 0.5%/s，10 秒起叠加至 2.5%/s。 */
	public static double healthDrainFractionAt(long elapsedTicks) {
		double pct = 0.0;
		if (elapsedTicks >= OVERCLOCK_AFTER_TICKS) {
			pct += OVERCLOCK_HP_DRAIN_PER_SEC;
		}
		if (elapsedTicks >= EXTREME_AFTER_TICKS) {
			pct += EXTREME_HP_DRAIN_PER_SEC;
		}
		return pct;
	}

	/** 结算一次惩罚扣血后的生命值：当前生命 − 最大生命 × 当前每秒扣血比例，最低 0。 */
	public static float healthAfterSelfDrain(float currentHealth, float maxHealth, long elapsedTicks) {
		if (!Float.isFinite(currentHealth) || currentHealth <= 0.0F) {
			return 0.0F;
		}
		double pct = healthDrainFractionAt(elapsedTicks);
		if (pct <= 0.0) {
			return currentHealth;
		}
		double safeMax = Float.isFinite(maxHealth) ? Math.max(0.0, maxHealth) : 0.0;
		double next = currentHealth - safeMax * pct;
		return (float) Math.max(0.0, next);
	}

	/** 正在引导超频/极限扣血阶段：期间压制治疗，避免自然恢复把每秒扣血完全抵消。 */
	public static boolean isDrainingHealth(ServerPlayer player) {
		if (player == null || !(player.level() instanceof ServerLevel level) || level.getServer() == null) {
			return false;
		}
		ChargeState cs = CHARGES.get(player.getUUID());
		if (cs == null || !cs.channeling) {
			return false;
		}
		long elapsed = Math.max(0L, level.getServer().getTickCount() - cs.channelStartTick);
		return healthDrainFractionAt(elapsed) > 0.0;
	}

	/** 单次 0.1 秒命中的理论伤害：固定部分（封顶 1200 亿）+ 目标最大生命百分比（封顶 15%）。 */
	public static double computeBeamHitDamage(CastRuntime runtime, boolean channel, double targetMaxHealth) {
		double mult = runtime != null ? Math.max(0.0, runtime.damageMultiplier()) : 1.0;
		double flatBonus = runtime != null ? Math.max(0.0, runtime.flatDamageBonus()) : 0.0;
		double baseFlat = channel ? HolyCannonSpell.BASE_FLAT_CHANNEL : HolyCannonSpell.BASE_FLAT_IMMEDIATE;
		double basePercent = channel ? HolyCannonSpell.BASE_PERCENT_CHANNEL : HolyCannonSpell.BASE_PERCENT_IMMEDIATE;
		double flat = Math.min(HolyCannonSpell.FLAT_CAP, baseFlat * mult + flatBonus);
		double percent = Math.min(HolyCannonSpell.PERCENT_CAP, basePercent * mult);
		double maxHealth = Double.isFinite(targetMaxHealth) ? Math.max(0.0, targetMaxHealth) : 0.0;
		return Math.max(0.0, flat + maxHealth * percent);
	}

	/** 光束与目标碰撞箱（外扩光束半径）的精确相交：沿整个线段裁剪，不要求命中目标中心。 */
	public static boolean beamIntersectsTarget(Vec3 eye, Vec3 dir, double range, double radius, LivingEntity target) {
		if (eye == null || dir == null || target == null || !(range > 0.0) || dir.lengthSqr() < 1.0E-12) {
			return false;
		}
		Vec3 end = eye.add(dir.scale(range));
		AABB box = target.getBoundingBox().inflate(Math.max(0.0, radius));
		return box.contains(eye) || box.clip(eye, end).isPresent();
	}

	/**
	 * 结算一次光束命中：每 0.1 秒都是独立伤害段，先清掉原版受击冷却（damageCooldownTime）再调用标准 hurtServer，
	 * 防止后续伤害段因无敌帧/上次高伤害被吞掉；仍走标准伤害事件、护盾/保护罩与死亡流程。
	 */
	public static boolean damageBeamTarget(LivingEntity target, ServerLevel level, DamageSource source, double rawDamage) {
		if (target == null || level == null || source == null || !target.isAlive() || target.isDeadOrDying()
				|| !Double.isFinite(rawDamage) || !(rawDamage > 0.0)) {
			return false;
		}
		float amount = (float) Math.min(Float.MAX_VALUE, rawDamage);
		target.damageCooldownTime = 0;
		return target.hurtServer(level, source, amount);
	}

	private static void applyBeamDamage(ServerPlayer caster, CastRuntime runtime, boolean channel, double range, double radius) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 eye = caster.getEyePosition();
		Vec3 dir = caster.getViewVector(1.0F).normalize();
		GuildManager.Guild[] clippedGuild = new GuildManager.Guild[1];
		double effectiveRange = GuildManager.clipBeamByShield(caster, level, eye, dir, range, clippedGuild);
		double mult = runtime != null ? Math.max(0.0, runtime.damageMultiplier()) : 1.0;
		double baseFlat = channel ? HolyCannonSpell.BASE_FLAT_CHANNEL : HolyCannonSpell.BASE_FLAT_IMMEDIATE;
		if (clippedGuild[0] != null) {
			double flatBonus = runtime != null ? Math.max(0.0, runtime.flatDamageBonus()) : 0.0;
			double shieldHit = Math.min(HolyCannonSpell.FLAT_CAP, baseFlat * mult + flatBonus);
			GuildManager.damageShield(clippedGuild[0], shieldHit, caster, level);
		}
		if (effectiveRange <= 0.05) {
			return;
		}
		Vec3 end = eye.add(dir.scale(effectiveRange));
		double search = radius + 2.0;
		Vec3 min = new Vec3(Math.min(eye.x, end.x), Math.min(eye.y, end.y), Math.min(eye.z, end.z)).subtract(search, search, search);
		Vec3 max = new Vec3(Math.max(eye.x, end.x), Math.max(eye.y, end.y), Math.max(eye.z, end.z)).add(search, search, search);
		AABB box = new AABB(min, max);
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
				entity -> entity != caster && entity.isAlive() && !entity.isSpectator()
						&& (!(entity instanceof ServerPlayer p) || !p.isCreative()));
		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity target : targets) {
			if (!beamIntersectsTarget(eye, dir, effectiveRange, radius, target)) {
				continue;
			}
			double damage = computeBeamHitDamage(runtime, channel, target.getMaxHealth());
			if (damage <= 0.0) {
				continue;
			}
			damageBeamTarget(target, level, source, damage);
			SpellVisuals.bladeHit(level, target.position().add(0.0, target.getBbHeight() * 0.5, 0.0));
		}
	}

	// ============================== 透支 ==============================

	private static void applyOverdraft(ServerPlayer player, long now) {
		OVERDRAFT_UNTIL.put(player.getUUID(), now + OVERDRAFT_TICKS);
		updateOverdraftModifiers(player, true);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.overdraft.apply"));
	}

	public static boolean isOverdrafted(LivingEntity entity) {
		if (!(entity instanceof ServerPlayer player)) {
			return false;
		}
		Long until = OVERDRAFT_UNTIL.get(player.getUUID());
		if (until == null) {
			return false;
		}
		MinecraftServer server = player.level().getServer();
		if (server != null && server.getTickCount() >= until) {
			return false;
		}
		return true;
	}

	public static double damageMultiplier(ServerPlayer player) {
		return isOverdrafted(player) ? 0.1 : 1.0;
	}

	public static double manaRegenFactor(ServerPlayer player) {
		return isOverdrafted(player) ? 0.1 : 1.0;
	}

	private static void updateOverdraftModifiers(ServerPlayer player, boolean active) {
		if (active) {
			applyModifier(player, Attributes.MOVEMENT_SPEED, OVERDRAFT_SPEED_ID, -0.30);
			applyModifier(player, Attributes.ATTACK_DAMAGE, OVERDRAFT_ATTACK_ID, -0.60);
		} else {
			removeModifier(player, Attributes.MOVEMENT_SPEED, OVERDRAFT_SPEED_ID);
			removeModifier(player, Attributes.ATTACK_DAMAGE, OVERDRAFT_ATTACK_ID);
		}
	}

	private static void applyModifier(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			Identifier id, double amount) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		if (!instance.hasModifier(id) || instance.getModifier(id) == null
				|| Math.abs(instance.getModifier(id).amount() - amount) > 1.0E-6) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void removeModifier(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			Identifier id) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance != null && instance.hasModifier(id)) {
			instance.removeModifier(id);
		}
	}

	public static void onPlayerLeave(UUID playerId) {
		ChargeState cs = CHARGES.remove(playerId);
		if (cs != null && cs.vfx != null && !cs.vfx.isRemoved()) {
			cs.vfx.discard();
		}
		for (Iterator<BeamState> it = BEAMS.iterator(); it.hasNext(); ) {
			BeamState beam = it.next();
			if (beam.casterId.equals(playerId)) {
				if (beam.vfx != null && !beam.vfx.isRemoved()) {
					beam.vfx.discard();
				}
				it.remove();
			}
		}
		SKIP_RELEASE.remove(playerId);
	}

	public static void clearAll() {
		for (ChargeState cs : CHARGES.values()) {
			if (cs.vfx != null && !cs.vfx.isRemoved()) {
				cs.vfx.discard();
			}
		}
		for (BeamState beam : BEAMS) {
			if (beam.vfx != null && !beam.vfx.isRemoved()) {
				beam.vfx.discard();
			}
		}
		CHARGES.clear();
		BEAMS.clear();
		OVERDRAFT_UNTIL.clear();
		SKIP_RELEASE.clear();
	}
}
