package com.zeroday.aozhe.client;

import com.zeroday.aozhe.menu.WandRepairerMenu;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandRepairerService;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 奥法法杖修复器界面：放入法杖与秘石，点击修复消耗所需秘石并按每颗 +50 耐久恢复。 */
public final class WandRepairerScreen extends AbstractContainerScreen<WandRepairerMenu> {
	private static final int PANEL_W = 208;
	private static final int PANEL_H = 236;
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;

	public WandRepairerScreen(WandRepairerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PANEL_W, PANEL_H);
	}

	@Override
	protected void init() {
		super.init();
		// 小窗/默认布局下保证标题与修复、关闭按钮始终留在屏幕内。
		topPos = Math.max(0, topPos);
		leftPos = Math.max(0, leftPos);
		int buttonW = 94;
		int buttonH = 18;
		int buttonY = topPos + 20;
		addRenderableWidget(new SpellActionButton(leftPos + 8, buttonY, buttonW, buttonH,
				Component.translatable("button.aozhe.wand_repairer.repair"),
				0xFFB56BFF, 0xFF5A3D99, 0xEE281A46, 0xEE3A2A63, 0xFFF3E8FF,
				() -> ClientPlayNetworking.send(new WandPayloads.RepairWand())));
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
		ItemStack wandStack = menu.getStationStack(WandRepairerMenu.WAND_SLOT);
		boolean hasWand = wandStack.getItem() instanceof WandItem;
		WandData wandData = hasWand ? WandComponents.getOrDefault(wandStack) : null;
		int maxDurability = hasWand ? Math.max(0, wandStack.getMaxDamage()) : 0;
		int damage = hasWand && wandStack.isDamageableItem() ? Math.max(0, wandStack.getDamageValue()) : 0;
		int currentDurability = Math.max(0, maxDurability - damage);
		boolean full = hasWand && damage <= 0;
		int haveAether = menu.countStation(WandRepairerMenu.AETHER_SLOT, AozheItems.AETHER_STONE);
		int needStones = hasWand ? WandRepairerService.stonesNeeded(damage) : 0;

		VanillaUi.inset(graphics, px + 7, py + 42, 194, 96, P);
		int textX = px + 38;
		if (!hasWand) {
			graphics.text(font, Component.translatable("screen.aozhe.wand_repairer.empty"), textX, py + 48, P.dimText, false);
		} else {
			graphics.text(font, wandStack.getHoverName(), textX, py + 44, P.title, true);
			String qualityName = Component.translatable(wandData.qualityEnum().translationKey()).getString();
			graphics.text(font, Component.literal(qualityName + " · Lv." + wandData.level()), textX, py + 55, P.text, false);
			graphics.text(font, Component.translatable("screen.aozhe.wand_repairer.durability", currentDurability, maxDurability),
					textX, py + 66, full ? P.ok : P.gold, true);
			int barX = textX;
			int barY = py + 77;
			int barW = px + 194 - barX;
			int barH = 4;
			graphics.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, 0xFF07101A);
			graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF1A1430);
			int filled = maxDurability > 0 ? Math.round(barW * (currentDurability / (float) maxDurability)) : 0;
			float ratio = maxDurability > 0 ? currentDurability / (float) maxDurability : 0.0F;
			int barColor = full ? P.ok : (ratio > 0.5F ? 0xFFB56BFF : (ratio > 0.2F ? P.gold : P.bad));
			if (filled > 0) {
				graphics.fill(barX, barY, barX + Math.min(barW, filled), barY + barH, barColor);
			}
		}

		String materialAmount = !hasWand || full ? "0 / 0" : haveAether + " / " + needStones;
		boolean materialOk = hasWand && (full || haveAether >= needStones);
		drawLabelRow(graphics, font, px + 36, py + 84, 164,
				Component.translatable("screen.aozhe.wand_repairer.aether"), materialAmount, materialOk);
		graphics.text(font, Component.translatable("screen.aozhe.wand_repairer.per_stone"), textX, py + 108, P.dimText, false);

		Component planLine;
		int planColor = P.text;
		if (!hasWand) {
			planLine = Component.translatable("screen.aozhe.wand_repairer.empty");
			planColor = P.dimText;
		} else if (full) {
			planLine = Component.translatable("screen.aozhe.wand_repairer.full");
			planColor = P.ok;
		} else if (haveAether <= 0) {
			planLine = Component.translatable("screen.aozhe.wand_repairer.need_stones", needStones);
			planColor = P.bad;
		} else {
			WandRepairerService.RepairPlan plan = WandRepairerService.plan(damage, haveAether);
			planLine = Component.translatable("screen.aozhe.wand_repairer.plan", plan.stonesUsed(), plan.durabilityRestored());
			planColor = plan.remainingDamage() == 0 ? P.ok : P.gold;
		}
		graphics.text(font, font.plainSubstrByWidth(planLine.getString(), 160), textX, py + 121, planColor, false);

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
