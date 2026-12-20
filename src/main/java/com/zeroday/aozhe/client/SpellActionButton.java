package com.zeroday.aozhe.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** 法术界面用的自绘按钮：深色底、上下高光描边、悬停变亮，风格与 HUD 面板一致。 */
final class SpellActionButton extends AbstractWidget {
	private final int accentTop;
	private final int accentBottom;
	private final int fill;
	private final int hoverFill;
	private final int textColor;
	private final Runnable action;

	SpellActionButton(int x, int y, int width, int height, Component message,
			int accentTop, int accentBottom, int fill, int hoverFill, int textColor, Runnable action) {
		super(x, y, width, height, message);
		this.accentTop = accentTop;
		this.accentBottom = accentBottom;
		this.fill = fill;
		this.hoverFill = hoverFill;
		this.textColor = textColor;
		this.action = action;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		boolean hovered = isHoveredOrFocused();
		int x = getX();
		int y = getY();
		graphics.fill(x, y, x + width, y + height, hovered ? hoverFill : fill);
		if (hovered) {
			graphics.fillGradient(x + 2, y + 2, x + width - 2, y + height - 2, 0x332B7A96, 0x00101828);
		}
		graphics.fill(x, y, x + width, y + 1, hovered ? 0xFFFFFFFF : accentTop);
		graphics.fill(x, y + height - 1, x + width, y + height, accentBottom);
		graphics.fill(x, y, x + 1, y + height, accentBottom);
		graphics.fill(x + width - 1, y, x + width, y + height, accentBottom);
		Font font = Minecraft.getInstance().font;
		Component message = getMessage();
		int textX = x + (width - font.width(message)) / 2;
		int textY = y + (height - 8) / 2;
		graphics.text(font, message, textX, textY, hovered ? 0xFFFFFFFF : textColor, true);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		playDownSound(Minecraft.getInstance().getSoundManager());
		action.run();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
