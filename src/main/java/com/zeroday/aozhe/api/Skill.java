package com.zeroday.aozhe.api;

import net.minecraft.resources.Identifier;

/**
 * 技能接口。其他模组/附属可通过 {@link SkillRegistry#register(Skill)} 注册技能，
 * 或通过 {@link AozheApi#castSkill(Identifier, net.minecraft.server.level.ServerPlayer)} 触发技能。
 */
public interface Skill {
	/** 全局唯一 id，例如 aozhe:arcane_bolt。 */
	Identifier id();

	/** 每次成功施放消耗的法力。 */
	double manaCost();

	/** 成功施放后的冷却时间（tick）。 */
	int cooldownTicks();

	/**
	 * 执行技能效果。返回 SUCCESS 时框架才会扣法力并进入冷却；
	 * 返回 FAILED 表示目标无效等未生效情况，不扣法力不进冷却。
	 */
	SkillCastResult cast(SkillContext context);
}
