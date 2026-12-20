package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 稀有·傻瓜蛋（不可升级）：吟唱 1 秒，法力 175，冷却 15 分钟；
 * 在脚下设置闪光陷阱，持续 5 分钟，触发范围 3 格；
 * 触发后目标全屏白屏（含 UI）5 秒后缓慢淡化，期间不能施法。
 */
public final class FlashTrapSpell implements Spell {
	public static final Identifier ID = AozheMod.id("flash_trap");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 175.0;
	}

	@Override
	public double baseChantTicks() {
		return 20.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 18000.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.RARE;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		FlashTrapManager.place(context.player());
	}
}
