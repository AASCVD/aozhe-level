package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * 剑刃：吟唱 1.5s（30 tick），法力 20，冷却 1 秒（20 tick）。
 * 向前方射出剑刃飞行 4 秒（80 tick），基础伤害 15，随法杖等级翻倍成长，受法术强度/剑刃加成影响，伤害上限 150 亿。
 */
public final class BladeSpell implements Spell {
	public static final Identifier ID = AozheMod.id("blade");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 20.0;
	}

	@Override
	public double baseChantTicks() {
		return 30.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 20.0;
	}

	@Override
	public int maxLevel() {
		return INFINITE_LEVEL;
	}

	@Override
	public void execute(SpellCastContext context) {
		double damage = SpellCastManager.spawnBlade(context);
		context.player().sendSystemMessage(Component.translatable("message.aozhe.spell.blade.cast", WandServiceFmt.fmt(damage)));
	}
}
