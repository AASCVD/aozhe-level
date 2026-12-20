package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheSyncData;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * 左下角奥者等级 HUD：等级、祭坛阶数、经验条、法力条。
 * 数据来自同步快照 aozhe:sync_data。文本组件与宽度按同步数据缓存，仅数据变化时重建，避免逐帧分配。
 */
public final class AozheHudElement implements HudElement {
	private static final int PANEL_W = 176;
	private static final int PANEL_H = 46;
	private static final String[] UNITS = {"K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc"};
	// 26.3 输入层使用 SDL scancode
	private static final int KEY_LEFT_ALT = 226;
	private static final int KEY_RIGHT_ALT = 230;

	private AozheSyncData cachedData;
	private Component cachedLevelText;
	private Component cachedTierText;
	private Component cachedExpText;
	private Component cachedManaText;
	private int cachedTierWidth;
	private int cachedManaWidth;
	private WandData cachedWandData;
	private int cachedSelectedSlot = -1;
	private Component[] cachedSlotLabels;
	private int[] cachedSlotKinds;
	private String[] cachedSlotSpellIds;
	private Component cachedSlotHeader;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			return;
		}
		AozheSyncData data = AozheAttachments.synced(player);
		Font font = minecraft.font;
		// 按住 Alt 时显示法杖法术槽，不依赖 HUD 同步数据
		renderSpellSlots(graphics, font, player);
		// 同步快照还没到（默认值）时不渲染，避免闪出全 0 面板
		if (data.maxMana() <= 0.0 && data.expToNext() <= 0.0) {
			return;
		}
		refreshCache(data, font);
		int x = 8;
		int y = graphics.guiHeight() - PANEL_H - 8;

		// 面板底与描边
		graphics.fill(x, y, x + PANEL_W, y + PANEL_H, 0xB80B0F1A);
		graphics.fill(x, y, x + PANEL_W, y + 1, 0xFF35D8FF);
		graphics.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, 0xFF1A4F6B);
		graphics.fill(x, y, x + 1, y + PANEL_H, 0xFF1A4F6B);
		graphics.fill(x + PANEL_W - 1, y, x + PANEL_W, y + PANEL_H, 0xFF1A4F6B);

		// 第一行：奥者等级 / 祭坛阶数
		graphics.text(font, cachedLevelText, x + 6, y + 5, 0xFFE8FBFF, true);
		graphics.text(font, cachedTierText, x + PANEL_W - 6 - cachedTierWidth, y + 5, 0xFFFFD86B, true);

		int barX = x + 6;
		int barW = PANEL_W - 12;
		// 经验条
		double expRatio = data.expToNext() > 0.0 ? data.exp() / data.expToNext() : 0.0;
		drawBar(graphics, barX, y + 18, barW, 4, expRatio, 0xFF09222E, 0xFF35D8FF, 0xFFB4F4FF);
		// 第二行：经验数值 / 法力数值
		graphics.text(font, cachedExpText, x + 6, y + 25, 0xFFBDEFFF, true);
		graphics.text(font, cachedManaText, x + PANEL_W - 6 - cachedManaWidth, y + 25, 0xFFA6D0FF, true);
		// 法力条
		double manaRatio = data.maxMana() > 0.0 ? data.mana() / data.maxMana() : 0.0;
		drawBar(graphics, barX, y + 37, barW, 4, manaRatio, 0xFF0C1433, 0xFF4F8FFF, 0xFFC4E2FF);
	}

	/** 按住 Alt 时显示法杖法术槽（Alt + 滚轮切换选中槽位）。 */
	private void renderSpellSlots(GuiGraphicsExtractor graphics, Font font, LocalPlayer player) {
		if (!(player.getMainHandItem().getItem() instanceof WandItem)) {
			return;
		}
		if (!InputConstants.isKeyDown(KEY_LEFT_ALT) && !InputConstants.isKeyDown(KEY_RIGHT_ALT)) {
			return;
		}
		ItemStack stack = player.getMainHandItem();
		WandData wand = WandComponents.getOrDefault(stack);
		int slots = wand.slotCount();
		int selected = WandClientState.selectedSlot;
		if (selected < 0 || selected >= slots) {
			selected = 0;
		}
		if (!wand.equals(cachedWandData) || cachedSelectedSlot != selected || cachedSlotLabels == null) {
			Component[] labels = new Component[slots];
			int[] kinds = new int[slots];
			String[] spellIds = new String[slots];
			for (int i = 0; i < slots; i++) {
				String spellId = wand.installedAt(i);
				spellIds[i] = spellId;
				kinds[i] = SpellIcons.kindOf(spellId);
				labels[i] = spellId.isEmpty()
						? Component.translatable("tooltip.aozhe.wand.slot.empty")
						: SpellRegistry.displayName(spellId);
			}
			cachedSlotLabels = labels;
			cachedSlotKinds = kinds;
			cachedSlotSpellIds = spellIds;
			cachedSlotHeader = Component.translatable("hud.aozhe.slot.header", wand.level(), selected + 1, slots);
			cachedWandData = wand;
			cachedSelectedSlot = selected;
		}
		int boxW = 46;
		int boxH = 20;
		int gap = 2;
		int totalW = slots * boxW + (slots - 1) * gap;
		int panelW = Math.max(totalW + 16, 176);
		int panelH = 42;
		int px = Math.max(2, (graphics.guiWidth() - panelW) / 2);
		int py = Math.max(2, graphics.guiHeight() - 96);
		graphics.fill(px + 3, py + 3, px + panelW + 3, py + panelH + 3, 0x55000000);
		graphics.fill(px, py, px + panelW, py + panelH, 0xE60B111E);
		graphics.fillGradient(px + 1, py + 3, px + panelW - 1, py + 18, 0x33204E63, 0x00204E63);
		graphics.fill(px, py, px + panelW, py + 1, 0xFF2B6D8E);
		graphics.fill(px, py + 1, px + panelW, py + 3, 0xFF35D8FF);
		graphics.fill(px, py + panelH - 1, px + panelW, py + panelH, 0xFF123246);
		graphics.fill(px, py, px + 1, py + panelH, 0xFF1A4F6B);
		graphics.fill(px + panelW - 1, py, px + panelW, py + panelH, 0xFF1A4F6B);
		graphics.fill(px, py, px + 2, py + 2, 0xFFFFD86B);
		graphics.fill(px + panelW - 2, py, px + panelW, py + 2, 0xFFFFD86B);
		graphics.fill(px, py + panelH - 2, px + 2, py + panelH, 0xFFB08A2A);
		graphics.fill(px + panelW - 2, py + panelH - 2, px + panelW, py + panelH, 0xFFB08A2A);
		graphics.text(font, cachedSlotHeader, px + 8, py + 6, 0xFFBDEFFF, false);
		int startX = px + (panelW - totalW) / 2;
		int sy = py + 19;
		for (int i = 0; i < slots && i < cachedSlotLabels.length; i++) {
			int sx = startX + i * (boxW + gap);
			boolean active = i == selected;
			if (active) {
				graphics.fill(sx - 1, sy - 1, sx + boxW + 1, sy + boxH + 1, 0xFF35D8FF);
			}
			graphics.fill(sx, sy, sx + boxW, sy + boxH, active ? 0xEE16374A : 0xCC0E1828);
			if (active) {
				graphics.fillGradient(sx + 1, sy + 1, sx + boxW - 1, sy + boxH - 1, 0x3320A0C0, 0x00101828);
			} else {
				graphics.fill(sx, sy + boxH - 1, sx + boxW, sy + boxH, 0xFF1B435C);
			}
			int kind = cachedSlotKinds != null && i < cachedSlotKinds.length ? cachedSlotKinds[i] : 0;
			String slotSpellId = cachedSlotSpellIds != null && i < cachedSlotSpellIds.length ? cachedSlotSpellIds[i] : "";
			boolean hasCustomIcon = false;
			try {
				hasCustomIcon = !slotSpellId.isEmpty() && com.zeroday.aozhe.api.client.AozheClientApi.hasSpellIcon(net.minecraft.resources.Identifier.tryParse(slotSpellId));
			} catch (RuntimeException ignored) {
			}
			if (hasCustomIcon) {
				SpellIcons.drawFor(slotSpellId, graphics, kind, sx + 2, sy + 2, 1);
			}
			if (kind > 0) {
				if (!hasCustomIcon) {
					SpellIcons.drawFor(slotSpellId, graphics, kind, sx + 2, sy + 2, 1);
				}
			} else if (!hasCustomIcon) {
				graphics.fill(sx + 8, sy + 7, sx + 12, sy + 11, 0xFF2A4A5A);
				graphics.fill(sx + 9, sy + 8, sx + 11, sy + 10, 0xFF142634);
			}
			boolean hasIcon = kind > 0 || hasCustomIcon;
			int labelX = sx + (hasIcon ? 20 : 16);
			graphics.text(font, cachedSlotLabels[i], labelX, sy + 6, active ? 0xFFFFFFFF : (hasIcon ? 0xFFBDEFFF : 0xFF5F7F8F), true);
			graphics.text(font, Integer.toString(i + 1), sx + boxW - 7, sy + 1, active ? 0xFFFFD86B : 0xFF6F93A8, false);
		}
	}

	private void refreshCache(AozheSyncData data, Font font) {
		if (data.equals(cachedData)) {
			return;
		}
		cachedData = data;
		cachedLevelText = Component.translatable("hud.aozhe.level", data.level());
		cachedTierText = Component.translatable("hud.aozhe.tier", data.altarTier());
		cachedTierWidth = font.width(cachedTierText);
		cachedExpText = Component.translatable("hud.aozhe.exp", format(data.exp()), format(data.expToNext()));
		cachedManaText = Component.translatable("hud.aozhe.mana", format(data.mana()), format(data.maxMana()));
		cachedManaWidth = font.width(cachedManaText);
	}

	private static void drawBar(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
			double ratio, int background, int fillColor, int highlightColor) {
		graphics.fill(x, y, x + width, y + height, background);
		double clamped = Double.isFinite(ratio) ? Math.max(0.0, Math.min(1.0, ratio)) : 0.0;
		int filled = (int) Math.round(width * clamped);
		if (filled > 0) {
			graphics.fill(x, y, x + filled, y + height, fillColor);
			graphics.fill(x, y, x + filled, y + 1, highlightColor);
		}
	}

	private static String format(double value) {
		if (!(value > 0.0) || !Double.isFinite(value)) {
			return "0";
		}
		if (value < 1000.0) {
			return Long.toString((long) Math.floor(value + 1.0E-6));
		}
		double scaled = value;
		int unit = -1;
		while (scaled >= 1000.0 && unit < UNITS.length - 1) {
			scaled /= 1000.0;
			unit++;
		}
		String number;
		if (scaled >= 100.0) {
			number = String.format(Locale.ROOT, "%.0f", scaled);
		} else if (scaled >= 10.0) {
			number = String.format(Locale.ROOT, "%.1f", scaled);
		} else {
			number = String.format(Locale.ROOT, "%.2f", scaled);
		}
		return number + UNITS[unit];
	}
}
