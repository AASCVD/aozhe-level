package com.zeroday.aozhe.spell;

import net.minecraft.resources.Identifier;
import com.zeroday.aozhe.wand.WandQuality;

/** 法术接口：基础吟唱时间/法力消耗/冷却 + 执行效果。法术强度、法杖等级、特殊属性加成由施法上下文提供。 */
public interface Spell {
	/** 无限等级标记：达到该值视为无等级上限（仅作数据安全边界）。 */
	int INFINITE_LEVEL = 1_000_000;

	Identifier id();

	double baseManaCost();

	double baseChantTicks();

	double baseCooldownTicks();

	void execute(SpellCastContext context);

	/** 该法术可拥有的最高技能书品质：现有法术（复春/剑刃）只有普通品质。 */
	default WandQuality maxQuality() {
		return WandQuality.COMMON;
	}

	/** 法力消耗按最大法力百分比计算（返回 0 表示用 baseManaCost 固定值）。 */
	default double manaCostPercentOfMax() {
		return 0.0;
	}

	/** 该法术可升级到的最高等级；默认无限等级，不可升级法术返回 1。 */
	default int maxLevel() {
		return INFINITE_LEVEL;
	}
}
