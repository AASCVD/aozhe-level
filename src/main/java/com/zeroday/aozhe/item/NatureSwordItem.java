package com.zeroday.aozhe.item;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.element.ElementOpposition;
import com.zeroday.aozhe.element.ElementResistanceRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * 自然之剑：攻击力 6 点自然元素伤害（每次命中额外结算 6 点自然元素伤害，受目标自然抗性与元素对立表缩放），
 * 耐久 870；每次攻击有 0.05% 概率恢复自身 10% 最大生命值。
 */
public final class NatureSwordItem extends Item {
	public static final double NATURE_DAMAGE = 6.0;
	public static final double HEAL_CHANCE = 0.0005;
	public static final double HEAL_RATIO = 0.10;
	public static final int DURABILITY = 870;
	public static final Identifier ARMOR_ID = AozheMod.id("nature_sword_armor_bonus");
	public static final ToolMaterial MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, DURABILITY, 4.0F, 0.0F, 15,
			TagKey.create(Registries.ITEM, AozheMod.id("nature_core")));

	public NatureSwordItem(Properties properties) {
		super(properties);
	}

	/** 物品属性：剑类（可横扫/附魔台/耐久消耗），基础物理仅保留徒手 1 点；自然元素伤害在命中时结算。 */
	public static Properties createProperties(ResourceKey<Item> key) {
		return new Item.Properties().setId(key).sword(MATERIAL, 0.0F, -2.4F);
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);
		if (!(attacker.level() instanceof ServerLevel level)) {
			return;
		}
		if (target.isAlive() && target != attacker) {
			double scaled = ElementResistanceRegistry.modifyDamage(target, AozheElement.NATURE, NATURE_DAMAGE);
			if (scaled > 0.0) {
				target.hurtServer(level, level.damageSources().indirectMagic(attacker, attacker), (float) scaled);
			}
		}
		if (attacker.getRandom().nextDouble() < HEAL_CHANCE) {
			float heal = Math.max(1.0F, attacker.getMaxHealth() * (float) HEAL_RATIO);
			attacker.heal(heal);
		}
	}

	/** 供工具提示/自检使用：某目标当前承受一次自然之剑元素伤害的倍率（抗性 × 对立表）。 */
	public static double elementMultiplier(LivingEntity target) {
		double resistance = ElementResistanceRegistry.getResistance(target, AozheElement.NATURE);
		double relation = ElementOpposition.multiplierAgainstEntity(AozheElement.NATURE, target);
		return Math.max(0.0, (1.0 - resistance / 100.0) * relation);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, tooltip, flag);
		tooltip.accept(Component.translatable("tooltip.aozhe.nature_sword.damage", NATURE_DAMAGE).withStyle(net.minecraft.ChatFormatting.GREEN));
		tooltip.accept(Component.translatable("tooltip.aozhe.nature_sword.durability", stack.getMaxDamage()).withStyle(net.minecraft.ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("tooltip.aozhe.nature_sword.effect", "0.05", "10").withStyle(net.minecraft.ChatFormatting.YELLOW));
	}
}
