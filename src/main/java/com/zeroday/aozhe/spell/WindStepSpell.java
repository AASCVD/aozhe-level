package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 疾风步（普通品质，可升级）：吟唱 1.8 秒（36t），法力 60，冷却 35 秒（700t）。
 * 移动速度 +25%（每技能等级 +0.8%，上限 +40%），持续 6 秒（120t），期间免疫摔落伤害；受到玩家伤害后提前结束。
 */
public final class WindStepSpell implements Spell {
	public static final Identifier ID = AozheMod.id("wind_step");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 60.0;
	}

	@Override
	public double baseChantTicks() {
		return 36.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 700.0;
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
		double percent = Math.min(WindStepManager.MAX_SPEED_PERCENT,
				WindStepManager.BASE_SPEED_PERCENT + Math.max(0, level - 1) * WindStepManager.SPEED_PERCENT_PER_LEVEL
						+ Math.max(0, wandLevel - 1) * 0.5);
		WindStepManager.activate(player, percent, WindStepManager.DURATION_TICKS);
	}
}
