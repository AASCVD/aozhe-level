package com.zeroday.aozhe.client;

import com.zeroday.aozhe.melee.MeleeAffix;
import com.zeroday.aozhe.melee.MeleeAffixText;
import com.zeroday.aozhe.melee.MeleeAffixes;
import com.zeroday.aozhe.melee.MeleeWeaponData;
import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import com.zeroday.aozhe.mixin.client.ContainerScreenAccessor;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandSpecialAttr;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 近战武器/法杖悬浮时，在tooltip旁显示可滚动完整词条侧栏：每条=名称+数值 + 具体效果说明（自动换行）。 */
public final class MeleeAffixPanel {
	private record PanelLine(String text, int color) {
	}

	private static final int COLOR_MELEE_NAME = 0xFF8CFF9A;
	private static final int COLOR_WAND_NAME = 0xFF7FE7FF;
	private static final int COLOR_DESC = 0xFFD5CEE8;

	private static ItemStack lastStack = ItemStack.EMPTY;
	private static int scroll = 0;
	private static int panelX = -1;
	private static int panelY = -1;
	private static int panelW = 0;
	private static int panelH = 0;
	private static int maxScroll = 0;
	private static boolean active = false;

	private MeleeAffixPanel() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof AbstractContainerScreen<?> container)) {
				return;
			}
			ScreenEvents.afterForeground(screen).register((s, graphics, mouseX, mouseY, partialTick) ->
					render(container, graphics, mouseX, mouseY));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mouseX, mouseY, scrollX, scrollY) -> {
				if (active && panelX >= 0 && mouseX >= panelX && mouseX <= panelX + panelW
						&& mouseY >= panelY && mouseY <= panelY + panelH) {
					if (maxScroll > 0 && scrollY != 0.0) {
						scroll = Math.max(0, Math.min(maxScroll, scroll - (scrollY < 0 ? 2 : -2)));
					}
					return false;
				}
				return true;
			});
		});
	}

	private static String compact(double value) {
		if (Math.abs(value - Math.rint(value)) < 1.0E-9) {
			return Long.toString(Math.round(value));
		}
		return String.format(java.util.Locale.ROOT, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	private static void addWrapped(List<PanelLine> out, Font font, String text, int color, int maxWidth) {
		String rest = text == null ? "" : text;
		while (!rest.isEmpty()) {
			String fit = font.plainSubstrByWidth(rest, maxWidth);
			if (fit.isEmpty()) {
				fit = rest.substring(0, 1);
			}
			out.add(new PanelLine(fit, color));
			rest = rest.substring(fit.length());
		}
	}

	private static int buildLines(ItemStack stack, List<PanelLine> out, String[] titleKeyOut, Font font, int maxWidth) {
		int count = 0;
		if (MeleeWeaponSystem.isMeleeWeapon(stack)) {
			MeleeWeaponData data = MeleeWeaponData.get(stack);
			if (data.affixes.length == 0) {
				return appendCustom(stack, out, font, maxWidth);
			}
			titleKeyOut[0] = "tooltip.aozhe.melee.panel_title";
			for (int id : data.affixes) {
				MeleeAffix def = MeleeAffixes.byId(id);
				if (def == null) {
					continue;
				}
				count++;
				String name = Component.translatable("tooltip.aozhe.melee.affix_line", def.tier,
						Component.translatable(def.translationKey())).getString();
				addWrapped(out, font, name, COLOR_MELEE_NAME, maxWidth);
				addWrapped(out, font, "  " + MeleeAffixText.describe(def), COLOR_DESC, maxWidth);
				out.add(new PanelLine("", COLOR_DESC));
			}
			return count + appendCustom(stack, out, font, maxWidth);
		}
		if (stack.getItem() instanceof WandItem) {
			WandData data = WandComponents.get(stack);
			if (data == null || data.specialAttrs().isEmpty()) {
				return appendCustom(stack, out, font, maxWidth);
			}
			titleKeyOut[0] = "tooltip.aozhe.wand.panel_title";
			for (WandSpecialAttr attr : data.specialAttrs()) {
				count++;
				String name = Component.translatable(attr.translationKey()).getString()
						+ "  +" + compact(attr.value()) + "%";
				addWrapped(out, font, name, COLOR_WAND_NAME, maxWidth);
				addWrapped(out, font, "  " + Component.translatable(attr.descriptionKey()).getString(), COLOR_DESC, maxWidth);
				out.add(new PanelLine("", COLOR_DESC));
			}
			return count + appendCustom(stack, out, font, maxWidth);
		}
		if (com.zeroday.aozhe.armor.ArmorQualitySystem.isArmor(stack)
				&& com.zeroday.aozhe.armor.ArmorQualitySystem.isInitialized(stack)) {
			com.zeroday.aozhe.armor.ArmorQualitySystem.Data data = com.zeroday.aozhe.armor.ArmorQualitySystem.get(stack);
			if (data.affixes.length == 0) {
				return appendCustom(stack, out, font, maxWidth);
			}
			titleKeyOut[0] = "tooltip.aozhe.armor.panel_title";
			for (int id : data.affixes) {
				com.zeroday.aozhe.armor.ArmorQualitySystem.Affix a = com.zeroday.aozhe.armor.ArmorQualitySystem.affixById(id);
				if (a == null) {
					continue;
				}
				count++;
				String name = Component.translatable("armor_attr.aozhe." + a.key()).getString();
				addWrapped(out, font, name, COLOR_MELEE_NAME, maxWidth);
				addWrapped(out, font, "  " + Component.translatable("armor_attr.aozhe." + a.key() + ".desc").getString(), COLOR_DESC, maxWidth);
				out.add(new PanelLine("", COLOR_DESC));
			}
			return count + appendCustom(stack, out, font, maxWidth);
		}
		count += appendCustom(stack, out, font, maxWidth);
		return count;
	}

	private static int appendCustom(ItemStack stack, List<PanelLine> out, Font font, int maxWidth) {
		int added = 0;
		for (var e : com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(stack).entrySet()) {
			var attr = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(e.getKey());
			if (attr == null) continue;
			added++;
			addWrapped(out, font, "◆ " + attr.displayName(e.getKey(), e.getValue()).getString(), 0xFFFFD27F, maxWidth);
			out.add(new PanelLine("", COLOR_DESC));
		}
		return added;
	}

	private static void render(AbstractContainerScreen<?> container, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Slot hovered = ((ContainerScreenAccessor) container).aozhe$hoveredSlot();
		ItemStack stack = hovered != null ? hovered.getItem() : ItemStack.EMPTY;
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;
		if (lastStack.isEmpty() || !ItemStack.matches(lastStack, stack)) {
			scroll = 0;
			lastStack = stack.copy();
		}
		List<Component> tooltip = AbstractContainerScreen.getTooltipFromItem(minecraft, stack);
		int tw = 0;
		for (Component line : tooltip) {
			tw = Math.max(tw, font.width(line));
		}
		// 原版 tooltip 实际尺寸：最长行宽 + 边框留白，高度=行数×行高+上下留白
		tw += 16;
		int th = tooltip.size() * font.lineHeight + 10;
		int tx = mouseX + 12;
		if (tx + tw > container.width - 4) {
			tx = Math.max(4, mouseX - 24 - tw);
		}
		int ty = mouseY - 12;
		if (ty + th > container.height - 6) {
			ty = container.height - th - 6;
		}
		ty = Math.max(4, ty);
		// 侧栏绝不压住tooltip：只放在tooltip右侧或左侧真实剩余空间里，空间不足时收窄面板宽度并换行
		int gap = 8;
		int leftSpace = tx - gap - 4;
		int rightSpace = container.width - (tx + tw) - gap - 4;
		boolean placeRight = rightSpace >= leftSpace;
		int chosenSpace = placeRight ? rightSpace : leftSpace;
		// 先按最大可用宽度排版并测量自然内容宽度，再收缩到实际需要（最多360），避免单条词条也出现巨大空框
		int availableW = Math.min(360, Math.max(100, chosenSpace));
		panelW = availableW;
		int maxTextWidth = panelW - 16;
		List<PanelLine> lines = new ArrayList<>();
		String[] titleKey = new String[1];
		int entryCount = buildLines(stack, lines, titleKey, font, maxTextWidth);
		if (entryCount == 0 || lines.isEmpty()) {
			active = false;
			lastStack = ItemStack.EMPTY;
			return;
		}
		int naturalW = 0;
		for (PanelLine line : lines) {
			naturalW = Math.max(naturalW, font.width(line.text()));
		}
		Component titleForSize = Component.translatable(titleKey[0], entryCount);
		Component hintForSize = Component.translatable("tooltip.aozhe.melee.panel_hint");
		int headerW = font.width(titleForSize) + font.width(hintForSize) + 24;
		int widthByContent = Math.max(120, Math.max(naturalW + 18, headerW));
		panelW = Math.min(availableW, widthByContent);
		if (panelW - 16 != maxTextWidth) {
			lines.clear();
			buildLines(stack, lines, titleKey, font, panelW - 16);
		}
		int rowH = font.lineHeight + 1;
		int maxPanelH = Math.min(container.height - 12, 280);
		int maxBodyRows = Math.max(1, (maxPanelH - 40) / rowH);
		int bodyRows = Math.max(1, Math.min(lines.size(), maxBodyRows));
		panelH = Math.min(maxPanelH, 39 + bodyRows * rowH);
		maxScroll = Math.max(0, lines.size() - bodyRows);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		int px = placeRight ? tx + tw + gap : tx - panelW - gap;
		px = Math.max(4, Math.min(px, container.width - panelW - 4));
		int py = Math.max(4, Math.min(ty, container.height - panelH - 4));
		panelX = px;
		panelY = py;
		active = true;
		graphics.fill(px - 1, py - 1, px + panelW + 1, py + panelH + 1, 0xFF8A6BE0);
		graphics.fill(px, py, px + panelW, py + panelH, 0xFF120B22);
		Component title = Component.translatable(titleKey[0], entryCount);
		graphics.text(font, title, px + 6, py + 6, 0xFFFFD36E, true);
		Component hint = Component.translatable("tooltip.aozhe.melee.panel_hint");
		graphics.text(font, hint, px + panelW - 6 - font.width(hint), py + 6, 0xFF9B8AC4, false);
		graphics.fill(px + 6, py + 17, px + panelW - 6, py + 18, 0xFF4D3A78);
		for (int row = 0; row < bodyRows; row++) {
			int index = scroll + row;
			if (index >= lines.size()) {
				break;
			}
			PanelLine line = lines.get(index);
			if (!line.text().isEmpty()) {
				graphics.text(font, line.text(), px + 7, py + 23 + row * rowH, line.color(), false);
			}
		}
		if (maxScroll > 0) {
			int trackX = px + panelW - 5;
			int trackY = py + 22;
			int trackH = panelH - 40;
			graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, 0xFF2A1C45);
			int thumbH = Math.max(12, trackH * bodyRows / Math.max(bodyRows, lines.size()));
			int thumbY = trackY + (trackH - thumbH) * scroll / Math.max(1, maxScroll);
			graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFFFFD36E);
		}
		Component footer = Component.translatable("tooltip.aozhe.melee.panel_footer",
				scroll + 1, Math.min(lines.size(), scroll + bodyRows), lines.size());
		graphics.text(font, footer, px + 7, py + panelH - 12, 0xFF9B8AC4, false);
	}
}
