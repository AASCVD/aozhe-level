package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 火油瓶（普通品质，可升级）：吟唱 2.2 秒（44t），法力 70，冷却 45 秒（900t）。
 * 向前方 8 格投掷火油，落点半径 3 格燃烧 5 秒，每秒造成 3 点伤害（受法杖等级/法术强度/技能倍率影响，总伤害上限 1 亿）；不破坏方块。
 */
public final class FireOilSpell implements Spell {
	public static final Identifier ID = AozheMod.id("fire_oil");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 70.0;
	}

	@Override
	public double baseChantTicks() {
		return 44.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 900.0;
	}

	@Override
	public int maxLevel() {
		return INFINITE_LEVEL;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		double runtimeDamage = context.runtime() != null ? context.runtime().damageMultiplier() : 1.0;
		double flatSpellBonus = context.runtime() != null ? context.runtime().flatDamageBonus() : 0.0;
		double perTick = 3.0 * (1.0 + context.spellPowerPercent() / 100.0) * runtimeDamage + flatSpellBonus;
		FireOilManager.cast(player, player.getViewVector(1.0F), perTick);
	}
}
