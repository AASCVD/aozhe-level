package com.zeroday.aozhe.client;

import com.zeroday.aozhe.melee.MeleeUpgradeService;
import com.zeroday.aozhe.melee.MeleeWeaponData;
import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import com.zeroday.aozhe.menu.MeleeUpgradeMenu;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.registry.AozheItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 近战武器升级台界面：放入武器与以太石，点击升级按钮消耗材料提升武器 +1 级（每级+1.3攻击力，无上限）。 */
public final class MeleeUpgradeScreen extends AbstractContainerScreen<MeleeUpgradeMenu> {
	private static final int PANEL_W = 208;
	private static final int PANEL_H = 236;
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;

	public MeleeUpgradeScreen(MeleeUpgradeMenu menu, Inventory inventory, Component title) {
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
				Component.translatable("button.aozhe.melee_upgrade.upgrade"),
				0xFFF0B95B, 0xFF9B6A24, 0xEE3A2810, 0xEE5C441F, 0xFFFFF3D9,
				() -> ClientPlayNetworking.send(new WandPayloads.UpgradeMeleeWeapon())));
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
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, px, py, imageWidth, imageHeight, P);
		VanillaUi.title(graphics, font, this.title, px + 8, py + 6, P);
		if (this.minecraft.player == null) {
			return;
		}
		ItemStack weapon = menu.getStationStack(MeleeUpgradeMenu.WEAPON_SLOT);
		boolean hasWeapon = MeleeWeaponSystem.isMeleeWeapon(weapon);
		MeleeWeaponData data = MeleeWeaponData.get(weapon);
		int need = MeleeUpgradeService.stonesNeeded(data.level);
		int have = menu.countStation(MeleeUpgradeMenu.STONE_SLOT, AozheItems.AETHER_STONE);
		VanillaUi.inset(graphics, px + 7, py + 42, 194, 96, P);
		int textX = px + 38;
		if (!hasWeapon) {
			graphics.text(font, Component.translatable("screen.aozhe.melee_upgrade.empty"), textX, py + 50, P.dimText, false);
		} else {
			graphics.text(font, weapon.getHoverName(), textX, py + 45, P.title, true);
			graphics.text(font, Component.translatable("screen.aozhe.melee_upgrade.level", data.level, data.level + 1,
					String.format(java.util.Locale.ROOT, "%.1f", MeleeUpgradeService.nextLevelBonus(data.level))), textX, py + 57, P.text, false);
			graphics.text(font, Component.translatable("screen.aozhe.melee_upgrade.current_bonus",
					String.format(java.util.Locale.ROOT, "%.1f", data.levelAttackBonus())), textX, py + 68, P.dimText, false);
		}
		String amount = (hasWeapon ? have : 0) + " / " + (hasWeapon ? need : 0);
		drawLabelRow(graphics, font, px + 36, py + 84, 164, Component.translatable("screen.aozhe.melee_upgrade.aether"), amount, hasWeapon && have >= need);
		Component planLine;
		int planColor = P.text;
		if (!hasWeapon) {
			planLine = Component.translatable("screen.aozhe.melee_upgrade.empty");
			planColor = P.dimText;
		} else if (have < need) {
			planLine = Component.translatable("screen.aozhe.melee_upgrade.need_stone", need, have);
			planColor = P.bad;
		} else {
			planLine = Component.translatable("screen.aozhe.melee_upgrade.plan", need, data.level + 1,
					String.format(java.util.Locale.ROOT, "%.1f", data.levelAttackBonus() + MeleeWeaponData.ATTACK_PER_LEVEL));
			planColor = P.ok;
		}
		graphics.text(font, font.plainSubstrByWidth(planLine.getString(), 164), textX, py + 108, planColor, false);
		graphics.text(font, Component.translatable("screen.aozhe.melee_upgrade.hint"), textX, py + 122, P.dimText, false);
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
