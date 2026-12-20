package com.zeroday.aozhe.wand;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** 法杖品质随机生成：属性出现概率、额外加强、特殊属性条数与数值全部按需求文档/默认表计算。 */
public final class WandRoller {
	private WandRoller() {
	}

	public static WandData roll(RandomSource random, WandQuality quality) {
		int tier = quality.tier();
		boolean hasSpellPower = random.nextDouble() * 100.0 < quality.spellPowerPresenceChance();
		double spellPowerBase = WandData.SPELL_POWER_BASE;
		if (hasSpellPower) {
			double mult = 1.0;
			for (double[] enhancement : quality.spellPowerEnhancements()) {
				if (random.nextDouble() < enhancement[0]) {
					mult *= 1.0 + enhancement[1];
				}
			}
			spellPowerBase = round2(WandData.SPELL_POWER_BASE * mult);
		}
		boolean hasManaCost = random.nextDouble() * 100.0 < quality.manaCostPresenceChance();
		double manaCostBase = WandData.MANA_COST_BASE;
		if (hasManaCost) {
			double mult = 1.0;
			for (double[] enhancement : quality.manaCostEnhancements()) {
				if (random.nextDouble() < enhancement[0]) {
					mult *= 1.0 + enhancement[1];
				}
			}
			manaCostBase = round2(WandData.MANA_COST_BASE * mult);
		}

		int count = quality.minSpecial() + random.nextInt(quality.maxSpecial() - quality.minSpecial() + 1);
		List<String> pool = new ArrayList<>(List.of(WandSpecialAttr.POOL));
		List<WandSpecialAttr> attrs = new ArrayList<>();
		for (int i = 0; i < count && !pool.isEmpty(); i++) {
			String id = pool.remove(random.nextInt(pool.size()));
			attrs.add(new WandSpecialAttr(id, WandSpecialAttr.defaultValue(id)));
		}

		WandData base = new WandData(tier, 1, hasSpellPower, spellPowerBase, hasManaCost, manaCostBase, attrs, List.of());
		return base.withInstalledSpell(-1, null);
	}

	public static WandQuality randomQuality(RandomSource random) {
		return WandQuality.byIndex(random.nextInt(WandQuality.values().length));
	}

	private static double round1(double value) {
		return Math.round(value * 10.0) / 10.0;
	}

	private static double round2(double value) {
		return Math.round(value * 100.0) / 100.0;
	}
}
