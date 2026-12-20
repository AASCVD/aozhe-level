package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 冰锤（优秀品质）：吟唱 6 秒（120t），法力 140，冷却 15 分钟（18000t）。
 * 附近 10 格怪物升空 0.5 秒，落地后 70% 缓慢；原地生成 20 秒寒冰场（10 格内移速 -10%，每秒 -5% 最大生命持续 7 秒）。
 */
public final class IceHammerSpell implements Spell {
	public static final Identifier ID = AozheMod.id("ice_hammer");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 140.0;
	}

	@Override
	public double baseChantTicks() {
		return 120.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 18000.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.UNCOMMON;
	}

	@Override
	public int maxLevel() {
		return 1; // 冰锤效果为固定百分比/固定时长，未写可升级成长 → 不可升级
	}

	@Override
	public void execute(SpellCastContext context) {
		IceHammerManager.cast(context.player(), context.runtime());
	}
}
