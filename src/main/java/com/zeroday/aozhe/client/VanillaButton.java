package com.zeroday.aozhe.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** 原版风格按钮：浅灰底、黑边、白色高光/深灰阴影，悬停变亮，禁用变暗。 */
final class VanillaButton extends AbstractWidget {
	private final Runnable action;

	VanillaButton(int x, int y, int width, int height, Component message, Runnable action) {
		super(x, y, width, height, message);
		this.action = action;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		boolean hovered = isHoveredOrFocused() && active;
		int x = getX();
		int y = getY();
		int w = width;
		int h = height;
		int face = !active ? 0xFF8B8B8B : (hovered ? 0xFFD4D4D4 : 0xFFC6C6C6);
		graphics.fill(x, y, x + w, y + h, 0xFF000000);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
		graphics.fill(x + 1, y + 1, x + w - 1, y + 2, active ? 0xFFFFFFFF : 0xFFB0B0B0);
		graphics.fill(x + 1, y + 1, x + 2, y + h - 1, active ? 0xFFFFFFFF : 0xFFB0B0B0);
		graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, active ? 0xFF555555 : 0xFF666666);
		graphics.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, active ? 0xFF555555 : 0xFF666666);
		if (hovered) {
			graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0x30FFFFFF);
		}
		Font font = Minecraft.getInstance().font;
		Component message = getMessage();
		int textX = x + (w - font.width(message)) / 2;
		int textY = y + (h - 8) / 2;
		graphics.text(font, message, textX, textY, active ? 0xFFFFFFFF : 0xFFA0A0A0, true);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (!active) {
			return;
		}
		playDownSound(Minecraft.getInstance().getSoundManager());
		action.run();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
