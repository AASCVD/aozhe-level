package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 圣骑士盾（优秀品质，不可升级）：吟唱 5 秒（100t），法力消耗 5% 最大法力，冷却 15 分钟（18000t）。
 * 获得环绕护盾 3 分钟：70% 减伤、移速 -20%、可抵挡 3 次即死伤害。
 */
public final class PaladinShieldSpell implements Spell {
	public static final Identifier ID = AozheMod.id("paladin_shield");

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
		return 5.0;
	}

	@Override
	public double baseChantTicks() {
		return 100.0;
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
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		PaladinShieldManager.activate(player, PaladinShieldManager.DURATION_TICKS, PaladinShieldManager.DEATH_BLOCKS);
	}
}
