package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 荆棘皮（普通品质，可升级）：吟唱 2.5 秒（50t），法力 75，冷却 50 秒（1000t）。
 * 获得荆棘效果 8 秒（160t）：受到近战攻击时反弹 3% 伤害（每技能等级 +0.5%，上限 15%），单次反弹上限 15 点；
 * PVP 中对玩家反弹比例固定降为 1%，且不触发控制。
 */
public final class ThornsSkinSpell implements Spell {
	public static final Identifier ID = AozheMod.id("thorns_skin");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 75.0;
	}

	@Override
	public double baseChantTicks() {
		return 50.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 1000.0;
	}

	@Override
	public int maxLevel() {
		return INFINITE_LEVEL;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		LearnedSpell learned = AozheLevelService.getLearnedSpell(player, ID.toString());
		int level = AozheLevelService.effectiveSpellLevel(player, learned);
		int wandLevel = Math.max(1, context.wandLevel());
		double percent = Math.min(ThornsSkinManager.MAX_REFLECT_PERCENT,
				ThornsSkinManager.BASE_REFLECT_PERCENT + Math.max(0, level - 1) * ThornsSkinManager.REFLECT_PERCENT_PER_LEVEL
						+ Math.max(0, wandLevel - 1) * 0.25);
		ThornsSkinManager.activate(player, percent, ThornsSkinManager.DURATION_TICKS);
	}
}
