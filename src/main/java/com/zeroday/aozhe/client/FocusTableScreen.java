package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheSyncData;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.menu.FocusTableMenu;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandService;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** 聚法台强化界面：紧凑原版布局 + 深青主题配色。 */
public final class FocusTableScreen extends AbstractContainerScreen<FocusTableMenu> {
	private static final int PANEL_W = 208;
	private static final int PANEL_H = 236;
	private static final VanillaUi.Palette P = VanillaUi.FOCUS;

	public FocusTableScreen(FocusTableMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PANEL_W, PANEL_H);
	}

	@Override
	protected void init() {
		super.init();
		topPos = Math.max(0, topPos);
		leftPos = Math.max(0, leftPos);
		int buttonW = 94;
		int buttonH = 18;
		int buttonY = topPos + 20;
		addRenderableWidget(new SpellActionButton(leftPos + 8, buttonY, buttonW, buttonH,
				Component.translatable("button.aozhe.focus.upgrade"),
				0xFFFFD86B, 0xFF8A651C, 0xEE3A2E14, 0xEE5A4720, 0xFFFFF2C8,
				() -> ClientPlayNetworking.send(new WandPayloads.UpgradeWand())));
		addRenderableWidget(new SpellActionButton(leftPos + 106, buttonY, buttonW, buttonH,
				Component.translatable("button.aozhe.close"),
				0xFF35D8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF, this::onClose));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		Font font = this.font;
		int px = leftPos;
		int py = topPos;
		int pw = imageWidth;
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, px, py, pw, imageHeight, P);
		VanillaUi.title(graphics, font, this.title, px + 8, py + 6, P);

		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}
		var wandStack = menu.getStationStack(FocusTableMenu.WAND_SLOT);
		boolean hasWand = wandStack.getItem() instanceof WandItem;
		WandData wandData = hasWand ? WandComponents.getOrDefault(wandStack) : null;

		VanillaUi.inset(graphics, px + 7, py + 42, 194, 96, P);
		if (!hasWand) {
			graphics.text(font, Component.translatable("screen.aozhe.focus_no_wand"), px + 38, py + 48, P.dimText, false);
		} else {
			int textX = px + 38;
			graphics.text(font, wandStack.getHoverName(), textX, py + 44, P.title, true);
			String qualityName = Component.translatable(wandData.qualityEnum().translationKey()).getString();
			graphics.text(font, Component.literal(qualityName + " · Lv." + wandData.level()), textX, py + 54, P.text, false);
			graphics.text(font, Component.translatable("screen.aozhe.focus_level_preview", wandData.level(), wandData.level() + 1),
					textX, py + 64, P.gold, true);
			graphics.text(font, Component.translatable("screen.aozhe.focus_wand_stats", wandData.slotCount(), WandData.SLOT_CAP),
					textX, py + 74, P.dimText, false);
		}

		int needItems = hasWand ? WandService.upgradeItemCount(wandData.level()) : 0;
		double needMana = hasWand ? WandService.upgradeManaCost(wandData.level()) : 0.0;
		int haveAether = menu.countStation(FocusTableMenu.AETHER_SLOT, AozheItems.AETHER_STONE);
		int haveFracture = menu.countStation(FocusTableMenu.FRACTURE_SLOT, AozheItems.FRACTURE_STONE);
		AozheSyncData sync = AozheAttachments.synced(player);
		double haveMana = sync.mana();
		double maxMana = sync.maxMana();

		// 奥石行（槽位 14,84）
		drawLabelRow(graphics, font, px + 36, py + 84, 164, Component.translatable("screen.aozhe.focus.aether"),
				haveAether + "/" + needItems, hasWand && haveAether >= needItems);
		// 裂化石行（槽位 14,102）
		drawLabelRow(graphics, font, px + 36, py + 102, 164, Component.translatable("screen.aozhe.focus.fracture"),
				haveFracture + "/" + needItems, hasWand && haveFracture >= needItems);
		// 法力行
		String manaText = WandServiceFmt.fmt(hasWand ? Math.max(0.0, haveMana) : 0.0) + " / " + WandServiceFmt.fmt(needMana)
				+ (maxMana > 0.0 ? " (" + WandServiceFmt.fmt(maxMana) + ")" : "");
		boolean manaOk = hasWand && haveMana + 1.0E-9 >= needMana;
		VanillaUi.manaLine(graphics, font, px + 36, py + 120, 164, Component.translatable("screen.aozhe.focus.mana"), manaText, manaOk, P);

		for (Slot slot : menu.slots) {
			VanillaUi.slot(graphics, px + slot.x, py + slot.y, P);
		}
	}

	private static void drawLabelRow(GuiGraphicsExtractor graphics, Font font, int x, int y, int w, Component label,
			String amount, boolean enough) {
		VanillaUi.rowStrip(graphics, x, y, w, enough, P);
		graphics.text(font, label, x + 6, y + 5, P.text, false);
		graphics.text(font, amount, x + w - 3 - font.width(amount), y + 5, enough ? P.ok : P.bad, false);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		VanillaUi.inventoryTitle(graphics, this.font, this.playerInventoryTitle, 23, 141, P);
	}
}
