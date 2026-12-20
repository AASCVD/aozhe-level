package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 镜面反射（精良品质，不可升级 Lv.1）：吟唱 5.5 秒（110t），法力消耗为最大法力 10%，冷却 18 分钟（21600t）。
 * 获得镜盾 8 秒（160t），反射下一次受到的弹射物伤害 50%。
 */
public final class MirrorReflectionSpell implements Spell {
	public static final Identifier ID = AozheMod.id("mirror_reflection");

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
		return 10.0;
	}

	@Override
	public double baseChantTicks() {
		return 110.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 21600.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.FINE;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		MirrorShieldManager.activate(context.player(), MirrorShieldManager.DURATION_TICKS);
		context.player().sendSystemMessage(net.minecraft.network.chat.Component.translatable(
				"message.aozhe.spell.mirror_reflection.cast", MirrorShieldManager.DURATION_TICKS / 20,
				(int) (MirrorShieldManager.REFLECT_RATIO * 100)));
	}
}
