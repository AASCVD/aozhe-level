package com.zeroday.aozhe.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 暗影步运行时管理：
 * - 向前方 12 格寻找安全落点并瞬移（只落在空气/下方实体地面，避免卡墙）；
 * - 落地后给予 5 秒（100t）隐身（MobEffects.INVISIBILITY + 状态记录）；
 * - 隐身期间造成伤害立刻显形（由 AozheEvents AFTER_DAMAGE 调用 reveal）；
 * - 隐身不阻止陷阱检测（陷阱管理器不检查隐身状态）；
 * - 到期/手动解除/死亡/服务器关闭清理。
 */
public final class ShadowStepManager {
	public static final double TELEPORT_DISTANCE = 12.0;
	public static final int VANISH_TICKS = 100;

	private static final Map<UUID, VanishState> VISIBLE = new HashMap<>();

	private ShadowStepManager() {
	}

	private static final class VanishState {
		private final LivingEntity entity;
		private final long expiresAtTick;

		private VanishState(LivingEntity entity, long expiresAtTick) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
		}
	}

	public static boolean isShadowInvisible(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		VanishState state = VISIBLE.get(entity.getUUID());
		if (state == null || state.entity != entity) {
			return false;
		}
		return entity.hasEffect(MobEffects.INVISIBILITY);
	}

	/** 向前方寻找落点并传送（水平朝向前方 12 格）；成功返回 true。 */
	public static boolean teleportForward(LivingEntity entity, double dirX, double dirZ) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return false;
		}
		double hLen = Math.sqrt(dirX * dirX + dirZ * dirZ);
		if (hLen < 1.0E-4) {
			return false;
		}
		dirX /= hLen;
		dirZ /= hLen;
		Vec3 start = entity.position();
		Vec3 destination = null;
		// 优先恰好 12 格；被阻挡时沿路径回退寻找最近安全点
		for (double dist = TELEPORT_DISTANCE; dist >= 2.0 && destination == null; dist -= 0.5) {
			double tx = start.x + dirX * dist;
			double tz = start.z + dirZ * dist;
			destination = findSafeSpot(level, tx, start.y, tz);
		}
		if (destination == null) {
			return false;
		}
		Vec3 departure = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
		if (entity instanceof ServerPlayer player) {
			player.teleportTo(destination.x, destination.y, destination.z);
		} else {
			entity.setPos(destination.x, destination.y, destination.z);
		}
		entity.setDeltaMovement(Vec3.ZERO);
		entity.fallDistance = 0.0F;
		entity.syncVelocity = true;
		level.playSound(null, departure.x, departure.y, departure.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.75F, 1.35F);
		level.playSound(null, destination.x, destination.y + 0.8, destination.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55F, 0.8F);
		level.playSound(null, destination.x, destination.y + 0.8, destination.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5F, 0.65F);
		SpellVisuals.shadowStepBurst(level, departure);
		SpellVisuals.shadowStepBurst(level, destination.add(0.0, 0.8, 0.0));
		return true;
	}

	private static Vec3 findSafeSpot(ServerLevel level, double tx, double startY, double tz) {
		int bx = (int) Math.floor(tx);
		int bz = (int) Math.floor(tz);
		int baseY = (int) Math.floor(startY);
		for (int dy = 4; dy >= -8; dy--) {
			BlockPos feet = new BlockPos(bx, baseY + dy, bz);
			if (!level.isInWorldBounds(feet) || !level.isInWorldBounds(feet.above())) {
				continue;
			}
			if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir()) {
				continue;
			}
			BlockPos below = feet.below();
			if (!level.isInWorldBounds(below)) {
				continue;
			}
			var belowState = level.getBlockState(below);
			if (belowState.isAir() || !belowState.getFluidState().isEmpty()
					|| belowState.getCollisionShape(level, below).isEmpty()) {
				continue;
			}
			return new Vec3(bx + 0.5, feet.getY(), bz + 0.5);
		}
		return null;
	}

	/** 给予暗影隐身：原版隐身效果 + 状态跟踪（5 秒=100t）。 */
	public static void grantVanish(LivingEntity entity, int ticks) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		entity.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false, true));
		VISIBLE.put(entity.getUUID(), new VanishState(entity, now + ticks));
	}

	/** 立刻显形（造成伤害或主动解除）：移除隐身效果并提示。 */
	public static void reveal(LivingEntity entity, boolean notify) {
		if (entity == null) {
			return;
		}
		VanishState removed = VISIBLE.remove(entity.getUUID());
		if (entity instanceof Player player || removed != null) {
			entity.removeEffect(MobEffects.INVISIBILITY);
		}
		if (removed == null) {
			return;
		}
		if (entity.level() instanceof ServerLevel level) {
			SpellVisuals.shadowStepBurst(level, entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0));
			level.playSound(null, entity.getX(), entity.getY() + 0.8, entity.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.65F, 0.85F);
		}
		if (notify && entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.shadow_step.revealed"), true);
		}
	}

	public static void tick(MinecraftServer server) {
		if (VISIBLE.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (Map.Entry<UUID, VanishState> entry : new ArrayList<>(VISIBLE.entrySet())) {
			VanishState state = entry.getValue();
			LivingEntity entity = state.entity;
			if (entity == null || !entity.isAlive() || entity.isRemoved() || now >= state.expiresAtTick
					|| !entity.hasEffect(MobEffects.INVISIBILITY)) {
				if (entity != null && !entity.hasEffect(MobEffects.INVISIBILITY)) {
					VISIBLE.remove(entry.getKey());
				} else if (entity != null) {
					entity.removeEffect(MobEffects.INVISIBILITY);
					VISIBLE.remove(entry.getKey());
				} else {
					VISIBLE.remove(entry.getKey());
				}
			}
		}
	}

	public static void clearAll() {
		for (VanishState state : VISIBLE.values()) {
			if (state.entity != null) {
				state.entity.removeEffect(MobEffects.INVISIBILITY);
			}
		}
		VISIBLE.clear();
	}
}
