package com.zeroday.aozhe.melee;

import com.zeroday.aozhe.api.AozheElement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 1..200 号近战武器特殊词条表（按元素分13条×15元素=195，加通用196..200）。 */
public final class MeleeAffixes {
	public static final List<MeleeAffix> ALL;
	private static final MeleeAffix[] BY_ID = new MeleeAffix[201];

	static {
		List<MeleeAffix> list = new ArrayList<>(200);
		AozheElement[] elements = {
				AozheElement.NATURE, AozheElement.ICE, AozheElement.FIRE, AozheElement.WATER, AozheElement.SHADOW,
				AozheElement.LIGHT, AozheElement.POISON, AozheElement.CORRUPTION, AozheElement.DEATH, AozheElement.HELL,
				AozheElement.HEAVEN, AozheElement.LIGHTNING, AozheElement.METAL, AozheElement.EARTH, AozheElement.WIND};
		for (int e = 0; e < elements.length; e++) {
			buildElement(e, elements[e], list);
		}
		buildUniversal(list);
		ALL = Collections.unmodifiableList(list);
		for (MeleeAffix a : list) {
			if (a.id >= 1 && a.id <= 200) {
				BY_ID[a.id] = a;
			}
		}
	}

	private MeleeAffixes() {
	}

	public static MeleeAffix byId(int id) {
		return id >= 1 && id <= 200 ? BY_ID[id] : null;
	}

	private static MeleeAffix def(int id, int tier, AozheElement element, MeleeAffix.Op op) {
		MeleeAffix a = new MeleeAffix();
		a.id = id;
		a.key = String.valueOf(id);
		a.tier = tier;
		a.element = element;
		a.op = op;
		return a;
	}

	private static MeleeAffix hit(int id, int tier, AozheElement element, double chance, double cd, double damage) {
		MeleeAffix a = def(id, tier, element, MeleeAffix.Op.DEAL_DAMAGE);
		a.chance = chance;
		a.cooldownSeconds = cd;
		a.damage = damage;
		return a;
	}

	private static MeleeAffix slow(int id, int tier, double chance, double cd, double seconds) {
		MeleeAffix a = def(id, tier, null, MeleeAffix.Op.SLOW_TARGET);
		a.chance = chance;
		a.cooldownSeconds = cd;
		a.slowTicks = (int) Math.round(seconds * 20.0);
		return a;
	}

	private static MeleeAffix aoe(int id, int tier, AozheElement element, double chance, double cd, double damage, double radius) {
		MeleeAffix a = def(id, tier, element, MeleeAffix.Op.AOE_DAMAGE);
		a.chance = chance;
		a.cooldownSeconds = cd;
		a.damage = damage;
		a.radius = radius;
		return a;
	}

	private static MeleeAffix passive(int id, int tier, AozheElement element, MeleeAffix.Op op) {
		return def(id, tier, element, op);
	}

