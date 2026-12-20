package com.zeroday.aozhe.api;

public enum SkillCastResult {
	/** 成功施放（扣法力、进冷却）。 */
	SUCCESS,
	/** 效果未生效（不扣法力、不进冷却）。 */
	FAILED,
	/** 法力不足。 */
	NO_MANA,
	/** 冷却中。 */
	ON_COOLDOWN,
	/** 未注册的技能 id。 */
	UNKNOWN_SKILL
}
