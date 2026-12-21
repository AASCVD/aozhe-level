package com.zeroday.aozhe.melee;

import net.minecraft.network.chat.Component;

/** 把 MeleeAffix 数据转成指南书/侧栏可读的中文效果说明。 */
public final class MeleeAffixText {
	private MeleeAffixText() {
	}

	private static String num(double v) {
		if (Math.abs(v - Math.rint(v)) < 1.0E-9) {
			return Long.toString(Math.round(v));
		}
		return String.format(java.util.Locale.ROOT, "%.3f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	private static String sec(int ticks) {
		return num(ticks / 20.0);
	}

	private static String chance(double c) {
		return num(c * 100.0) + "%";
	}

	private static String elem(MeleeAffix def) {
		return def.element != null ? Component.translatable(def.element.translationKey()).getString() : "";
	}

	private static String cd(MeleeAffix def) {
		return def.cooldownSeconds > 0 ? "，CD " + num(def.cooldownSeconds) + "秒" : "";
	}

	public static String describe(MeleeAffix def) {
		if (def == null) {
			return "";
		}
		String e = elem(def);
		return switch (def.op) {
			case DEAL_DAMAGE -> {
				StringBuilder sb = new StringBuilder();
				sb.append("命中").append(chance(def.chance)).append("对").append(def.undeadOnly ? "亡灵" : "目标")
						.append("造成").append(num(def.damage)).append("点").append(e).append("伤害");
				if (def.bonusUndead > 0) sb.append("，对亡灵额外").append(def.bonusUndead).append("点");
				if (def.slowTicks > 0) sb.append("并减速").append(sec(def.slowTicks)).append("秒");
				if (def.rootTicks > 0) sb.append("并定身").append(sec(def.rootTicks)).append("秒（Boss改减速）");
				if (def.igniteTicks > 0) sb.append("并点燃").append(sec(def.igniteTicks)).append("秒");
				if (def.poisonTicks > 0) sb.append(def.element == com.zeroday.aozhe.api.AozheElement.POISON ? "并中毒" : "并凋零").append(sec(def.poisonTicks)).append("秒");
				if (def.reflectAmount > 0) sb.append("并获得").append(sec(def.ticks)).append("秒反伤").append(num(def.reflectAmount)).append("点");
				if (def.heal > 0) sb.append("并回复").append(num(def.heal)).append("点生命");
				if (def.absorb > 0) sb.append("并获得").append(num(def.absorb)).append("点吸收").append(sec(def.absorbTicks)).append("秒");
				if (def.flag && def.element == com.zeroday.aozhe.api.AozheElement.DEATH) sb.append("，若击杀回复3点生命");
				if (def.flag && def.element == com.zeroday.aozhe.api.AozheElement.METAL) sb.append("，若击杀额外获得经验");
				sb.append(cd(def));
				yield sb.toString();
			}
			case SLOW_TARGET -> "命中" + chance(def.chance) + "减速" + sec(def.slowTicks) + "秒" + cd(def);
			case IGNITE_TARGET -> "命中" + chance(def.chance) + "点燃" + sec(def.igniteTicks) + "秒" + cd(def);
			case BLIND_TARGET -> "命中" + chance(def.chance) + "致盲" + sec(def.blindTicks) + "秒" + cd(def);
			case WITHER_TARGET -> "命中" + chance(def.chance)
					+ (def.element == com.zeroday.aozhe.api.AozheElement.POISON ? "使目标中毒" : "使目标凋零")
					+ sec(def.poisonTicks) + "秒" + cd(def);
			case WET_TARGET -> "命中" + chance(def.chance) + "减速" + sec(def.slowTicks) + "秒并施加潮湿" + sec(def.ticks) + "秒" + cd(def);
			case ABSORB_SELF -> "命中" + chance(def.chance) + "获得" + num(def.absorb) + "点吸收" + sec(def.absorbTicks) + "秒" + cd(def);
			case HEAL_SELF -> "命中" + chance(def.chance) + "回复" + num(def.heal) + "点生命" + cd(def);
			case SPEED_SELF -> "命中" + chance(def.chance) + "获得速度 I " + sec(def.ticks) + "秒" + cd(def);
			case XP_SELF -> "命中" + chance(def.chance) + "造成" + num(def.damage) + "点" + e + "伤害并获得" + num(def.amount) + "点经验" + cd(def);
			case KNOCKBACK_TARGET -> "命中" + chance(def.chance) + "击退 " + num(def.knockback) + " 格" + cd(def);
			case ARMOR_BREAK -> "命中" + chance(def.chance) + "使目标护甲-" + num(def.armorBreak) + "，持续" + sec(def.ticks) + "秒" + cd(def);
			case THORNS_SELF -> "命中" + chance(def.chance) + "获得反伤" + num(def.amount) + "点" + cd(def);
			case MICRO_BOLT -> "命中附带" + e + "元素微弹";
			case LIFESTEAL -> "造成伤害的" + num(def.percent * 100.0) + "%回血，每次最多" + num(def.amount) + "点";
			case ELEMENT_BONUS -> "元素伤害+" + num(def.percent) + "%" + (def.flag ? "，附带" + e + "微弹（命中额外1点" + e + "伤害）" : "");
			case CONDITION_DAMAGE -> switch (def.condition) {
				case "slowed" -> "对减速目标+4%伤害";
				case "burning" -> "对燃烧目标+4%伤害";
				case "wet" -> "对潮湿目标+4%伤害";
				case "undead" -> "对亡灵+4%伤害";
				case "poisoned" -> "对中毒目标+4%伤害";
				case "armored" -> "对护甲目标+4%伤害";
				case "low_hp_hell" -> "生命低于30%时地狱伤害+4%";
				default -> "条件增伤+" + num(def.conditionPercent) + "%";
			};
			case KILL_HEAL -> "击杀" + chance(def.chance) + "回复" + num(def.heal) + "点生命" + cd(def);
			case KILL_ABSORB -> "击杀" + chance(def.chance) + "获得" + num(def.absorb) + "点吸收" + sec(def.absorbTicks) + "秒" + cd(def);
			case KILL_SPEED -> "击杀" + chance(def.chance) + "获得速度 I " + sec(def.ticks) + "秒" + cd(def);
			case KILL_XP -> "击杀" + chance(def.chance) + "获得" + num(def.amount) + "点经验" + cd(def);
			case KILL_EXTRA_LOOT -> "击杀" + chance(def.chance) + "额外进行1次常见掉落判定" + cd(def);
			case KILL_AOE -> "击杀" + chance(def.chance) + "产生小爆炸，对" + num(def.radius) + "格内造成" + num(def.damage) + "点" + e + "伤害" + cd(def);
			case AOE_DAMAGE -> {
				StringBuilder sb = new StringBuilder();
				sb.append("命中").append(chance(def.chance));
				if (def.maxTargets > 0) sb.append("对最多").append(def.maxTargets).append("个目标");
				else sb.append("对").append(num(def.radius)).append("格内敌人");
				sb.append("造成").append(num(def.damage)).append("点").append(e).append("伤害");
				if (def.slowTicks > 0) sb.append("并减速").append(sec(def.slowTicks)).append("秒");
				if (def.igniteTicks > 0) sb.append("并点燃").append(sec(def.igniteTicks)).append("秒");
				if (def.poisonTicks > 0 && !def.pull) sb.append("并中毒").append(sec(def.poisonTicks)).append("秒");
				if (def.witherTicks > 0) sb.append("并凋零").append(sec(def.witherTicks)).append("秒");
				if (def.blindTicks > 0) sb.append("并致盲").append(sec(def.blindTicks)).append("秒");
				if (def.armorBreak > 0) sb.append("并使护甲-").append(num(def.armorBreak)).append("持续").append(sec(def.ticks)).append("秒");
				if (def.knockback > 0) sb.append("并击退").append(num(def.knockback)).append("格");
				if (def.pull) sb.append("并牵引").append(sec(def.pullTicks)).append("秒");
				if (def.heal > 0) sb.append("并回复").append(num(def.heal)).append("点生命");
				if (def.absorb > 0) sb.append("并获得").append(num(def.absorb)).append("点吸收").append(sec(def.absorbTicks)).append("秒");
				sb.append(cd(def));
				yield sb.toString();
			}
			case ELEMENT_VULN -> "命中" + chance(def.chance) + "使目标受到" + e + "伤害+" + num(def.percent) + "%，持续" + sec(def.ticks) + "秒" + cd(def);
			case ALL_VULN -> "命中" + chance(def.chance) + "造成" + num(def.damage) + "点" + e + "伤害，并使目标受伤+" + num(def.percent) + "%持续" + sec(def.ticks) + "秒" + cd(def);
			case ELEMENT_COOLDOWN -> "触发元素法术冷却-" + num(def.percent) + "%";
			case ELEMENT_RESONANCE -> "连续触发不同元素法术后元素伤害+3%，持续5秒，CD10秒";
			case ELEMENT_SHIELD -> "触发元素法术时获得2点吸收3秒，CD15秒";
			case RANDOM_T3 -> "命中5%随机释放一个T3元素法术，CD20秒，单次伤害上限8点";
			case KNOCKBACK_RESIST -> "持有时击退抗性+5%";
			case ATTACK_SPEED -> "攻击速度+4%";
		};
	}
}
