package com.zeroday.aozhe.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 傻瓜蛋白屏：全屏纯白（覆盖 HUD/所有界面），保持 5 秒后在 3 秒内线性缓慢淡化。 */
public final class FlashOverlay implements HudElement {
	private static int elapsedTicks;
	private static int holdTicks;
	private static int fadeTicks;

	public static void trigger(int hold, int fade) {
		holdTicks = Math.max(1, hold);
		fadeTicks = Math.max(1, fade);
		elapsedTicks = 0;
	}

	public static void tick() {
		if (holdTicks <= 0) {
			return;
		}
		elapsedTicks++;
		if (elapsedTicks >= holdTicks + fadeTicks) {
			holdTicks = 0;
			fadeTicks = 0;
			elapsedTicks = 0;
		}
	}

	public static void render(GuiGraphicsExtractor graphics, int width, int height) {
		if (holdTicks <= 0 || width <= 0 || height <= 0) {
			return;
		}
		float alpha;
		if (elapsedTicks <= holdTicks) {
			alpha = 1.0F;
		} else {
			alpha = Math.max(0.0F, 1.0F - (elapsedTicks - holdTicks) / (float) fadeTicks);
		}
		int a = Math.round(255.0F * alpha);
		if (a <= 0) {
			return;
		}
		graphics.fill(0, 0, width, height, (a << 24) | 0xFFFFFF);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getWindow() != null) {
			render(graphics, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
		}
	}
}
