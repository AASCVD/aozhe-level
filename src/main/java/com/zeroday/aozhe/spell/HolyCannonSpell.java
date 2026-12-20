package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 史诗·圣光炮（可升级）：吟唱 5 秒，消耗最大法力 3%，冷却 24 分钟。
 * - 吟唱完毕立即释放：1 秒粗激光，范围 300，每 0.1 秒 3 + 0.2% 目标最大生命；
 * - 吟唱完毕长按：持续粗激光，范围 400，每 0.1 秒 4 + 0.3% 目标最大生命，每秒 -3% 最大法力，
 *   降低视角移动速度与移动速度；5 秒获得【超频】(-0.5% 最大生命/秒)，10 秒获得【极限】(-2% 最大生命/秒、+3% 耗蓝)；
 *   持续超过 15 秒后结束获得 4 分钟【透支】：法力恢复/生命恢复/法术伤害 -90%、移速 -30%、攻击力 -60%。
 * 伤害上限：固定 1200 亿 + 目标最大生命 15%（受技能等级/法杖倍率成长）。
 * 怪物携带概率 0，只能由宝箱额外掉落技能书。
 */
public final class HolyCannonSpell implements Spell {
	public static final Identifier ID = AozheMod.id("holy_cannon");
	public static final double BASE_FLAT_IMMEDIATE = 3.0;
	public static final double BASE_PERCENT_IMMEDIATE = 0.002;
	public static final double BASE_FLAT_CHANNEL = 4.0;
	public static final double BASE_PERCENT_CHANNEL = 0.003;
	public static final double FLAT_CAP = 120_000_000_000.0;
	public static final double PERCENT_CAP = 0.15;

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
		return 3.0;
	}

	@Override
	public double baseChantTicks() {
		return 100.0;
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
	public void execute(SpellCastContext context) {
		// G 界面/API 自动吟唱完毕即视为“立即释放”：发射 1 秒粗激光。
		HolyCannonManager.fireImmediate(context.player(), context.wandLevel(), context.spellPowerPercent(),
				context.healBonus(), context.bladeBonus(), context.runtime());
	}
}
