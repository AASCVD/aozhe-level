package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 荆棘皮运行时管理：持续 8 秒（160t），受到近战攻击时反弹一定比例伤害（基础 3%，随技能等级成长，单次反弹上限 15 点）；
 * 对玩家（PVP）反弹比例固定降为 1%，且只造成伤害、不附带任何控制效果。
 */
public final class ThornsSkinManager {
	public static final int DURATION_TICKS = 160;
	public static final double BASE_REFLECT_PERCENT = 3.0;
	public static final double REFLECT_PERCENT_PER_LEVEL = 0.5;
	public static final double MAX_REFLECT_PERCENT = 15.0;
	public static final double PVP_REFLECT_PERCENT = 1.0;
	public static final double REFLECT_FLAT_CAP = 15.0;

	private static final Map<UUID, ThornsState> STATES = new HashMap<>();

	private ThornsSkinManager() {
	}

	private static final class ThornsState {
		private final LivingEntity entity;
		private long expiresAtTick;
		private double reflectPercent;
		private SpellVfxEntity vfx;

		private ThornsState(LivingEntity entity, long expiresAtTick, double reflectPercent) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
			this.reflectPercent = reflectPercent;
		}
	}

	public static boolean isActive(LivingEntity entity) {
		if (entity == null || !(entity.level() instanceof ServerLevel level)) {
			return false;
		}
		ThornsState state = STATES.get(entity.getUUID());
		return state != null && state.entity == entity && level.getServer().getTickCount() < state.expiresAtTick;
	}

	public static void activate(LivingEntity entity, double reflectPercent, int durationTicks) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}
		deactivate(entity, false);
		long now = level.getServer().getTickCount();
		ThornsState state = new ThornsState(entity, now + Math.max(1, durationTicks),
				Math.max(0.0, Math.min(MAX_REFLECT_PERCENT, reflectPercent)));
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.THORNS_VFX, level);
		vfx.setPos(entity.getX(), entity.getY(), entity.getZ());
		vfx.owner = entity.getUUID();
		vfx.ownerRef = entity;
		level.addFreshEntity(vfx);
		state.vfx = vfx;
		STATES.put(entity.getUUID(), state);
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.PLAYERS, 0.9F, 0.8F);
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.GRASS_PLACE, SoundSource.PLAYERS, 0.8F, 0.7F);
		if (entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.thorns.cast",
					com.zeroday.aozhe.WandServiceFmt.fmt(state.reflectPercent), com.zeroday.aozhe.WandServiceFmt.fmt(REFLECT_FLAT_CAP)));
		}
	}

	public static void deactivate(LivingEntity entity, boolean notify) {
		if (entity == null) {
			return;
		}
		ThornsState state = STATES.remove(entity.getUUID());
		if (state == null) {
			return;
		}
		if (state.vfx != null && !state.vfx.isRemoved()) {
			state.vfx.discard();
		}
		if (notify && entity instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.thorns.expire"));
		}
	}

	/** 由 ServerLivingEntityEvents.AFTER_DAMAGE 调用：仅在真正的近战攻击（直接由攻击者造成、非弹射物/爆炸/魔法）时反弹。 */
	public static void onDamageTaken(LivingEntity victim, DamageSource source, float damageAmount) {
		if (victim == null || source == null || damageAmount <= 0.0F) {
			return;
		}
		ThornsState state = STATES.get(victim.getUUID());
		if (state == null || state.entity != victim) {
			return;
		}
		if (!(victim.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		if (now >= state.expiresAtTick || !victim.isAlive()) {
			deactivate(victim, true);
			return;
		}
		if (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
			return;
		}
		if (!(source.getDirectEntity() instanceof LivingEntity attacker) || attacker == victim || source.getEntity() != attacker) {
			return;
		}
		if (attacker.isSpectator() || !attacker.isAlive()) {
			return;
		}
		boolean pvp = attacker instanceof Player;
		double percent = pvp ? PVP_REFLECT_PERCENT : state.reflectPercent;
		double reflected = Math.min(REFLECT_FLAT_CAP, damageAmount * percent / 100.0);
		if (reflected <= 0.0) {
			return;
		}
		// 仅造成反弹伤害，不附带任何控制/减速效果
		attacker.hurtServer(level, level.damageSources().thorns(victim), (float) reflected);
		SpellVisuals.bladeHit(level, attacker.position().add(0.0, 0.6, 0.0));
		level.playSound(null, attacker.getX(), attacker.getY() + 1.0, attacker.getZ(), SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	public static void tick(MinecraftServer server) {
		if (STATES.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (Map.Entry<UUID, ThornsState> entry : new ArrayList<>(STATES.entrySet())) {
			ThornsState state = entry.getValue();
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
