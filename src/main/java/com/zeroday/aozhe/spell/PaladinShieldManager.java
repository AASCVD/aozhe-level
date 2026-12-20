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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 圣骑士盾运行时管理：环绕护盾（70% 减伤，移速 -20%，持续 3 分钟=3600t，可抵挡 3 次即死伤害）。
 * 所有效果按实体 UUID 记录在服务端内存；到期、死亡、次数耗尽或离线清理。
 */
public final class PaladinShieldManager {
	public static final Identifier SHIELD_SLOW_ID = AozheMod.id("paladin_shield_slow");
	public static final int DURATION_TICKS = 3600;
	public static final int DEATH_BLOCKS = 3;
	public static final float DAMAGE_MULTIPLIER = 0.30F; // 70% 减伤

	private static final Map<UUID, ShieldState> STATES = new HashMap<>();

	private PaladinShieldManager() {
	}

	private static final class ShieldState {
		private long expiresAtTick;
		private int charges;
		private SpellVfxEntity vfx;
		private ServerLevel level;
	}

	public static boolean isActive(LivingEntity entity) {
		if (entity == null || !(entity.level() instanceof ServerLevel level)) {
			return false;
		}
		ShieldState state = STATES.get(entity.getUUID());
		if (state == null) {
			return false;
		}
		return level.getServer().getTickCount() < state.expiresAtTick;
	}

	public static int remainingCharges(LivingEntity entity) {
		ShieldState state = STATES.get(entity.getUUID());
		return state == null ? 0 : state.charges;
	}

	public static void activate(LivingEntity entity, int durationTicks, int charges) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}
		deactivate(entity, false);
		long now = level.getServer().getTickCount();
		ShieldState state = new ShieldState();
		state.expiresAtTick = now + Math.max(1, durationTicks);
		state.charges = Math.max(0, charges);
		state.level = level;
		STATES.put(entity.getUUID(), state);
		AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(SHIELD_SLOW_ID, -0.20, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.SHIELD_VFX, level);
		vfx.setPos(entity.getX(), entity.getY(), entity.getZ());
		vfx.owner = entity.getUUID();
		vfx.ownerRef = entity;
		level.addFreshEntity(vfx);
		state.vfx = vfx;
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7F, 1.35F);
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 1.8F);
		if (entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.paladin.cast"));
		}
	}

	/** 在 hurtServer 入口由 Mixin 调用：70% 减伤；若减伤后的伤害足以致死且还有次数，则消耗 1 次完全抵挡（返回 0）。 */
	public static float modifyIncomingDamage(LivingEntity entity, float amount) {
		if (entity == null || amount <= 0.0F || !(entity.level() instanceof ServerLevel level)) {
			return amount;
		}
		ShieldState state = STATES.get(entity.getUUID());
		if (state == null) {
			return amount;
		}
		long now = level.getServer().getTickCount();
		if (now >= state.expiresAtTick || entity.isDeadOrDying()) {
			deactivate(entity, true);
			return amount;
		}
		float reduced = amount * DAMAGE_MULTIPLIER;
		if (reduced >= entity.getHealth() && state.charges > 0) {
			state.charges--;
			if (entity instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.paladin.block", state.charges));
			}
			level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.2F);
			if (state.charges <= 0) {
				deactivate(entity, true);
			}
			return 0.0F;
		}
		return reduced;
	}

	public static void deactivate(LivingEntity entity, boolean notify) {
		if (entity == null) {
			return;
		}
		ShieldState state = STATES.remove(entity.getUUID());
		if (state == null) {
			return;
		}
		AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(SHIELD_SLOW_ID);
		}
		if (state.vfx != null && !state.vfx.isRemoved()) {
			state.vfx.discard();
		}
		if (notify && entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.paladin.expire"));
		}
	}

	public static void tick(MinecraftServer server) {
		if (STATES.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (Map.Entry<UUID, ShieldState> entry : new java.util.ArrayList<>(STATES.entrySet())) {
			ShieldState state = entry.getValue();
			LivingEntity entity = null;
			for (ServerLevel level : server.getAllLevels()) {
				if (level.getEntity(entry.getKey()) instanceof LivingEntity living) {
					entity = living;
					break;
				}
			}
			if (entity == null || !entity.isAlive() || now >= state.expiresAtTick) {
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
