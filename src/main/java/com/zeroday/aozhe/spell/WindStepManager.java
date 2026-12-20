package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 疾风步运行时管理：持续 6 秒（120t），移动速度 +25%（可升级上限 +40%），期间免疫摔落伤害；
 * 受到玩家造成的伤害后效果提前结束。
 */
public final class WindStepManager {
	public static final int DURATION_TICKS = 120;
	public static final double BASE_SPEED_PERCENT = 25.0;
	public static final double SPEED_PERCENT_PER_LEVEL = 0.8;
	public static final double MAX_SPEED_PERCENT = 40.0;
	public static final Identifier SPEED_ID = AozheMod.id("wind_step_speed");
	public static final Identifier FALL_ID = AozheMod.id("wind_step_fall");

	private static final Map<UUID, WindStepState> STATES = new HashMap<>();

	private WindStepManager() {
	}

	private static final class WindStepState {
		private final LivingEntity entity;
		private long expiresAtTick;
		private double speedPercent;
		private SpellVfxEntity vfx;

		private WindStepState(LivingEntity entity, long expiresAtTick, double speedPercent) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
			this.speedPercent = speedPercent;
		}
	}

	public static boolean isActive(LivingEntity entity) {
		if (entity == null || !(entity.level() instanceof ServerLevel level)) {
			return false;
		}
		WindStepState state = STATES.get(entity.getUUID());
		return state != null && state.entity == entity && level.getServer().getTickCount() < state.expiresAtTick;
	}

	public static void activate(LivingEntity entity, double speedPercent, int durationTicks) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}
		deactivate(entity, false);
		long now = level.getServer().getTickCount();
		double clamped = Math.max(0.0, Math.min(MAX_SPEED_PERCENT, speedPercent));
		WindStepState state = new WindStepState(entity, now + Math.max(1, durationTicks), clamped);
		AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED_ID, clamped / 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		AttributeInstance fall = entity.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
		if (fall != null) {
			fall.addOrUpdateTransientModifier(new AttributeModifier(FALL_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.WIND_STEP_VFX, level);
		vfx.setPos(entity.getX(), entity.getY(), entity.getZ());
		vfx.owner = entity.getUUID();
		vfx.ownerRef = entity;
		level.addFreshEntity(vfx);
		state.vfx = vfx;
		STATES.put(entity.getUUID(), state);
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.55F, 1.6F);
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.75F, 1.35F);
		if (entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.wind_step.cast",
					com.zeroday.aozhe.WandServiceFmt.fmt(clamped)));
		}
	}

	public static void deactivate(LivingEntity entity, boolean notify) {
		EntityResult result = removeState(entity);
		if (result == null) {
			return;
		}
		removeModifiers(entity);
		if (notify && entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.wind_step.expire"));
		}
	}

	private record EntityResult(boolean removed) {
	}

	private static EntityResult removeState(LivingEntity entity) {
		if (entity == null) {
			return null;
		}
		WindStepState state = STATES.remove(entity.getUUID());
		if (state == null) {
			return null;
		}
		if (state.vfx != null && !state.vfx.isRemoved()) {
			state.vfx.discard();
		}
		return new EntityResult(true);
	}

	private static void removeModifiers(LivingEntity entity) {
		AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(SPEED_ID);
		}
		AttributeInstance fall = entity.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
		if (fall != null) {
			fall.removeModifier(FALL_ID);
		}
	}

	/** 受到玩家造成的伤害后效果提前结束。 */
	public static void onDamageTaken(LivingEntity victim, DamageSource source) {
		if (victim == null || source == null) {
			return;
		}
		WindStepState state = STATES.get(victim.getUUID());
		if (state == null || state.entity != victim) {
			return;
		}
		if (!(source.getEntity() instanceof Player)) {
			return;
		}
		removeState(victim);
		removeModifiers(victim);
		if (victim instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.wind_step.broken"), true);
		}
	}

	public static void tick(MinecraftServer server) {
		if (STATES.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (Map.Entry<UUID, WindStepState> entry : new ArrayList<>(STATES.entrySet())) {
			WindStepState state = entry.getValue();
			LivingEntity entity = state.entity;
			if (entity == null || !entity.isAlive() || entity.isRemoved() || now >= state.expiresAtTick) {
				if (entity != null) {
					deactivate(entity, now >= state.expiresAtTick);
				} else {
					if (state.vfx != null && !state.vfx.isRemoved()) {
						state.vfx.discard();
					}
					STATES.remove(entry.getKey());
				}
			}
		}
	}
}
