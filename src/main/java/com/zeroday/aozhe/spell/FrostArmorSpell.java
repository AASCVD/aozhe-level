package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * 寒霜护甲（优秀品质，不可升级 Lv.1）：吟唱 4.2 秒（84t），法力消耗为最大法力 6%，冷却 9 分钟（10800t）。
 * 获得寒霜护甲 1 分钟（1200t）：受击时对攻击者施加 10% 缓慢，持续 2 秒（40t）。
 */
public final class FrostArmorSpell implements Spell {
	public static final Identifier ID = AozheMod.id("frost_armor");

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
		return 84.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 10800.0;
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
		FrostArmorManager.activate(context.player(), FrostArmorManager.DURATION_TICKS);
		context.player().sendSystemMessage(Component.translatable("message.aozhe.spell.frost_armor.cast",
				FrostArmorManager.DURATION_TICKS / 20, (int) (FrostArmorManager.SLOW_TICKS / 20.0)));
	}
}
