package com.zeroday.aozhe.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 只替换原版 Hud.extractPlayerHealth 内部的 extractHearts 调用：
 * 生命上限 <=20 原样调用原版心形；超过20改为 RPG 式单排10颗心（每颗=最大生命/10，支持半心）。
 * 原版护甲条、饥饿条 extractFood、坐骑生命等仍由 extractPlayerHealth 正常绘制，不会被取消。
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	private static final Identifier AOZHE$HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");

	@Shadow
	private void extractHearts(GuiGraphicsExtractor graphics, Player player, int x, int y, int rows, int extra,
			float maxHealth, int lastHealth, int health, int absorption, boolean hardcore) {
	}

	@Shadow
	private static void extractArmor(GuiGraphicsExtractor graphics, Player player, int a, int b, int c, int d) {
	}

	/** 高生命时原版按多排心计算护甲条y坐标，会把护甲条顶到屏幕中央；仍用原版extractArmor绘制，只把行数参数改为1排，固定在RPG单排心正上方。 */
	@Redirect(method = "extractPlayerHealth",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractArmor(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;IIII)V"))
	private static void aozhe$armorPosition(GuiGraphicsExtractor graphics, Player player, int a, int b, int c, int d) {
		if (player.getMaxHealth() <= 20.0F) {
			extractArmor(graphics, player, a, b, c, d);
			return;
		}
		// 原版extractArmor(graphics, player, baseY, rows, rowHeight, startX)内部 y=baseY-(rows-1)*rowHeight-10；
		// RPG血条视觉只占1排，这里把rows固定为1，仍完全由原版绘制图标，y=baseY-10=height-49。
		extractArmor(graphics, player, a, 1, c, d);
	}

	@Redirect(method = "extractPlayerHealth",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractHearts(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;IIIIFIIIZ)V"))
	private void aozhe$rpgHealthRow(Hud hud, GuiGraphicsExtractor graphics, Player player, int x, int y, int rows,
			int extra, float maxHealth, int lastHealth, int healthValue, int absorptionValue, boolean hardcore) {
		if (player.getMaxHealth() <= 20.0F) {
			this.extractHearts(graphics, player, x, y, rows, extra, maxHealth, lastHealth, healthValue, absorptionValue, hardcore);
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;
		int screenWidth = minecraft.getWindow().getGuiScaledWidth();
		int screenHeight = minecraft.getWindow().getGuiScaledHeight();
		int startX = screenWidth / 2 - 91;
		int heartY = screenHeight - 39;
		float max = Math.max(1.0F, player.getMaxHealth());
		float health = Math.max(0.0F, Math.min(player.getHealth(), max));
		float absorption = Math.max(0.0F, player.getAbsorptionAmount());
		// 状态心形贴图：中毒/凋零沿用原版对应颜色
		String state = "";
		if (player.hasEffect(MobEffects.WITHER)) {
			state = "withered_";
		} else if (player.hasEffect(MobEffects.POISON)) {
			state = "poisoned_";
		}
		Identifier fullSprite = Identifier.withDefaultNamespace("hud/heart/" + state + "full");
		Identifier halfSprite = Identifier.withDefaultNamespace("hud/heart/" + state + "half");
		// 每颗心代表 max/10 点生命；半心阈值再加半颗
		double perHeart = max / 10.0;
		for (int i = 0; i < 10; i++) {
			int heartX = startX + i * 8;
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, AOZHE$HEART_CONTAINER, heartX, heartY, 9, 9);
			double remaining = health - i * perHeart;
			if (remaining >= perHeart) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, fullSprite, heartX, heartY, 9, 9);
			} else if (remaining >= perHeart * 0.5) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, halfSprite, heartX, heartY, 9, 9);
			}
		}
		// 吸收护盾：心形排下方金色细条
		if (absorption > 0.0F) {
			int barW = 81;
			int absorbW = Math.max(2, (int) Math.round(barW * Math.min(1.0F, absorption / max)));
			graphics.fill(startX, heartY + 10, startX + barW, heartY + 12, 0xB0302000);
			graphics.fill(startX, heartY + 10, startX + absorbW, heartY + 12, 0xFFFFD24A);
		}
		String text = (absorption > 0.0F
				? Component.translatable("hud.aozhe.compact_health_absorb", Math.round(health), Math.round(max), Math.round(absorption))
				: Component.translatable("hud.aozhe.compact_health", Math.round(health), Math.round(max))).getString();
		int textW = font.width(text);
		graphics.text(font, text, startX + (81 - textW) / 2, heartY - 20, absorption > 0.0F ? 0xFFFFE28A : 0xFFFFD0D0, true);
	}
}
