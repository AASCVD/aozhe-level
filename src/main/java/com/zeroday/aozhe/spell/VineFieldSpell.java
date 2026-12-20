package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 缠藤（普通品质，可升级）：吟唱 2.6 秒（52t），法力 80，冷却 40 秒（800t）。
 * 前方 10 格地面生成半径 4 格藤蔓领域，持续 8 秒：敌人移速 -35%（随技能等级提升，上限 60%），
 * 每 2 秒受到一次伤害（基础 1，受法杖等级/法术强度/技能倍率影响，领域总伤害上限 5 亿）并禁锢 0.3 秒；
 * 施法者在领域内移速 +10%。
 */
public final class VineFieldSpell implements Spell {
	public static final Identifier ID = AozheMod.id("vines");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 80.0;
	}

	@Override
	public double baseChantTicks() {
		return 52.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 800.0;
	}

	@Override
	public int maxLevel() {
		return INFINITE_LEVEL;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		LearnedSpell learned = AozheLevelService.getLearnedSpell(player, ID.toString());
		int spellLevel = AozheLevelService.effectiveSpellLevel(player, learned);
		int wandLevel = Math.max(1, context.wandLevel());
		double slowPercent = Math.min(VineFieldManager.MAX_SLOW_PERCENT,
				VineFieldManager.BASE_SLOW_PERCENT + Math.max(0, spellLevel - 1) * VineFieldManager.SLOW_PERCENT_PER_LEVEL
						+ Math.max(0, wandLevel - 1) * 0.5);
		double runtimeDamage = context.runtime() != null ? context.runtime().damageMultiplier() : 1.0;
		double flatSpellBonus = context.runtime() != null ? context.runtime().flatDamageBonus() : 0.0;
		double perTick = 1.0 * (1.0 + context.spellPowerPercent() / 100.0) * runtimeDamage + flatSpellBonus;
		VineFieldManager.cast(player, slowPercent, perTick);
	}
}
