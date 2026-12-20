package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 净化（普通品质，可升级，无限等级）：吟唱 1.6 秒（32t），法力 50，冷却 60 秒（1200t）。
 * 清除自身 1 个负面效果并恢复 5% 生命值；随 品质 × (1 + 法术等级×2% + 法杖等级×5%) 成长，
 * 上限：清除 2 个负面效果、恢复 15% 生命值（成长倍率达到 2.0 时清除数升为 2）。
 */
public final class PurifySpell implements Spell {
	public static final Identifier ID = AozheMod.id("purify");
	public static final int BASE_CLEAR = 1;
	public static final int MAX_CLEAR = 2;
	public static final double BASE_HEAL_PERCENT = 5.0;
	public static final double MAX_HEAL_PERCENT = 15.0;
	public static final double EXTRA_CLEAR_FACTOR = 2.0;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 50.0;
	}

	@Override
	public double baseChantTicks() {
		return 32.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 1200.0;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		LearnedSpell learned = AozheLevelService.getLearnedSpell(player, ID.toString());
		int effectiveLevel = AozheLevelService.effectiveSpellLevel(player, learned);
		double powerFactor = learned != null
				? learned.withLevel(effectiveLevel).combinedPowerWithWand(context.wandLevel())
				: 1.0;
		double healPercent = Math.min(MAX_HEAL_PERCENT, BASE_HEAL_PERCENT * powerFactor);
		int clearCount = powerFactor >= EXTRA_CLEAR_FACTOR ? MAX_CLEAR : BASE_CLEAR;
		int cleared = applyToLiving(player, healPercent, clearCount);
		SpellVisuals.rejuvenation(player);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.purify.cast",
				cleared, WandServiceFmt.fmt(healPercent)));
	}

	/** 清除最多 clearCount 个负面效果（优先高等级/长剩余时间）并恢复 healPercent% 最大生命；返回实际清除数。 */
	public static int applyToLiving(LivingEntity entity, double healPercent, int clearCount) {
		List<MobEffectInstance> harmful = new ArrayList<>();
		for (MobEffectInstance instance : entity.getActiveEffects()) {
			if (instance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
				harmful.add(instance);
			}
		}
		harmful.sort(Comparator.comparingInt(MobEffectInstance::getAmplifier).reversed()
				.thenComparing(Comparator.comparingInt(MobEffectInstance::getDuration).reversed()));
		int cleared = 0;
		for (MobEffectInstance instance : harmful) {
			if (cleared >= clearCount) {
				break;
			}
			if (entity.removeEffect(instance.getEffect())) {
				cleared++;
			}
		}
		if (healPercent > 0.0) {
			entity.heal((float) (entity.getMaxHealth() * healPercent / 100.0));
		}
		if (entity.level() instanceof ServerLevel level) {
			level.playSound(null, entity.getX(), entity.getY() + 0.8, entity.getZ(),
					SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.45F, 1.35F);
			level.playSound(null, entity.getX(), entity.getY() + 0.8, entity.getZ(),
					SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.2F);
		}
		return cleared;
	}
}
