package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.element.ElementOpposition;
import com.zeroday.aozhe.element.ElementResistanceRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 普通-自然爆：吟唱 0.5 秒（10t），法力 33，冷却 3 秒（60t）；向前方发射绿色小球，碰到敌人爆炸，
 * 半径 3 格造成 15 点自然元素伤害，最大飞行距离 10 格；可升级，伤害上限 150 亿。
 */
public final class NatureBurstSpell implements Spell {
	public static final Identifier ID = AozheMod.id("nature_burst");
	public static final double BASE_DAMAGE = 15.0;
	public static final double DAMAGE_CAP = 15_000_000_000.0;
	public static final double RANGE = NatureOrbManager.NATURE_BURST_RANGE;
	public static final double RADIUS = NatureOrbManager.NATURE_BURST_RADIUS;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 33.0;
	}

	@Override
	public double baseChantTicks() {
		return 10.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 60.0;
	}

	@Override
	public int maxLevel() {
		return INFINITE_LEVEL;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		CastRuntime runtime = context.runtime();
		double damage = computeDamage(context.spellPowerPercent(), runtime);
		Vec3 dir = player.getViewVector(1.0F).normalize();
		Vec3 start = player.getEyePosition().add(dir.scale(0.9));
		NatureOrbManager.spawnPlayerOrb(level, player, start, dir, damage, runtime);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_burst.cast", WandServiceFmt.fmt(damage)));
	}

	/** 基础 15 ×（1 + 法杖法术强度%）× 运行时倍率 + 固定加伤，封顶 150 亿。 */
	public static double computeDamage(double spellPowerPercent, CastRuntime runtime) {
		double multiplier = runtime != null ? runtime.damageMultiplier() : 1.0;
		double flat = runtime != null ? runtime.flatDamageBonus() : 0.0;
		double value = BASE_DAMAGE * (1.0 + spellPowerPercent / 100.0) * multiplier + flat;
		return Math.max(0.0, Math.min(DAMAGE_CAP, value));
	}

	/** 自然元素对某目标的一次伤害倍率（抗性 × 元素对立表）。 */
	public static double elementMultiplier(LivingEntity target) {
		double resistance = ElementResistanceRegistry.getResistance(target, AozheElement.NATURE);
		double relation = ElementOpposition.multiplierAgainstEntity(AozheElement.NATURE, target);
		return Math.max(0.0, (1.0 - resistance / 100.0) * relation);
	}
}
