package com.zeroday.aozhe.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** 绿芒套装部件：在默认装备提示外补充套装护甲值、自然力量与逐件自然祝福强化数值。 */
public final class GreenRadianceArmorItem extends Item {
	private final int blessingBonus;

	public GreenRadianceArmorItem(Properties properties, int blessingBonus) {
		super(properties);
		this.blessingBonus = blessingBonus;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, tooltip, flag);
		tooltip.accept(Component.translatable("tooltip.aozhe.green_radiance.set_armor", 4).withStyle(ChatFormatting.GREEN));
		tooltip.accept(Component.translatable("tooltip.aozhe.green_radiance.blessing_bonus", blessingBonus).withStyle(ChatFormatting.AQUA));
		tooltip.accept(Component.translatable("tooltip.aozhe.green_radiance.nature_power").withStyle(ChatFormatting.GREEN));
	}
}
