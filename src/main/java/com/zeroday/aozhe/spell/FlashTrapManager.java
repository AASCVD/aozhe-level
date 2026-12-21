package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.network.WandPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 傻瓜蛋闪光陷阱：隐藏陷阱持续 5 分钟、范围 3 格；触发后玩家白屏（含 UI）5 秒并缓慢淡化、期间无法施法。 */
public final class FlashTrapManager {
	public static final int TRAP_TICKS = 6000; // 5 分钟
	public static final double RADIUS = 3.0;
	public static final int BLIND_TICKS = 100; // 5 秒
	public static final int FADE_TICKS = 60; // 3 秒缓慢淡化

	private static final List<TrapState> TRAPS = new ArrayList<>();
	private static final Map<UUID, Long> BLINDED = new HashMap<>();

	private FlashTrapManager() {
	}

	private static final class TrapState {
		private final ServerLevel level;
		private final Vec3 pos;
		private final long expiresAtTick;
		private final UUID ownerId;
		private final boolean fromPlayer;

		private TrapState(ServerLevel level, Vec3 pos, long expiresAtTick, UUID ownerId, boolean fromPlayer) {
			this.level = level;
			this.pos = pos;
			this.expiresAtTick = expiresAtTick;
			this.ownerId = ownerId;
			this.fromPlayer = fromPlayer;
		}
	}

	public static Vec3 place(LivingEntity caster) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return null;
		}
		long now = level.getServer().getTickCount();
		double y = findGroundY(level, caster.getX(), caster.getY(), caster.getZ());
		Vec3 pos = new Vec3(caster.getX(), y, caster.getZ());
		TRAPS.add(new TrapState(level, pos, now + TRAP_TICKS, caster.getUUID(), caster instanceof Player));
		if (caster instanceof ServerPlayer player && player.connection != null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_trap.cast"));
		}
		return pos;
	}

	private static double findGroundY(ServerLevel level, double x, double startY, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		int top = (int) Math.floor(startY + 3.0);
		int bottom = (int) Math.floor(startY - 6.0);
		for (int y = top; y >= bottom; y--) {
			BlockPos pos = new BlockPos(bx, y, bz);
			if (!level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()) {
				return y + 1.0;
			}
		}
		return startY;
	}

	private static boolean isValidTrigger(TrapState trap, LivingEntity entity) {
		return canTrigger(trap.ownerId, trap.fromPlayer, entity);
	}

	/** 纯归属判定：放置者本人永不触发，其他存活非旁观非创造玩家必定触发。 */
	public static boolean canTrigger(UUID ownerId, boolean fromPlayer, LivingEntity entity) {
		if (entity == null || ownerId == null || entity.getUUID().equals(ownerId) || !entity.isAlive() || entity.isSpectator()) {
			return false;
		}
		if (entity instanceof ServerPlayer player) {
			return !player.isCreative() && !player.isSpectator();
		}
		if (fromPlayer) {
			return SpellTargeting.isPlayerSpellTarget(ownerId, entity);
		}
		return true;
	}

	public static boolean isBlinded(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		Long until = BLINDED.get(entity.getUUID());
		if (until == null) {
			return false;
		}
		if (entity.level() instanceof ServerLevel level) {
			if (level.getServer().getTickCount() >= until) {
				BLINDED.remove(entity.getUUID());
				return false;
			}
		}
		return true;
	}

	private static void blind(LivingEntity target, ServerLevel level, long now) {
		BLINDED.put(target.getUUID(), now + BLIND_TICKS);
		if (target instanceof ServerPlayer player) {
			// 仅向被闪到的目标玩家发白屏包（绝不给陷阱放置者发）；测试用无连接 ServerPlayer 时跳过网络发送。
			if (player.connection != null) {
				ServerPlayNetworking.send(player, new WandPayloads.FlashBlind(BLIND_TICKS, FADE_TICKS));
			}
			HolyCannonManager.interruptCasting(player, true);
			SpellCastManager.interruptCasting(player);
			if (player.connection != null) {
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_trap.triggered"));
			}
		} else if (target instanceof net.minecraft.world.entity.Mob mob) {
			mob.getNavigation().stop();
			mob.setDeltaMovement(Vec3.ZERO);
		}
	}

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		if (!BLINDED.isEmpty()) {
			BLINDED.entrySet().removeIf(entry -> entry.getValue() <= now);
		}
		if (TRAPS.isEmpty()) {
			return;
		}
		for (TrapState trap : new ArrayList<>(TRAPS)) {
			if (now >= trap.expiresAtTick) {
				TRAPS.remove(trap);
				continue;
			}
			AABB box = new AABB(trap.pos.x - RADIUS, trap.pos.y - RADIUS, trap.pos.z - RADIUS,
					trap.pos.x + RADIUS, trap.pos.y + RADIUS, trap.pos.z + RADIUS);
			List<LivingEntity> hits = trap.level.getEntitiesOfClass(LivingEntity.class, box,
					entity -> isValidTrigger(trap, entity) && entity.position().distanceToSqr(trap.pos) <= RADIUS * RADIUS);
			if (hits.isEmpty()) {
				continue;
			}
			TRAPS.remove(trap);
			for (LivingEntity target : hits) {
				if (target.getUUID().equals(trap.ownerId)) {
					continue;
				}
				blind(target, trap.level, now);
			}
			trap.level.playSound(null, trap.pos.x, trap.pos.y + 0.5, trap.pos.z, SoundEvents.FIREWORK_ROCKET_BLAST,
					SoundSource.PLAYERS, 1.2F, 1.5F);
			trap.level.playSound(null, trap.pos.x, trap.pos.y + 0.5, trap.pos.z, SoundEvents.LIGHTNING_BOLT_THUNDER,
					SoundSource.PLAYERS, 0.35F, 1.8F);
		}
	}

	public static void clearAll() {
		TRAPS.clear();
		BLINDED.clear();
	}
}
