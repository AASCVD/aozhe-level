package com.zeroday.aozhe.item;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * 巨牛之剑：原版攻击力 8（ATTACK_DAMAGE 修饰符 +7，玩家基础 1 → 总 8），无元素攻击，耐久 500。
 * 每次命中独立掷骰：30% 伤害×2 / 3% 伤害×4 / 0.05% 伤害×6（互斥档位）；0.05% 概率获得力量 III 2 秒。
 */
public final class GiantBullSwordItem extends Item {
	public static final double ATTACK_DAMAGE = 8.0;
	public static final int DURABILITY = 500;
	public static final double DOUBLE_CHANCE = 0.30;
	public static final double QUADRUPLE_CHANCE = 0.03;
	public static final double SEXTUPLE_CHANCE = 0.0005; // 0.05%
	public static final double STRENGTH_CHANCE = 0.0005; // 0.05%
	public static final int STRENGTH_TICKS = 40; // 2 秒
	public static final int STRENGTH_AMPLIFIER = 2; // 力量 III
	public static final ToolMaterial MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, DURABILITY, 4.0F, 0.0F, 15,
			TagKey.create(Registries.ITEM, AozheMod.id("nature_core")));

	public GiantBullSwordItem(Properties properties) {
		super(properties);
	}

	/** 原版剑攻速，总攻击力 8（修饰符 +7 + 玩家基础 1），无元素伤害。 */
	public static Properties createProperties(ResourceKey<Item> key) {
		return new Item.Properties().setId(key).sword(MATERIAL, (float) (ATTACK_DAMAGE - 1.0), -2.4F);
	}

	/** 把 [0,1) 随机数映射到互斥伤害倍率：0.05% → ×6，3% → ×4，30% → ×2，其余 ×1。 */
	public static double damageMultiplierForRoll(double roll) {
		if (roll < SEXTUPLE_CHANCE) {
			return 6.0;
		}
		if (roll < SEXTUPLE_CHANCE + QUADRUPLE_CHANCE) {
			return 4.0;
		}
		if (roll < SEXTUPLE_CHANCE + QUADRUPLE_CHANCE + DOUBLE_CHANCE) {
			return 2.0;
		}
		return 1.0;
	}

	public static double rollDamageMultiplier(RandomSource random) {
		return damageMultiplierForRoll(random.nextDouble());
	}

	/** 命中实际造成伤害后触发：0.05% 概率给予攻击者力量 III 2 秒。 */
	public static void rollStrengthOnHit(ServerPlayer attacker) {
		if (attacker != null && attacker.getRandom().nextDouble() < STRENGTH_CHANCE) {
			attacker.addEffect(new MobEffectInstance(MobEffects.STRENGTH, STRENGTH_TICKS, STRENGTH_AMPLIFIER));
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, tooltip, flag);
		tooltip.accept(Component.translatable("tooltip.aozhe.giant_bull_sword.damage", (int) ATTACK_DAMAGE).withStyle(net.minecraft.ChatFormatting.GOLD));
		tooltip.accept(Component.translatable("tooltip.aozhe.giant_bull_sword.proc").withStyle(net.minecraft.ChatFormatting.RED));
		tooltip.accept(Component.translatable("tooltip.aozhe.giant_bull_sword.strength").withStyle(net.minecraft.ChatFormatting.YELLOW));
		tooltip.accept(Component.translatable("tooltip.aozhe.giant_bull_sword.durability", stack.getMaxDamage()).withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
