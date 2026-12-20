package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 震荡箭（优秀品质，可升级，无限等级）：吟唱 2.4 秒（48t），法力 120，冷却 2 分钟（2400t）。
 * 向前方射出震荡箭飞行 10 秒（200t），命中造成 80 点基础伤害并击退 4 格；伤害上限 500 亿。
 */
public final class ShockArrowSpell implements Spell {
	public static final Identifier ID = AozheMod.id("shock_arrow");
	public static final double BASE_DAMAGE = 80.0;
	public static final double DAMAGE_CAP = 50_000_000_000.0;
	public static final double KNOCKBACK_BLOCKS = 4.0;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 120.0;
	}

	@Override
	public double baseChantTicks() {
		return 48.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 2400.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.UNCOMMON;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		CastRuntime runtime = context.runtime();
		double runtimeDamage = runtime != null ? runtime.damageMultiplier() : 1.0;
		double flatSpellBonus = runtime != null ? runtime.flatDamageBonus() : 0.0;
		double damage = Math.min(DAMAGE_CAP, BASE_DAMAGE * (1.0 + context.spellPowerPercent() / 100.0) * runtimeDamage + flatSpellBonus);
		SpellVisuals.shockArrowCast(player, damage, runtime);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.shock_arrow.cast",
				WandServiceFmt.fmt(damage), WandServiceFmt.fmt(KNOCKBACK_BLOCKS)));
	}
}
