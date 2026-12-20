package com.zeroday.aozhe.skill;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.Skill;
import com.zeroday.aozhe.api.SkillCastResult;
import com.zeroday.aozhe.api.SkillContext;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 内置示例技能“奥术弹”：对视线前方 16 格锥形范围内最近的生物造成 8 点魔法伤害。
 * 法力 30，冷却 20 tick。同时作为技能 API 的参考实现。
 */
public final class ArcaneBoltSkill implements Skill {
	public static final Identifier ID = AozheMod.id("arcane_bolt");
	private static final double RANGE = 16.0;
	private static final double MIN_DOT = 0.55;
	private static final float DAMAGE = 8.0F;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double manaCost() {
		return 30.0;
	}

	@Override
	public int cooldownTicks() {
		return 20;
	}

	@Override
	public SkillCastResult cast(SkillContext context) {
		ServerPlayer player = context.player();
		ServerLevel level = context.level();
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0F).normalize();
		LivingEntity target = null;
		double bestScore = MIN_DOT;
		for (Entity entity : level.getEntities(player, player.getBoundingBox().inflate(RANGE),
				candidate -> candidate instanceof LivingEntity living && living != player && living.isAlive())) {
			Vec3 to = entity.getEyePosition().subtract(eye);
			double distance = to.length();
			if (distance < 0.1 || distance > RANGE) {
				continue;
			}
			double dot = to.normalize().dot(look);
			if (dot < MIN_DOT) {
				continue;
			}
			double score = dot - distance * 0.01;
			if (score > bestScore) {
				bestScore = score;
				target = (LivingEntity) entity;
			}
		}
		if (target == null) {
			return SkillCastResult.FAILED;
		}
		DamageSource source = level.damageSources().indirectMagic(player, player);
		boolean hurt = target.hurtServer(level, source, DAMAGE);
		return hurt ? SkillCastResult.SUCCESS : SkillCastResult.FAILED;
	}
}
