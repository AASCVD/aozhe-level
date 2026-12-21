package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheSyncData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** 生存背包右侧外沿 / 创造背包页的“属性加点”入口按钮（真实控件，可靠响应点击）。 */
final class AttributeEntryButton extends AbstractWidget {
	private final java.util.function.BooleanSupplier shown;

	AttributeEntryButton(int x, int y) {
		this(x, y, () -> true);
	}

	AttributeEntryButton(int x, int y, java.util.function.BooleanSupplier shown) {
		super(x, y, 18, 18, Component.translatable("screen.aozhe.attributes.button"));
		this.shown = shown;
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return this.shown.getAsBoolean() && super.isMouseOver(mouseX, mouseY);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		if (!this.shown.getAsBoolean()) {
			return;
		}
		int bx = getX();
		int by = getY();
		boolean hovered = isHoveredOrFocused();
		graphics.fill(bx - 1, by - 1, bx + 19, by + 19, 0xFF000000);
		graphics.fill(bx, by, bx + 18, by + 18, hovered ? 0xFFD8D8D8 : 0xFFC6C6C6);
		graphics.fill(bx, by, bx + 18, by + 1, 0xFFFFFFFF);
		graphics.fill(bx, by, bx + 1, by + 18, 0xFFFFFFFF);
		graphics.fill(bx, by + 17, bx + 18, by + 18, 0xFF555555);
		graphics.fill(bx + 17, by, bx + 18, by + 18, 0xFF555555);
		int cx = bx + 9;
		int cy = by + 9;
		graphics.fill(cx - 1, cy - 5, cx + 1, cy + 5, 0xFF8A651C);
		graphics.fill(cx - 5, cy - 1, cx + 5, cy + 1, 0xFF8A651C);
		graphics.fill(cx - 2, cy - 3, cx + 2, cy + 3, 0xFFFFD86B);
		graphics.fill(cx - 3, cy - 2, cx + 3, cy + 2, 0xFFFFD86B);
		graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFF2C8);
		int available = availablePoints();
		if (available > 0) {
			graphics.fill(bx + 12, by - 2, bx + 19, by + 5, 0xFF000000);
			graphics.fill(bx + 13, by - 1, bx + 18, by + 4, 0xFFD83A3A);
			graphics.fill(bx + 14, by, bx + 16, by + 2, 0xFFFFB0B0);
		}
		if (hovered) {
			Font font = Minecraft.getInstance().font;
			String text = getMessage().getString() + (available > 0 ? " (" + available + ")" : "");
			int tx = bx + 22;
			int textRight = tx + font.width(text) + 3;
			int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
			if (textRight > screenWidth - 2) {
				// 右侧外沿入口靠近屏幕边缘时，提示翻到按钮左侧，避免被屏幕裁掉
				tx = Math.max(2, bx - font.width(text) - 21);
			}
			int ty = by + 18;
			graphics.fill(tx - 3, ty - 3, tx + font.width(text) + 3, ty + 11, 0xE60B111E);
			graphics.fill(tx - 3, ty - 3, tx + font.width(text) + 3, ty - 2, 0xFFFFD86B);
			graphics.text(font, text, tx, ty, 0xFFFFF2C8, false);
		}
	}

	private static int availablePoints() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return 0;
		}
		AozheSyncData sync = AozheAttachments.synced(mc.player);
		int sum = 0;
		for (int v : sync.attributePoints().values()) {
			sum += Math.max(0, v);
		}
		return Math.max(0, sync.level() - sum);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (!this.shown.getAsBoolean()) {
			return;
		}
		playDownSound(Minecraft.getInstance().getSoundManager());
		Minecraft.getInstance().gui.setScreen(new AttributePointsScreen());
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
