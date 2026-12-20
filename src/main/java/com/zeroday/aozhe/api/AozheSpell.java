package com.zeroday.aozhe.api;

import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 供其他模组/附属注册的新法术接口。
 * 通过 {@link AozheApi#registerSpell(AozheSpell)} 注册后，该法术自动进入：
 * 法术注册表、技能书创造标签（自动生成对应品质技能书）、/aozhe book give、奥秘台学习/升级流程、G 法术界面与法杖施法流程。
 * 法术名称默认取翻译键 spell.&lt;namespace&gt;.&lt;path&gt;。
 */
public interface AozheSpell {
	/** 全局唯一 id，例如 mymod:fireball。 */
	Identifier id();

	/** 固定法力消耗；若 manaCostPercentOfMax() &gt; 0 则忽略此值。 */
	default double manaCost() {
		return 0.0;
	}

	/** 按最大法力百分比消耗（例如 5.0 表示 5%）；默认 0 = 使用 manaCost()。 */
	default double manaCostPercentOfMax() {
		return 0.0;
	}

	/** 基础吟唱时间（tick）。 */
	default double chantTicks() {
		return 20.0;
	}

	/** 基础冷却时间（tick）。 */
	default double cooldownTicks() {
		return 20.0;
	}

	/** 该法术技能书的固定品质（普通/优秀/…）；技能书生成与学习均按此品质。 */
	default WandQuality quality() {
		return WandQuality.COMMON;
	}

	/** 最高技能等级；返回 1 表示不可在奥秘台升级。 */
	default int maxLevel() {
		return 20;
	}

	/**
	 * 是否为攻击型法术：返回 true 时，框架在施放前会按 {@link #guildShieldDamage(AozheSpellContext)} 对玩家准星瞄准中的
	 * 非己方公会护盾（破盾后为核心）结算护盾伤害，与内置攻击法术一致；治疗/增益/位移类请保持 false。
	 */
	default boolean isOffensive() {
		return false;
	}

	/**
	 * 本法术对公会护盾/核心的预估值（单次最终上限 100 万）。默认按与内置攻击法术同档的
	 * 1000 × damageMultiplier() + flatDamageBonus 估算；可在实现中按实际倍率覆盖。
	 */
	default double guildShieldDamage(AozheSpellContext context) {
		return isOffensive() && context != null ? context.estimateGuildShieldDamage(1000.0) : 0.0;
	}

	/** 执行法术效果。返回 SUCCESS 或 FAILED；由框架处理扣蓝/冷却/倍率等前置。 */
	SkillCastResult cast(AozheSpellContext context);
}
