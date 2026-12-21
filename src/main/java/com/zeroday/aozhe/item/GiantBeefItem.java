package com.zeroday.aozhe.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** 巨牛肉系列食物：饱食度/状态效果由 FOOD + CONSUMABLE 组件结算，这里只提供 tooltip。 */
public final class GiantBeefItem extends Item {
	private final String tooltipKey;

	public GiantBeefItem(Properties properties, String tooltipKey) {
		super(properties);
		this.tooltipKey = tooltipKey;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, tooltip, flag);
		tooltip.accept(Component.translatable(tooltipKey).withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
