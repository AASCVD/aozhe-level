package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 史诗·奥能球（EPIC，不可升级 Lv.1）：
 * - 吟唱 2 秒（40t），法力 1% 上限，冷却 24 分钟（28800t）；
 * - 吟唱完毕立即释放：发射缓慢奥能大球，飞行 10 秒，命中敌人/障碍爆炸，范围 5 格破坏地形，造成 120 点基础伤害；
 * - 吟唱完毕长按：每秒消耗 2% 最大法力并充能一次，每次奥能球大小/伤害/飞行距离/速度/爆炸范围 +2%；
 *   法力耗尽或松手时发射；伤害上限无限。
 * 怪物携带概率 0，仅宝箱额外掉落技能书。
 */
public final class ArcaneOrbSpell implements Spell {
	public static final Identifier ID = AozheMod.id("arcane_orb");
	public static final double BASE_DAMAGE = 120.0;
	public static final double BASE_RADIUS = 5.0;
	public static final int FLIGHT_TICKS = 200;
	public static final double BASE_SPEED = 0.25;
	public static final double CHARGE_MANA_PERCENT_PER_STEP = 2.0;
	/** 每次充能间隔：10 tick（0.5 秒，比原来快一倍）。 */
	public static final int CHARGE_INTERVAL_TICKS = 10;
	public static final double CHARGE_BONUS_PERCENT_PER_STEP = 2.0;
	public static final int GRACE_TICKS = 6;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 0.0;
	}

	@Override
	public double manaCostPercentOfMax() {
		return 1.0;
	}

	@Override
	public double baseChantTicks() {
		return 40.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 28800.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.EPIC;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public boolean canBeMobCarried() {
		return false;
	}

	@Override
	public void execute(SpellCastContext context) {
		// G 界面/API 施放走立即释放（0 充能）
		ArcaneOrbManager.fireImmediate(context);
	}
}
