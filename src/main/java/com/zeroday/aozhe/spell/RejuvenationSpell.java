package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 复春：吟唱 2.3s（46 tick），法力 70，冷却 1 分钟（1200 tick）。
 * 恢复自身 20% 最大生命（随法杖等级每级 +5% 可升至上限 70%，再受法术强度/治疗加成影响，最终仍封顶 70%），
 * 并获得抗性提升 II 10 秒（200 tick）。
 */
public final class RejuvenationSpell implements Spell {
	public static final Identifier ID = AozheMod.id("rejuvenation");
	public static final double MAX_HEAL_PERCENT = 70.0;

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
		return 46.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 1200.0;
	}

	@Override
	public int maxLevel() {
		return INFINITE_LEVEL;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		double basePercent = 0.20;
		double multiplier = 1.0 + (context.spellPowerPercent() + context.healBonus()) / 100.0;
		double runtimeHeal = context.runtime() != null ? context.runtime().healingMultiplier() : 1.0;
		double percent = Math.min(0.70, basePercent * multiplier * runtimeHeal);
		float heal = (float) (player.getMaxHealth() * percent);
		player.heal(heal);
		double runtimeDuration = context.runtime() != null ? context.runtime().durationMultiplier() : 1.0;
		int resistanceTicks = Math.max(1, (int) Math.round(200.0 * runtimeDuration));
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, resistanceTicks, 1));
		SpellVisuals.rejuvenation(player);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.rejuvenation.cast",
				WandServiceFmt.fmt(percent * 100.0), WandServiceFmt.fmt(heal)));
	}
}
