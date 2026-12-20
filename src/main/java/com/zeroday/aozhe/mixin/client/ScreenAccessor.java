package com.zeroday.aozhe.mixin.client;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** 访问 Screen 的控件/渲染列表，用于向原版创造物品栏添加真实可点击的加点入口按钮。 */
@Mixin(Screen.class)
public interface ScreenAccessor {
	@Accessor("children")
	List<GuiEventListener> aozhe$children();

	@Accessor("renderables")
	List<Renderable> aozhe$renderables();
}
