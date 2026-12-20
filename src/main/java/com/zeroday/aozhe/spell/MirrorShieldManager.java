package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 镜面反射运行时：
 * - 激活镜盾 8 秒（160t），期间跟随显示镜面护盾特效；
 * - 下一次受到的弹射物伤害（原版弹射物 / 剑刃 / 震荡箭 / 雷矛等投射物法术实体）触发消耗：
 *   将所受最终伤害的 50% 反射给攻击者（原伤害仍由受击者承担），并播放镜面碎裂/格挡特效与音效；
 * - 到期/死亡/服务器关闭清理。
 */
public final class MirrorShieldManager {
	public static final int DURATION_TICKS = 160;
	public static final double REFLECT_RATIO = 0.50;

	private static final Map<UUID, ShieldState> SHIELDS = new HashMap<>();

	private MirrorShieldManager() {
	}

	private static final class ShieldState {
		private final LivingEntity entity;
		private final long expiresAtTick;
		private SpellVfxEntity vfx;

		private ShieldState(LivingEntity entity, long expiresAtTick, SpellVfxEntity vfx) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
			this.vfx = vfx;
		}
	}

	public static boolean activate(LivingEntity entity, int ticks) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return false;
		}
		long now = level.getServer().getTickCount();
		ShieldState existing = SHIELDS.get(entity.getUUID());
		if (existing != null && existing.entity == entity) {
			if (existing.vfx != null && !existing.vfx.isRemoved()) {
				existing.vfx.discard();
			}
		}
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.MIRROR_SHIELD_VFX, level);
		vfx.setPos(entity.getX(), entity.getY(), entity.getZ());
		vfx.owner = entity.getUUID();
		vfx.ownerRef = entity;
		level.addFreshEntity(vfx);
		SHIELDS.put(entity.getUUID(), new ShieldState(entity, now + Math.max(1, ticks), vfx));
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.35F);
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 0.7F, 1.25F);
		return true;
	}

	public static boolean hasShield(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		ShieldState state = SHIELDS.get(entity.getUUID());
		if (state == null || state.entity != entity) {
			return false;
		}
		return !(entity.level() instanceof ServerLevel level) || level.getServer().getTickCount() < state.expiresAtTick;
	}

	/** 服务端受伤回调（AFTER_DAMAGE）：若受到的是弹射物伤害且镜盾有效，消耗镜盾并反射 50%。 */
	public static boolean onDamageTaken(LivingEntity target, DamageSource source, float damage) {
		if (target == null || source == null || damage <= 0.0F || !(target.level() instanceof ServerLevel level)) {
			return false;
		}
		ShieldState state = SHIELDS.get(target.getUUID());
		if (state == null || state.entity != target) {
			return false;
		}
		long now = level.getServer().getTickCount();
		if (now >= state.expiresAtTick) {
			remove(state, target.getUUID());
			return false;
		}
		Entity direct = source.getDirectEntity();
		boolean projectile = direct instanceof Projectile
				|| (direct instanceof SpellVfxEntity vfx && (SpellVfxEntities.kindOf(vfx.getType()) == 2
						|| SpellVfxEntities.kindOf(vfx.getType()) == 13 || SpellVfxEntities.kindOf(vfx.getType()) == 15))
				|| (direct != null && source.getEntity() != null && direct != source.getEntity() && !(direct instanceof LivingEntity));
		if (!projectile) {
			return false;
		}
		Entity attackerEntity = source.getEntity();
		LivingEntity attacker = attackerEntity instanceof LivingEntity living ? living : null;
		// 消耗镜盾（下一次弹射物伤害只反射一次）
		remove(state, target.getUUID());
		SpellVisuals.mirrorBurst(level, target.position().add(0.0, target.getBbHeight() * 0.55, 0.0));
		level.playSound(null, target.getX(), target.getY() + 1.0, target.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.35F);
		level.playSound(null, target.getX(), target.getY() + 1.0, target.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.75F, 1.5F);
		if (attacker != null && attacker != target && attacker.isAlive() && !(attacker instanceof Player p && p.isCreative())) {
			float reflectDamage = (float) (damage * REFLECT_RATIO);
			DamageSource reflectSource = level.damageSources().thorns(target);
			boolean wasAlive = attacker.isAlive();
			attacker.hurtServer(level, reflectSource, reflectDamage);
			if (target instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.mirror_reflection.reflect",
						com.zeroday.aozhe.WandServiceFmt.fmt(reflectDamage)), true);
			}
			if (attacker instanceof ServerPlayer attackerPlayer) {
				attackerPlayer.sendSystemMessage(Component.translatable("message.aozhe.spell.mirror_reflection.reflected_to_you",
						com.zeroday.aozhe.WandServiceFmt.fmt(reflectDamage)), true);
			}
			SpellVisuals.mirrorBurst(level, attacker.position().add(0.0, attacker.getBbHeight() * 0.55, 0.0));
		} else if (target instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.mirror_reflection.no_attacker"), true);
		}
		return true;
	}

	public static void tick(MinecraftServer server) {
		if (SHIELDS.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (Map.Entry<UUID, ShieldState> entry : new ArrayList<>(SHIELDS.entrySet())) {
			ShieldState state = entry.getValue();
			LivingEntity entity = state.entity;
			if (entity == null || !entity.isAlive() || entity.isRemoved() || now >= state.expiresAtTick) {
				remove(state, entry.getKey());
			}
		}
	}

	private static void remove(ShieldState state, UUID id) {
		SHIELDS.remove(id);
		if (state.vfx != null && !state.vfx.isRemoved()) {
			state.vfx.discard();
		}
	}

	public static void clearAll() {
		for (ShieldState state : SHIELDS.values()) {
			if (state.vfx != null && !state.vfx.isRemoved()) {
				state.vfx.discard();
			}
		}
		SHIELDS.clear();
	}
}
