package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.entity.AozheIceDemonEntities;
import com.zeroday.aozhe.entity.IceDemonEntity;
import com.zeroday.aozhe.spell.CastRuntime;
import com.zeroday.aozhe.spell.HolyCannonManager;
import com.zeroday.aozhe.spell.HolyCannonSpell;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 圣光炮回归自检：光束扣血（含百分比/100%）与超频/极限惩罚自伤。 */
public final class HolyCannonSelfCheck {
	private HolyCannonSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 1.0E-5;
	}

	public static AozheSelfCheck.Result run(CommandSourceStack source) {
		List<String> failures = new ArrayList<>();
		int[] total = {0};

		// ==================== 超频/极限惩罚自伤 ====================
		check(failures, total, HolyCannonManager.OVERCLOCK_AFTER_TICKS == 100, "overclock penalty starts at 5 seconds (100 ticks)");
		check(failures, total, HolyCannonManager.EXTREME_AFTER_TICKS == 200, "extreme penalty stacks at 10 seconds (200 ticks)");
		check(failures, total, near(HolyCannonManager.OVERCLOCK_HP_DRAIN_PER_SEC, 0.005), "overclock health penalty is 0.5% max HP per second");
		check(failures, total, near(HolyCannonManager.EXTREME_HP_DRAIN_PER_SEC, 0.02), "extreme health penalty adds 2% max HP per second");
		check(failures, total, near(HolyCannonManager.healthDrainFractionAt(99L), 0.0), "no self HP drain before 5 seconds");
		check(failures, total, near(HolyCannonManager.healthDrainFractionAt(100L), 0.005), "self drain is 0.5%/s at 5 seconds");
		check(failures, total, near(HolyCannonManager.healthDrainFractionAt(199L), 0.005), "overclock remains 0.5%/s before 10 seconds");
		check(failures, total, near(HolyCannonManager.healthDrainFractionAt(200L), 0.025), "extreme stacks self drain to 0.5% + 2% = 2.5%/s at 10 seconds");
		check(failures, total, near(HolyCannonManager.healthDrainFractionAt(400L), 0.025), "extreme remains 2.5%/s");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(100.0F, 100.0F, 100L), 99.5), "at 5s a 100 max-HP player loses 0.5 HP from full health");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(50.0F, 100.0F, 100L), 49.5), "at 5s a half-health player with 100 max HP also loses 0.5 HP");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(99.0F, 100.0F, 200L), 96.5), "at 10s the combined 2.5% drain removes 2.5 HP from 100 max HP");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(96.5F, 100.0F, 220L), 94.0), "next extreme second drains another 2.5% max HP");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(53.0F, 53.0F, 200L), 51.675), "extreme drains 2.5% of the player's own max health (53 -> 51.675)");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(100.0F, 100.0F, 80L), 100.0), "no HP is removed before overclock begins");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(1.0F, 100.0F, 200L), 0.0), "self drain clamps at 0 instead of negative health");
		check(failures, total, near(HolyCannonManager.healthAfterSelfDrain(50.0F, 100.0F, 300L), 47.5), "penalty continues during extended channel beyond 15 seconds");

		// ==================== 光束对目标扣血 ====================
		check(failures, total, near(HolyCannonManager.computeBeamHitDamage(null, false, 1000.0), 3.0 + 2.0),
				"immediate beam hit should deal 3 + 0.2% of 1000 = 5");
		check(failures, total, near(HolyCannonManager.computeBeamHitDamage(null, true, 1000.0), 4.0 + 3.0),
				"channel beam hit should deal 4 + 0.3% of 1000 = 7");
		check(failures, total, near(HolyCannonManager.computeBeamHitDamage(null, true, 0.0), 4.0),
				"zero max health target still takes flat 4");
		CastRuntime huge = new CastRuntime(HolyCannonSpell.ID, "holy_cannon", null, Set.of(), 1.0E12, 1.0, 1.0,
				1.0, 1.0, 1.0, false, 0.0F, false, false, 0.0);
		double capped = HolyCannonManager.computeBeamHitDamage(huge, true, 1.0E9);
		check(failures, total, near(capped, HolyCannonSpell.FLAT_CAP + 0.15 * 1.0E9),
				"beam hit caps at 120 billion + 15% target max health");

		if (source.getLevel() instanceof ServerLevel level) {
			// ---- 光束与目标碰撞箱相交（不依赖命中目标中心） ----
			IceDemonEntity rayTarget = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			rayTarget.setPos(10.0, 64.0, 0.0);
			double centerY = rayTarget.getY() + rayTarget.getBbHeight() * 0.5;
			Vec3 straight = new Vec3(1.0, 0.0, 0.0);
			check(failures, total, HolyCannonManager.beamIntersectsTarget(new Vec3(0.0, centerY, 0.0), straight, 20.0, 1.35, rayTarget),
					"beam must hit a target centred on the ray");
			check(failures, total, !HolyCannonManager.beamIntersectsTarget(new Vec3(0.0, centerY + 12.0, 0.0), straight, 20.0, 1.35, rayTarget),
					"beam must not hit a target far above the ray");
			check(failures, total, !HolyCannonManager.beamIntersectsTarget(new Vec3(0.0, centerY, 0.0), straight, 5.0, 1.35, rayTarget),
					"beam must not hit beyond its effective range");
			check(failures, total, !HolyCannonManager.beamIntersectsTarget(new Vec3(0.0, centerY, 0.0), new Vec3(-1.0, 0.0, 0.0), 20.0, 1.35, rayTarget),
					"beam must not hit a target behind the caster");

			// ---- 真实加入世界的目标能被光束 AABB 查询到，再通过碰撞箱裁剪 ----
			IceDemonEntity worldTarget = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			Vec3 base = source.getPosition();
			if (source.getPlayer() == null) {
				// 专用服务器控制台原点 (0,0,0) 不一定在已加载区块；改用世界出生点（spawn chunks 已加载）。
				net.minecraft.core.BlockPos spawn = level.getRespawnData().pos();
				base = new Vec3(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
			}
			worldTarget.setPos(base.x + 6.0, base.y, base.z);
			boolean added = level.addFreshEntity(worldTarget);
			Vec3 worldEye = new Vec3(base.x, base.y + worldTarget.getBbHeight() * 0.5, base.z);
			Vec3 worldDir = new Vec3(1.0, 0.0, 0.0);
			double beamRadius = 1.35;
			double search = beamRadius + 2.0;
			AABB queryBox = new AABB(worldEye.x - search, worldEye.y - search, worldEye.z - search,
					worldEye.x + 60.0 + search, worldEye.y + search, worldEye.z + search);
			List<LivingEntity> queryHits = level.getEntitiesOfClass(LivingEntity.class, queryBox,
					entity -> entity == worldTarget);
			check(failures, total, added && queryHits.contains(worldTarget)
							&& HolyCannonManager.beamIntersectsTarget(worldEye, worldDir, 60.0, beamRadius, worldTarget),
					"world-query beam target must be found by AABB and clipped by intersecting its hittable range");
			worldTarget.discard();

			// ---- 每 0.1 秒独立结算：连续两段伤害都必须实际扣血，不能第二段被受击无敌帧吞掉 ----
			IceDemonEntity attacker = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			attacker.setPos(source.getPosition().x, source.getPosition().y, source.getPosition().z);
			DamageSource beamSource = level.damageSources().indirectMagic(attacker, attacker);
			IceDemonEntity victim = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			victim.setPos(source.getPosition().x, source.getPosition().y, source.getPosition().z);
			float before = victim.getHealth();
			boolean firstHit = HolyCannonManager.damageBeamTarget(victim, level, beamSource, 5.0);
			float afterFirst = victim.getHealth();
			boolean secondHit = HolyCannonManager.damageBeamTarget(victim, level, beamSource, 5.0);
			float afterSecond = victim.getHealth();
			check(failures, total, firstHit && afterFirst < before - 0.01F,
					"first beam damage segment must reduce target health");
			check(failures, total, secondHit && afterSecond < afterFirst - 0.01F,
					"second beam damage segment 0.1s later must also reduce target health (cooldown cleared)");

			// ---- 百分比伤害确实进血条：10% 最大生命的一段伤害 ----
			IceDemonEntity percentVictim = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			percentVictim.setPos(source.getPosition().x, source.getPosition().y, source.getPosition().z);
			float fullHealth = percentVictim.getMaxHealth();
			percentVictim.setHealth(fullHealth);
			boolean percentHit = HolyCannonManager.damageBeamTarget(percentVictim, level, beamSource, fullHealth * 0.10);
			float afterPercent = percentVictim.getHealth();
			check(failures, total, percentHit && afterPercent < fullHealth - 1.0F,
					"percentage-based damage must reduce displayed health (10% max HP segment)");

			// ---- 100% 最大生命伤害必须致死（包括百分比路径） ----
			IceDemonEntity lethalVictim = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			lethalVictim.setPos(source.getPosition().x, source.getPosition().y, source.getPosition().z);
			float lethalHealth = lethalVictim.getMaxHealth();
			boolean lethalHit = HolyCannonManager.damageBeamTarget(lethalVictim, level, beamSource, lethalHealth);
			check(failures, total, lethalHit && lethalVictim.isDeadOrDying() && lethalVictim.getHealth() <= 0.0F,
					"100% max-health beam damage must kill the target");
		}
		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
