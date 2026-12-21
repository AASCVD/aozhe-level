package com.zeroday.aozhe.melee;

import com.zeroday.aozhe.api.AozheElement;

/** 单条近战武器特殊词条定义（数据驱动，id 1..200）。 */
public final class MeleeAffix {
	public enum Op {
		DEAL_DAMAGE, SLOW_TARGET, IGNITE_TARGET, BLIND_TARGET, WITHER_TARGET, WET_TARGET, ABSORB_SELF,
		HEAL_SELF, SPEED_SELF, XP_SELF, KNOCKBACK_TARGET, ARMOR_BREAK, THORNS_SELF, MICRO_BOLT,
		LIFESTEAL, ELEMENT_BONUS, CONDITION_DAMAGE, KILL_HEAL, KILL_ABSORB, KILL_SPEED, KILL_XP,
		KILL_EXTRA_LOOT, KILL_AOE, AOE_DAMAGE, ELEMENT_VULN, ALL_VULN, ELEMENT_COOLDOWN,
		ELEMENT_RESONANCE, ELEMENT_SHIELD, RANDOM_T3, KNOCKBACK_RESIST, ATTACK_SPEED
	}

	public int id;
	public String key;
	public int tier;
	public AozheElement element;
	public Op op;
	public double chance = 1.0;
	public double cooldownSeconds = 0.0;
	public double damage = 0.0;
	public double radius = 0.0;
	public double amount = 0.0;
	public double percent = 0.0;
	public int ticks = 0;
	public int slowTicks = 0;
	public int slowAmp = 0;
	public int rootTicks = 0;
	public int bossTicks = 0;
	public int igniteTicks = 0;
	public int poisonTicks = 0;
	public int witherTicks = 0;
	public int blindTicks = 0;
	public double armorBreak = 0.0;
	public double knockback = 0.0;
	public double heal = 0.0;
	public double absorb = 0.0;
	public int absorbTicks = 0;
	public int bonusUndead = 0;
	public double reflectAmount = 0.0;
	public boolean undeadOnly = false;
	public double bonusVsUndeadPercent = 0.0;
	public String condition = "";
	public double conditionPercent = 0.0;
	public int maxTargets = 0;
	public boolean flag = false;
	public boolean pull = false;
	public int pullTicks = 0;

	public double cooldownTicks() {
		return this.cooldownSeconds * 20.0;
	}

	public String translationKey() {
		return "affix.aozhe." + this.id;
	}
}
