package com.zeroday.aozhe.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取容器界面左上角坐标，用于在玩家背包界面左上角放置属性加点入口按钮。 */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int aozhe$leftPos();

	@Accessor("topPos")
	int aozhe$topPos();

	@Accessor("imageWidth")
	int aozhe$imageWidth();

	@Accessor("hoveredSlot")
	net.minecraft.world.inventory.Slot aozhe$hoveredSlot();
}
