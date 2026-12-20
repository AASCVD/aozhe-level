package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 冰霜陷阱（优秀品质，不可升级 Lv.1）：吟唱 4.0 秒（80t），法力消耗为最大法力 6%，冷却 18 分钟（21600t）。
 * 在脚下放置隐藏陷阱，持续 10 分钟（12000t），触发半径 6 格；触发时对范围内敌人减速 80% 持续 10 秒，
 * 并施加 5 秒冰霜效果（吟唱速度 -30%）。
 */
public final class FrostTrapSpell implements Spell {
	public static final Identifier ID = AozheMod.id("frost_trap");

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
		return 6.0;
	}

	@Override
	public double baseChantTicks() {
		return 80.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 21600.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.UNCOMMON;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		FrostTrapManager.place(context.player());
	}
}
