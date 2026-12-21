package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.entity.AozheGiantBullEntities;
import com.zeroday.aozhe.entity.GiantBullEntity;
import com.zeroday.aozhe.item.GiantBullSwordItem;
import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;
import com.zeroday.aozhe.entity.AozheNatureEntities;
import com.zeroday.aozhe.entity.NatureSpiritEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 巨牛系列静态自检：数值、掉落概率、食物效果、巨牛之剑属性与倍率档位。 */
public final class GiantBullSelfCheck {
	private GiantBullSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 1.0E-6;
	}

	public static AozheSelfCheck.Result run(CommandSourceStack source) {
		List<String> failures = new ArrayList<>();
		int[] total = {0};
		check(failures, total, AozheGiantBullEntities.GIANT_BULL != null && AozheGiantBullEntities.GIANT_BULL_SPAWN_EGG != null,
				"giant bull entity type and spawn egg must be registered");
		check(failures, total, near(GiantBullEntity.MAX_HEALTH, 650.0) && near(GiantBullEntity.ATTACK_DAMAGE, 11.0)
						&& near(GiantBullEntity.MOVEMENT_SPEED, 0.12),
				"giant bull stats must be 650 HP / 11 attack / slow 0.12 movement speed");
		check(failures, total, GiantBullEntity.ATTACK_COOLDOWN_TICKS == 100 && GiantBullEntity.CHARGE_WINDUP_TICKS == 20
						&& near(GiantBullEntity.KNOCKBACK_BLOCKS, 6.0) && GiantBullEntity.SLOW_TICKS == 100 && GiantBullEntity.SLOW_AMPLIFIER == 1,
				"giant bull charge windup 20 ticks, 6-block knockback, slowness II 5s, attack cooldown 5s");
		check(failures, total, GiantBullEntity.RAW_BEEF_MIN == 1 && GiantBullEntity.RAW_BEEF_MAX == 5
						&& GiantBullEntity.LEATHER_MIN == 1 && GiantBullEntity.LEATHER_MAX == 5
						&& near(GiantBullEntity.LEATHER_DROP_CHANCE, 0.50)
						&& near(GiantBullEntity.GIANT_BULL_SWORD_DROP_CHANCE, 0.00005),
				"giant bull drops: raw beef 1-5 guaranteed, leather 1-5 at 50%, sword 0.005%");

		// 生巨牛肉：3 饱食度 + 反胃 5 秒
		check(failures, total, AozheItems.RAW_GIANT_BEEF != null && AozheItems.COOKED_GIANT_BEEF != null && AozheItems.GIANT_BULL_SWORD != null,
				"raw/cooked giant beef and giant bull sword items must be registered");
		ItemStack raw = new ItemStack(AozheItems.RAW_GIANT_BEEF);
		FoodProperties rawFood = raw.get(DataComponents.FOOD);
		check(failures, total, rawFood != null && rawFood.nutrition() == 3, "raw giant beef must restore 3 hunger");
		boolean rawNausea = false;
		Consumable rawConsumable = raw.get(DataComponents.CONSUMABLE);
		if (rawConsumable != null) {
			for (var effect : rawConsumable.onConsumeEffects()) {
				if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
					for (MobEffectInstance inst : apply.effects()) {
						if (inst.getEffect() == MobEffects.NAUSEA && inst.getDuration() == 100 && inst.getAmplifier() == 0) {
							rawNausea = true;
						}
					}
				}
			}
		}
		check(failures, total, rawNausea, "raw giant beef must apply Nausea for 100 ticks (5s)");

		// 熟巨牛肉排：20 饱食度 + 力量 III 2 分钟
		ItemStack cooked = new ItemStack(AozheItems.COOKED_GIANT_BEEF);
		FoodProperties cookedFood = cooked.get(DataComponents.FOOD);
		check(failures, total, cookedFood != null && cookedFood.nutrition() == 20, "cooked giant steak must restore 20 hunger");
		boolean cookedStrength = false;
		Consumable cookedConsumable = cooked.get(DataComponents.CONSUMABLE);
		if (cookedConsumable != null) {
			for (var effect : cookedConsumable.onConsumeEffects()) {
				if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
					for (MobEffectInstance inst : apply.effects()) {
						if (inst.getEffect() == MobEffects.STRENGTH && inst.getDuration() == 2400 && inst.getAmplifier() == 2) {
							cookedStrength = true;
						}
					}
				}
			}
		}
		check(failures, total, cookedStrength, "cooked giant steak must apply Strength III for 2400 ticks (2 minutes)");

		// 巨牛之剑：总攻击力 8、无元素、耐久 500、原版剑攻速
		ItemStack sword = new ItemStack(AozheItems.GIANT_BULL_SWORD);
		var mods = sword.get(DataComponents.ATTRIBUTE_MODIFIERS);
		double damageMod = mods == null ? 0.0 : mods.compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
		double speedMod = mods == null ? 0.0 : mods.compute(Attributes.ATTACK_SPEED, 0.0, EquipmentSlot.MAINHAND);
		check(failures, total, sword.getMaxDamage() == 500 && near(damageMod, 7.0) && near(1.0 + damageMod, 8.0) && near(speedMod, -2.4),
				"giant bull sword must have 500 durability, total attack damage 8 (modifier +7), vanilla sword speed -2.4; got damage=" + damageMod + " speed=" + speedMod);
		check(failures, total, near(GiantBullSwordItem.damageMultiplierForRoll(0.0), 6.0)
						&& near(GiantBullSwordItem.damageMultiplierForRoll(0.00049), 6.0)
						&& near(GiantBullSwordItem.damageMultiplierForRoll(0.0005), 4.0)
						&& near(GiantBullSwordItem.damageMultiplierForRoll(0.03049), 4.0)
						&& near(GiantBullSwordItem.damageMultiplierForRoll(0.0305), 2.0)
						&& near(GiantBullSwordItem.damageMultiplierForRoll(0.33049), 2.0)
						&& near(GiantBullSwordItem.damageMultiplierForRoll(0.3305), 1.0)
						&& near(GiantBullSwordItem.damageMultiplierForRoll(0.999), 1.0),
				"giant bull sword proc tiers must be 0.05% x6, 3% x4, 30% x2, otherwise x1");
		check(failures, total, near(GiantBullSwordItem.STRENGTH_CHANCE, 0.0005) && GiantBullSwordItem.STRENGTH_TICKS == 40
						&& GiantBullSwordItem.STRENGTH_AMPLIFIER == 2,
				"giant bull sword must have 0.05% chance to grant Strength III for 40 ticks (2s)");
		if (source != null && source.getLevel() instanceof ServerLevel level) {
			// 真实世界行为：被攻击 → 原地蓄力 20t → 冲向攻击者 → 命中造成伤害/缓慢 II/击退
			{
				BlockPos spawn = level.getRespawnData().pos();
				level.getChunkAt(spawn);
				GiantBullEntity bull = new GiantBullEntity(AozheGiantBullEntities.GIANT_BULL, level);
				NatureSpiritEntity attacker = new NatureSpiritEntity(AozheNatureEntities.NATURE_SPIRIT, level);
				check(failures, total, bull.hasWanderingGoal() && near(GiantBullEntity.WANDER_SPEED_MULTIPLIER, 0.85),
						"giant bull must register a wandering goal (WaterAvoidingRandomStrollGoal) so it roams while idle");
				bull.setPos(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
				attacker.setPos(spawn.getX() + 6.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
				boolean added = level.addFreshEntity(bull) && level.addFreshEntity(attacker);
				Vec3 start = bull.position();
				float initialHealth = attacker.getHealth();
				boolean hurt = bull.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F);
				for (int i = 0; i < 5; i++) {
					bull.tick();
				}
				int windupBeforeSecondHit = bull.getChargeWindupTicksForTest();
				// 蓄力中再次受击：不应刷新蓄力计时（旧bug会把20t重置，导致连续攻击永久原地蓄力）
				boolean hurtAgain = bull.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F);
				int windupAfterSecondHit = bull.getChargeWindupTicksForTest();
				for (int i = 0; i < 14; i++) {
					bull.tick();
				}
				double windupDrift = bull.position().subtract(start).horizontalDistance();
				bull.tick();
				boolean slownessApplied = false;
				double chargeTravel = 0.0;
				for (int i = 0; i < 50; i++) {
					bull.tick();
					chargeTravel = bull.position().distanceTo(start);
					MobEffectInstance slow = attacker.getEffect(MobEffects.SLOWNESS);
					if (slow != null) {
						slownessApplied = true;
						break;
					}
				}
				MobEffectInstance slow = attacker.getEffect(MobEffects.SLOWNESS);
				boolean slowOk = slow != null && slow.getAmplifier() == GiantBullEntity.SLOW_AMPLIFIER
						&& slow.getDuration() > 0 && slow.getDuration() <= GiantBullEntity.SLOW_TICKS;
				double knockback = attacker.getDeltaMovement().horizontalDistance();
				boolean damaged = attacker.getHealth() < initialHealth;
				boolean cooldownApplied = bull.getAttackCooldownTicksForTest() > 0;
				boolean noWindupReset = windupBeforeSecondHit == 15 && windupAfterSecondHit == windupBeforeSecondHit;
				check(failures, total, added && hurt && noWindupReset && windupDrift < 0.05 && slownessApplied && slowOk
								&& damaged && cooldownApplied && chargeTravel > 1.0 && knockback > 0.4,
						"world tick: giant bull must wind up in place (drift=" + windupDrift + "), charge >1 block (travel=" + chargeTravel
								+ "), deal damage (health " + initialHealth + "->" + attacker.getHealth() + "), apply slowness II (ok=" + slowOk
								+ ") and knockback (velocity=" + knockback + "), not reset windup on second hit (before=" + windupBeforeSecondHit
								+ " after=" + windupAfterSecondHit + " hurtAgain=" + hurtAgain + "), cooldown=" + bull.getAttackCooldownTicksForTest()
								+ " added=" + added + " hurt=" + hurt);
				bull.discard();
				attacker.discard();
			}
		}
		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