	private static void buildElement(int e, AozheElement elem, List<MeleeAffix> list) {
		int b = 1 + e * 13;
		// 0: T1 命中5%造成1点元素伤害 CD1s
		list.add(hit(b, 1, elem, 0.05, 1.0, 1.0));

		// 1: T1 特色词条
		MeleeAffix a1 = switch (e) {
			case 0 -> slow(b + 1, 1, 0.05, 3.0, 1.0); // 藤蔓缠足
			case 1 -> slow(b + 1, 1, 0.05, 3.0, 1.0); // 寒霜减速
			case 2 -> { MeleeAffix a = def(b + 1, 1, null, MeleeAffix.Op.IGNITE_TARGET); a.chance = 0.05; a.cooldownSeconds = 3.0; a.igniteTicks = 20; yield a; }
			case 3 -> { MeleeAffix a = def(b + 1, 1, AozheElement.WATER, MeleeAffix.Op.WET_TARGET); a.chance = 0.05; a.cooldownSeconds = 3.0; a.slowTicks = 10; a.ticks = 20; yield a; }
			case 4 -> { MeleeAffix a = def(b + 1, 1, null, MeleeAffix.Op.BLIND_TARGET); a.chance = 0.05; a.cooldownSeconds = 5.0; a.blindTicks = 10; yield a; }
			case 5 -> { MeleeAffix a = hit(b + 1, 1, AozheElement.LIGHT, 0.05, 3.0, 1.0); a.undeadOnly = true; yield a; }
			case 6 -> { MeleeAffix a = def(b + 1, 1, AozheElement.POISON, MeleeAffix.Op.WITHER_TARGET); a.chance = 0.05; a.cooldownSeconds = 3.0; a.poisonTicks = 20; yield a; }
			case 7 -> slow(b + 1, 1, 0.05, 3.0, 0.5); // 腐化微触
			case 8 -> { MeleeAffix a = passive(b + 1, 1, null, MeleeAffix.Op.LIFESTEAL); a.percent = 0.005; a.amount = 1.0; yield a; }
			case 9 -> { MeleeAffix a = def(b + 1, 1, null, MeleeAffix.Op.IGNITE_TARGET); a.chance = 0.05; a.cooldownSeconds = 3.0; a.igniteTicks = 20; yield a; }
			case 10 -> { MeleeAffix a = def(b + 1, 1, null, MeleeAffix.Op.ABSORB_SELF); a.chance = 0.05; a.cooldownSeconds = 5.0; a.absorb = 1.0; a.absorbTicks = 40; yield a; }
			case 11 -> slow(b + 1, 1, 0.05, 3.0, 0.5); // 麻痹微电
			case 12 -> { MeleeAffix a = hit(b + 1, 1, AozheElement.METAL, 0.05, 4.0, 1.0); a.op = MeleeAffix.Op.XP_SELF; a.element = AozheElement.METAL; a.amount = 1.0; a.damage = 1.0; yield a; }
			case 13 -> slow(b + 1, 1, 0.05, 3.0, 0.5); // 岩刺微
			default -> { MeleeAffix a = def(b + 1, 1, null, MeleeAffix.Op.KNOCKBACK_TARGET); a.chance = 0.05; a.cooldownSeconds = 3.0; a.knockback = 0.1; yield a; }
		};
		list.add(a1);

		// 2: T1 亲和：元素伤害+2%，附带微弹
		MeleeAffix a2 = passive(b + 2, 1, elem, MeleeAffix.Op.ELEMENT_BONUS);
		a2.percent = 2.0;
		a2.flag = true;
		list.add(a2);

		// 3: T1 特色
		MeleeAffix a3 = switch (e) {
			case 0 -> { MeleeAffix a = passive(b + 3, 1, null, MeleeAffix.Op.LIFESTEAL); a.percent = 0.005; a.amount = 1.0; yield a; }
			case 1, 13 -> { MeleeAffix a = def(b + 3, 1, null, MeleeAffix.Op.ABSORB_SELF); a.chance = 0.05; a.cooldownSeconds = 5.0; a.absorb = 1.0; a.absorbTicks = 40; yield a; }
			case 2, 6, 9, 11 -> { MeleeAffix a = aoe(b + 3, 1, elem, 0.05, 4.0, 1.0, 2.0); yield a; }
			case 3, 5 -> { MeleeAffix a = def(b + 3, 1, null, MeleeAffix.Op.KILL_HEAL); a.chance = 0.05; a.cooldownSeconds = 5.0; a.heal = 1.0; yield a; }
			case 4, 14 -> { MeleeAffix a = def(b + 3, 1, null, MeleeAffix.Op.SPEED_SELF); a.chance = 0.05; a.cooldownSeconds = 6.0; a.ticks = 20; yield a; }
			case 7, 8 -> { MeleeAffix a = def(b + 3, 1, elem, MeleeAffix.Op.WITHER_TARGET); a.chance = 0.05; a.cooldownSeconds = 4.0; a.poisonTicks = 10; yield a; }
			case 10 -> { MeleeAffix a = hit(b + 3, 1, AozheElement.HEAVEN, 0.05, 3.0, 1.0); a.undeadOnly = true; yield a; }
			case 12 -> { MeleeAffix a = def(b + 3, 1, null, MeleeAffix.Op.ARMOR_BREAK); a.chance = 0.05; a.cooldownSeconds = 5.0; a.armorBreak = 1.0; a.ticks = 40; yield a; }
			default -> hit(b + 3, 1, elem, 0.05, 4.0, 1.0);
		};
		list.add(a3);

		// 4: T2 命中8%造成2点元素伤害 CD3s
		MeleeAffix a4 = hit(b + 4, 2, elem, 0.08, 3.0, 2.0);
		if (e == 0) {
			a4.reflectAmount = 1.0;
			a4.ticks = 60;
		}
		list.add(a4);

		// 5: T2 特色
		MeleeAffix a5 = switch (e) {
			case 0 -> slow(b + 5, 2, 0.08, 4.0, 1.5);
			case 1 -> slow(b + 5, 2, 0.08, 4.0, 1.5);
			case 2, 9 -> { MeleeAffix a = def(b + 5, 2, null, MeleeAffix.Op.IGNITE_TARGET); a.chance = 0.08; a.cooldownSeconds = 4.0; a.igniteTicks = 40; yield a; }
			case 3 -> slow(b + 5, 2, 0.08, 4.0, 1.5);
			case 4 -> { MeleeAffix a = def(b + 5, 2, null, MeleeAffix.Op.BLIND_TARGET); a.chance = 0.08; a.cooldownSeconds = 6.0; a.blindTicks = 20; yield a; }
			case 5 -> { MeleeAffix a = hit(b + 5, 2, AozheElement.LIGHT, 0.08, 4.0, 2.0); a.undeadOnly = true; yield a; }
			case 6 -> { MeleeAffix a = def(b + 5, 2, AozheElement.POISON, MeleeAffix.Op.WITHER_TARGET); a.chance = 0.08; a.cooldownSeconds = 4.0; a.poisonTicks = 40; yield a; }
			case 7 -> { MeleeAffix a = def(b + 5, 2, null, MeleeAffix.Op.ARMOR_BREAK); a.chance = 0.08; a.cooldownSeconds = 6.0; a.armorBreak = 1.0; a.ticks = 60; yield a; }
			case 8 -> { MeleeAffix a = def(b + 5, 2, null, MeleeAffix.Op.KILL_HEAL); a.chance = 0.05; a.cooldownSeconds = 6.0; a.heal = 2.0; yield a; }
			case 10 -> { MeleeAffix a = def(b + 5, 2, null, MeleeAffix.Op.ABSORB_SELF); a.chance = 0.08; a.cooldownSeconds = 6.0; a.absorb = 2.0; a.absorbTicks = 60; yield a; }
			case 11 -> slow(b + 5, 2, 0.08, 4.0, 1.0);
			case 12 -> { MeleeAffix a = def(b + 5, 2, null, MeleeAffix.Op.KILL_XP); a.chance = 0.08; a.cooldownSeconds = 5.0; a.amount = 1.0; yield a; }
			case 13 -> slow(b + 5, 2, 0.08, 4.0, 1.5);
			default -> { MeleeAffix a = def(b + 5, 2, null, MeleeAffix.Op.KNOCKBACK_TARGET); a.chance = 0.08; a.cooldownSeconds = 4.0; a.knockback = 0.25; yield a; }
		};
		list.add(a5);

		// 6: 元素祝福被动 +4%
		MeleeAffix a6 = passive(b + 6, 2, elem, MeleeAffix.Op.ELEMENT_BONUS);
		a6.percent = 4.0;
		list.add(a6);

		// 7: T2 特色
		MeleeAffix a7 = switch (e) {
			case 0 -> { MeleeAffix a = def(b + 7, 2, null, MeleeAffix.Op.KILL_HEAL); a.chance = 0.05; a.cooldownSeconds = 5.0; a.heal = 1.0; yield a; }
			case 1, 10, 13 -> { MeleeAffix a = def(b + 7, 2, null, MeleeAffix.Op.KILL_ABSORB); a.chance = 0.05; a.cooldownSeconds = 6.0; a.absorb = 2.0; a.absorbTicks = 60; yield a; }
			case 2 -> { MeleeAffix a = def(b + 7, 2, AozheElement.FIRE, MeleeAffix.Op.KILL_AOE); a.chance = 0.05; a.cooldownSeconds = 6.0; a.damage = 1.0; a.radius = 2.0; yield a; }
			case 3 -> { MeleeAffix a = def(b + 7, 2, null, MeleeAffix.Op.KILL_HEAL); a.chance = 0.05; a.cooldownSeconds = 8.0; a.heal = 2.0; yield a; }
			case 4 -> { MeleeAffix a = def(b + 7, 2, AozheElement.SHADOW, MeleeAffix.Op.ELEMENT_VULN); a.chance = 0.08; a.cooldownSeconds = 5.0; a.percent = 3.0; a.ticks = 60; yield a; }
			case 5, 9 -> { MeleeAffix a = def(b + 7, 2, null, MeleeAffix.Op.KILL_ABSORB); a.chance = 0.05; a.cooldownSeconds = 8.0; a.absorb = 2.0; a.absorbTicks = 60; yield a; }
			case 6, 12 -> { MeleeAffix a = def(b + 7, 2, null, MeleeAffix.Op.ARMOR_BREAK); a.chance = 0.08; a.cooldownSeconds = e == 6 ? 5.0 : 6.0; a.armorBreak = e == 6 ? 1.0 : 2.0; a.ticks = 60; yield a; }
			case 7, 8 -> { MeleeAffix a = def(b + 7, 2, elem, MeleeAffix.Op.WITHER_TARGET); a.chance = 0.08; a.cooldownSeconds = 5.0; a.poisonTicks = e == 8 ? 30 : 40; yield a; }
			case 14 -> { MeleeAffix a = def(b + 7, 2, null, MeleeAffix.Op.KILL_SPEED); a.chance = 0.05; a.cooldownSeconds = 6.0; a.ticks = 20; yield a; }
			default -> { MeleeAffix a = hit(b + 7, 2, AozheElement.HEAVEN, 0.08, 4.0, 2.0); a.undeadOnly = true; yield a; }
		};
		list.add(a7);

		// 8: T3 命中10%对2格内造成3点元素伤害 (雷：对2个目标)
		MeleeAffix a8 = e == 11 ? aoe(b + 8, 3, elem, 0.10, 6.0, 3.0, 8.0) : aoe(b + 8, 3, elem, 0.10, 6.0, 3.0, 2.0);
		if (e == 11) {
			a8.maxTargets = 2;
		}
		if (e == 0 || e == 1 || e == 3) {
			a8.slowTicks = 30;
		}
		if (e == 13) {
			a8.slowTicks = 20;
		}
		if (e == 14) {
			a8.knockback = 0.3;
		}
		list.add(a8);

		// 9: 元素之怒 +8%
		MeleeAffix a9 = passive(b + 9, 3, elem, MeleeAffix.Op.ELEMENT_BONUS);
		a9.percent = 8.0;
		list.add(a9);

		// 10: T3 特色
		MeleeAffix a10 = switch (e) {
			case 0, 8 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.LIFESTEAL); a.percent = 0.01; a.amount = 3.0; yield a; }
			case 1 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "slowed"; a.conditionPercent = 4.0; yield a; }
			case 2 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "burning"; a.conditionPercent = 4.0; yield a; }
			case 3 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "wet"; a.conditionPercent = 4.0; yield a; }
			case 4 -> { MeleeAffix a = def(b + 10, 3, null, MeleeAffix.Op.KILL_HEAL); a.chance = 0.05; a.cooldownSeconds = 8.0; a.heal = 2.0; yield a; }
			case 5, 10 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "undead"; a.conditionPercent = 4.0; yield a; }
			case 6 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "poisoned"; a.conditionPercent = 4.0; yield a; }
			case 7 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "armored"; a.conditionPercent = 4.0; yield a; }
			case 9 -> { MeleeAffix a = passive(b + 10, 3, AozheElement.HELL, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "low_hp_hell"; a.conditionPercent = 4.0; yield a; }
			case 11 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.CONDITION_DAMAGE); a.condition = "slowed"; a.conditionPercent = 4.0; yield a; }
			case 12 -> { MeleeAffix a = def(b + 10, 3, null, MeleeAffix.Op.KILL_EXTRA_LOOT); a.chance = 0.05; a.cooldownSeconds = 10.0; yield a; }
			case 13 -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.KNOCKBACK_RESIST); a.amount = 0.05; yield a; }
			default -> { MeleeAffix a = passive(b + 10, 3, null, MeleeAffix.Op.ATTACK_SPEED); a.percent = 4.0; yield a; }
		};
		list.add(a10);

		// 11: T4 命中12% CD8s
		MeleeAffix a11 = switch (e) {
			case 0 -> { MeleeAffix a = hit(b + 11, 4, AozheElement.NATURE, 0.12, 8.0, 5.0); a.rootTicks = 10; a.bossTicks = 10; a.slowTicks = 10; a.slowAmp = 1; yield a; }
			case 1 -> { MeleeAffix a = hit(b + 11, 4, AozheElement.ICE, 0.12, 8.0, 5.0); a.rootTicks = 16; a.bossTicks = 16; a.slowTicks = 16; a.slowAmp = 1; yield a; }
			case 2 -> aoe(b + 11, 4, AozheElement.FIRE, 0.12, 8.0, 5.0, 3.0);
			case 3 -> { MeleeAffix a = aoe(b + 11, 4, AozheElement.WATER, 0.12, 8.0, 5.0, 3.0); a.knockback = 0.5; yield a; }
			case 4 -> { MeleeAffix a = hit(b + 11, 4, AozheElement.SHADOW, 0.12, 8.0, 5.0); a.slowTicks = 20; yield a; }
			case 5 -> { MeleeAffix a = hit(b + 11, 4, AozheElement.LIGHT, 0.12, 8.0, 5.0); a.bonusUndead = 2; yield a; }
			case 6 -> { MeleeAffix a = aoe(b + 11, 4, AozheElement.POISON, 0.12, 8.0, 5.0, 3.0); a.poisonTicks = 60; yield a; }
			case 7 -> { MeleeAffix a = aoe(b + 11, 4, AozheElement.CORRUPTION, 0.12, 8.0, 5.0, 3.0); a.armorBreak = 2.0; a.ticks = 60; yield a; }
			case 8 -> { MeleeAffix a = hit(b + 11, 4, AozheElement.DEATH, 0.12, 8.0, 5.0); a.heal = 3.0; a.flag = true; yield a; }
			case 9 -> { MeleeAffix a = aoe(b + 11, 4, AozheElement.HELL, 0.12, 8.0, 5.0, 3.0); a.igniteTicks = 40; yield a; }
			case 10 -> { MeleeAffix a = hit(b + 11, 4, AozheElement.HEAVEN, 0.12, 8.0, 5.0); a.heal = 1.0; yield a; }
			case 11 -> aoe(b + 11, 4, AozheElement.LIGHTNING, 0.12, 8.0, 5.0, 3.0);
			case 12 -> { MeleeAffix a = hit(b + 11, 4, AozheElement.METAL, 0.12, 8.0, 5.0); a.armorBreak = 3.0; a.ticks = 60; yield a; }
			case 13 -> { MeleeAffix a = aoe(b + 11, 4, AozheElement.EARTH, 0.12, 8.0, 5.0, 3.0); a.slowTicks = 30; yield a; }
			default -> { MeleeAffix a = aoe(b + 11, 4, AozheElement.WIND, 0.12, 8.0, 5.0, 3.0); a.pull = true; a.pullTicks = 6; yield a; } // 龙卷术：牵引0.3秒
		};
		list.add(a11);

		// 12: T5 命中10% CD12s
		MeleeAffix a12 = switch (e) {
			case 0 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.NATURE, 0.10, 12.0, 8.0, 3.0); a.heal = 2.0; yield a; }
			case 1 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.ICE, 0.10, 12.0, 8.0, 3.0); a.rootTicks = 24; a.bossTicks = 40; a.slowTicks = 40; a.slowAmp = 1; yield a; }
			case 2 -> { MeleeAffix a = hit(b + 12, 5, AozheElement.FIRE, 0.10, 12.0, 8.0); a.igniteTicks = 60; yield a; }
			case 3 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.WATER, 0.10, 12.0, 8.0, 3.0); a.pull = true; a.pullTicks = 10; yield a; } // 深海漩涡：牵引0.5秒
			case 4 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.SHADOW, 0.10, 12.0, 8.0, 3.0); a.blindTicks = 20; yield a; }
			case 5 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.LIGHT, 0.10, 12.0, 8.0, 3.0); a.heal = 2.0; a.absorb = 2.0; a.absorbTicks = 60; yield a; }
			case 6 -> { MeleeAffix a = hit(b + 12, 5, AozheElement.POISON, 0.10, 12.0, 8.0); a.poisonTicks = 80; yield a; }
			case 7 -> { MeleeAffix a = hit(b + 12, 5, AozheElement.CORRUPTION, 0.10, 12.0, 8.0); a.witherTicks = 40; yield a; }
			case 8 -> { MeleeAffix a = hit(b + 12, 5, AozheElement.DEATH, 0.10, 12.0, 8.0); a.op = MeleeAffix.Op.ALL_VULN; a.percent = 5.0; a.ticks = 60; yield a; }
			case 9 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.HELL, 0.10, 12.0, 8.0, 3.0); a.igniteTicks = 60; yield a; }
			case 10 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.HEAVEN, 0.10, 12.0, 8.0, 3.0); a.absorb = 3.0; a.absorbTicks = 60; yield a; }
			case 11 -> { MeleeAffix a = hit(b + 12, 5, AozheElement.LIGHTNING, 0.10, 12.0, 8.0); a.rootTicks = 20; a.bossTicks = 40; a.slowTicks = 40; a.slowAmp = 1; yield a; }
			case 12 -> { MeleeAffix a = hit(b + 12, 5, AozheElement.METAL, 0.10, 12.0, 8.0); a.amount = 1.0; a.flag = true; yield a; }
			case 13 -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.EARTH, 0.10, 12.0, 8.0, 3.0); a.knockback = 0.5; yield a; }
			default -> { MeleeAffix a = aoe(b + 12, 5, AozheElement.WIND, 0.10, 12.0, 8.0, 3.0); a.knockback = 0.5; a.flag = true; a.ticks = 20; yield a; }
		};
		list.add(a12);
	}

	private static void buildUniversal(List<MeleeAffix> list) {
		MeleeAffix a = passive(196, 1, null, MeleeAffix.Op.ELEMENT_BONUS);
		a.percent = 1.0;
		list.add(a);
		a = passive(197, 2, null, MeleeAffix.Op.ELEMENT_COOLDOWN);
		a.percent = 5.0;
		list.add(a);
		a = passive(198, 3, null, MeleeAffix.Op.ELEMENT_RESONANCE);
		a.percent = 3.0;
		a.ticks = 100;
		a.cooldownSeconds = 10.0;
		list.add(a);
		a = passive(199, 4, null, MeleeAffix.Op.ELEMENT_SHIELD);
		a.absorb = 2.0;
		a.absorbTicks = 60;
		a.cooldownSeconds = 15.0;
		list.add(a);
		a = def(200, 5, null, MeleeAffix.Op.RANDOM_T3);
		a.chance = 0.05;
		a.cooldownSeconds = 20.0;
		a.damage = 3.0;
		a.radius = 2.0;
		a.amount = 8.0;
		list.add(a);
	}
}
