package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 爆雷（普通品质）：吟唱 9.7 秒（194 tick），法力 140，冷却 4 分钟（4800 tick）。
 * 前方 20 格扇形（左右各 45°）内的敌人受到雷伤害 20 + 落地小范围爆炸 15（半径 2.5 格），
 * 随法杖等级（每级 ×2）、法术强度与技能等级/品质倍率成长，伤害上限 250 亿。
 */
public final class ThunderSpell implements Spell {
	public static final Identifier ID = AozheMod.id("thunder");
	public static final double DAMAGE_CAP = 25_000_000_000.0;
	public static final double RANGE = 20.0;
	public static final double HALF_ANGLE_DEGREES = 45.0;
	public static final double EXPLOSION_RADIUS = 2.5;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 140.0;
	}

	@Override
	public double baseChantTicks() {
		return 194.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 4800.0;
	}

	@Override
	public int maxLevel() {
		return INFINITE_LEVEL;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		CastRuntime runtime = context.runtime();
		double runtimeDamage = runtime != null ? runtime.damageMultiplier() : 1.0;
		double scale = (1.0 + context.spellPowerPercent() / 100.0) * runtimeDamage;
		double totalBase = 35.0 * scale;
		double capScale = totalBase > DAMAGE_CAP ? DAMAGE_CAP / totalBase : 1.0;
		double thunderDamage = 20.0 * scale * capScale;
		double explosionDamage = 15.0 * scale * capScale;
		double flatSpellBonus = runtime != null ? runtime.flatDamageBonus() : 0.0;
		thunderDamage = Math.min(DAMAGE_CAP, thunderDamage + flatSpellBonus);
		explosionDamage = Math.min(DAMAGE_CAP, explosionDamage + flatSpellBonus);

		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0F);
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 1.0E-6) {
			double yaw = Math.toRadians(player.getYRot());
			forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
		}
		forward = forward.normalize();
		double cosHalf = Math.cos(Math.toRadians(HALF_ANGLE_DEGREES));

		List<LivingEntity> primaryTargets = new ArrayList<>();
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class,
				player.getBoundingBox().inflate(RANGE + 1.0),
				entity -> isValidEnemy(player, entity));
		for (LivingEntity candidate : candidates) {
			double dx = candidate.getX() - player.getX();
			double dz = candidate.getZ() - player.getZ();
			double dy = candidate.getY() - player.getY();
			if (Math.abs(dy) > 10.0) {
				continue;
			}
			double horizontal = Math.sqrt(dx * dx + dz * dz);
			if (horizontal > RANGE) {
				continue;
			}
			if (horizontal < 0.05) {
				primaryTargets.add(candidate);
				continue;
			}
			double dot = (dx * forward.x + dz * forward.z) / horizontal;
			if (dot >= cosHalf) {
				primaryTargets.add(candidate);
			}
		}

		DamageSource thunderSource = level.damageSources().indirectMagic(player, player);
		DamageSource explosionSource = level.damageSources().explosion(player, player);
		for (LivingEntity target : primaryTargets) {
			double resisted = com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(target,
					com.zeroday.aozhe.api.AozheElement.NATURE, thunderDamage);
			target.hurtServer(level, thunderSource, (float) resisted);
			SpellVisuals.bladeHit(level, target.position().add(0.0, 0.8, 0.0));
			SpellVisuals.thunderStrike(level, target.position());
			level.playSound(null, target.getX(), target.getY() + 1.0, target.getZ(),
					SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.1F);
		}
		// 落地小范围爆炸：每个被雷命中的落点半径 2.5 格内敌人再受 15 倍率伤害（每个目标只吃一次爆炸）
		Set<UUID> exploded = new HashSet<>();
		for (LivingEntity center : primaryTargets) {
			List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class,
					center.getBoundingBox().inflate(EXPLOSION_RADIUS),
					entity -> isValidEnemy(player, entity) && entity.distanceToSqr(center) <= EXPLOSION_RADIUS * EXPLOSION_RADIUS);
			for (LivingEntity target : nearby) {
				if (exploded.add(target.getUUID())) {
					double resistedExplosion = com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(target,
							com.zeroday.aozhe.api.AozheElement.NATURE, explosionDamage);
					target.hurtServer(level, explosionSource, (float) resistedExplosion);
					SpellVisuals.bladeHit(level, target.position().add(0.0, 0.5, 0.0));
				}
			}
		}
		level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
				SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.9F, 1.15F);
		if (primaryTargets.isEmpty()) {
			SpellVisuals.thunderStrike(level, player.position().add(forward.scale(Math.min(RANGE, 6.0))));
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.thunder.cast",
				primaryTargets.size(), WandServiceFmt.fmt(thunderDamage), WandServiceFmt.fmt(explosionDamage)));
	}

	private static boolean isValidEnemy(ServerPlayer caster, LivingEntity entity) {
		if (entity == caster || !entity.isAlive() || entity.isSpectator()) {
			return false;
		}
		if (entity instanceof Player other && (other.isCreative() || other.isSpectator() || other == caster)) {
			return false;
		}
		return true;
	}
}
