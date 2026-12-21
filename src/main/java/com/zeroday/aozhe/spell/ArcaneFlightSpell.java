package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 精良-奥法飞行（精良品质，不可升级 Lv.1）：吟唱、法力消耗、冷却均为无。
 * 释放后获得“奥法飞行”效果：可飞行，飞行时每秒消耗 20 点法力；
 * 持续飞行 5 分钟后每秒耗蓝 +20，10 分钟后再 +20，15 分钟后再 +2% 最大法力。
 * 再释放一次关闭飞行；落地不飞行时不消耗法力。
 * 玩家奥者等级达到 15 级后自动获得；怪物携带概率为无。
 */
public final class ArcaneFlightSpell implements Spell {
	public static final Identifier ID = AozheMod.id("arcane_flight");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 0.0;
	}

	@Override
	public double baseChantTicks() {
		return 0.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 0.0;
	}

	@Override
	public boolean instantCast() {
		return true;
	}

	@Override
	public boolean canBeMobCarried() {
		return false;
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
		ArcaneFlightManager.toggle(context.player());
	}
}
