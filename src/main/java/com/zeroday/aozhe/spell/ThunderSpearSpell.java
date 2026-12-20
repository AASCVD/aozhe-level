package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 雷矛（稀有品质，不可升级 Lv.1）：吟唱 5.0 秒（100t），法力消耗为最大法力 8%，冷却 15 分钟（18000t）。
 * 向前方投出雷矛飞行 5 秒（100t），命中造成 250 点雷伤害并麻痹 5 秒；被击中的敌人获得 5 秒雷链效果，
 * 每 0.5 秒释放一次雷链攻击周围敌人与自身（每次 20 点伤害）。
 */
public final class ThunderSpearSpell implements Spell {
	public static final Identifier ID = AozheMod.id("thunder_spear");
	public static final double BASE_SPEAR_DAMAGE = 250.0;
	public static final double BASE_CHAIN_DAMAGE = 20.0;
	public static final int PARALYZE_TICKS = 100;
	public static final int CHAIN_TICKS = 100;
	public static final int CHAIN_INTERVAL = 10;
	public static final double CHAIN_RADIUS = 5.0;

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
		return 8.0;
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
		return WandQuality.RARE;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		CastRuntime runtime = context.runtime();
		double runtimeDamage = runtime != null ? runtime.damageMultiplier() : 1.0;
		double power = 1.0 + context.spellPowerPercent() / 100.0;
		double flatSpellBonus = runtime != null ? runtime.flatDamageBonus() : 0.0;
		double spearDamage = BASE_SPEAR_DAMAGE * power * runtimeDamage + flatSpellBonus;
		double chainDamage = BASE_CHAIN_DAMAGE * power * runtimeDamage + flatSpellBonus;
		SpellVisuals.thunderSpearCast(player, spearDamage, chainDamage, runtime);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.thunder_spear.cast",
				WandServiceFmt.fmt(spearDamage), WandServiceFmt.fmt(chainDamage)));
	}
}
