package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheConfig;
import com.zeroday.aozhe.AozheSyncData;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.menu.AltarMenu;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.registry.AozheItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 奥者祭坛界面：紧凑原版布局 + 暖金主题配色。 */
public final class AltarScreen extends AbstractContainerScreen<AltarMenu> {
	private static final int PANEL_W = 208;
	private static final int PANEL_H = 268;
	private static final VanillaUi.Palette P = VanillaUi.ALTAR;

	public AltarScreen(AltarMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PANEL_W, PANEL_H);
	}

	@Override
	protected void init() {
		super.init();
		topPos = Math.max(0, topPos);
		leftPos = Math.max(0, leftPos);
		int buttonW = 94;
		int buttonH = 18;
		int buttonY = topPos + 22;
		addRenderableWidget(new SpellActionButton(leftPos + 8, buttonY, buttonW, buttonH,
				Component.translatable("button.aozhe.altar.upgrade"),
				0xFFFFD86B, 0xFF8A651C, 0xEE3A2E14, 0xEE5A4720, 0xFFFFF2C8,
				() -> ClientPlayNetworking.send(new WandPayloads.UpgradeAltar())));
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
		VanillaUi.title(graphics, font, this.title, px + 8, py + 7, P);

		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}
		AozheSyncData sync = AozheAttachments.synced(player);
		AozheConfig cfg = AozheConfig.get();
		AozheConfig.AltarCfg altar = cfg.altar;
		int tier = sync.altarTier();

		VanillaUi.inset(graphics, px + 7, py + 46, 194, 58, P);
		VanillaUi.slot(graphics, px + 13, py + 53, P);
		graphics.item(new ItemStack(AozheItems.ALTAR_CORE), px + 13, py + 53);
		int textX = px + 36;
		graphics.text(font, Component.translatable("screen.aozhe.altar.tier_now", tier), textX, py + 50, P.title, true);
		graphics.text(font, Component.translatable("screen.aozhe.altar.tier_next", tier + 1), textX, py + 61, P.gold, false);
		int h0 = (int) Math.round(cfg.health.initialCap + tier * cfg.health.capPerTier);
		int h1 = (int) Math.round(cfg.health.initialCap + (tier + 1) * cfg.health.capPerTier);
		int s0 = (int) Math.round(cfg.strength.initialCap + tier * cfg.strength.capPerTier);
		int s1 = (int) Math.round(cfg.strength.initialCap + (tier + 1) * cfg.strength.capPerTier);
		int m0 = (int) Math.round(cfg.mana.initialCap + tier * cfg.mana.capPerTier);
		int m1 = (int) Math.round(cfg.mana.initialCap + (tier + 1) * cfg.mana.capPerTier);
		graphics.text(font, Component.translatable("screen.aozhe.altar.cap_health", h0, h1), textX, py + 74, P.text, false);
		graphics.text(font, Component.translatable("screen.aozhe.altar.cap_strength", s0, s1), textX, py + 84, P.text, false);
		graphics.text(font, Component.translatable("screen.aozhe.altar.cap_mana", m0, m1), textX, py + 94, P.text, false);

		graphics.text(font, Component.translatable("screen.aozhe.arcanum.materials"), px + 8, py + 109, P.text, true);
		int row1 = py + 121;
		int mystic = countItem(player, AozheItems.MYSTIC_STONE);
		VanillaUi.iconCell(graphics, font, px + 8, row1, 93, new ItemStack(AozheItems.MYSTIC_STONE),
				Component.translatable("screen.aozhe.altar.mystic"), mystic + "/" + altar.mysticCost, mystic >= altar.mysticCost, P);
		int diamond = countItem(player, Items.DIAMOND);
		VanillaUi.iconCell(graphics, font, px + 103, row1, 93, new ItemStack(Items.DIAMOND),
				Component.translatable("screen.aozhe.altar.diamond"), diamond + "/" + altar.diamondCost, diamond >= altar.diamondCost, P);
		int row2 = py + 139;
		int gold = countItem(player, Items.GOLD_BLOCK);
		VanillaUi.iconCell(graphics, font, px + 8, row2, 93, new ItemStack(Items.GOLD_BLOCK),
				Component.translatable("screen.aozhe.altar.gold"), gold + "/" + altar.goldBlockCost, gold >= altar.goldBlockCost, P);
		VanillaUi.levelCell(graphics, font, px + 103, row2, 93, Component.translatable("screen.aozhe.altar.level_short"),
				sync.level() + "/" + altar.requiredLevel, sync.level() >= altar.requiredLevel, P);
		int row3 = py + 158;
		boolean manaOk = sync.mana() + 1.0E-9 >= altar.manaCost;
		String manaText = WandServiceFmt.fmt(sync.mana()) + " / " + WandServiceFmt.fmt(altar.manaCost)
				+ (sync.maxMana() > 0.0 ? " (" + WandServiceFmt.fmt(sync.maxMana()) + ")" : "");
		VanillaUi.manaLine(graphics, font, px + 8, row3, 192, Component.translatable("screen.aozhe.focus.mana"), manaText, manaOk, P);

		for (Slot slot : menu.slots) {
			VanillaUi.slot(graphics, px + slot.x, py + slot.y, P);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		VanillaUi.inventoryTitle(graphics, this.font, this.playerInventoryTitle, 23, 178, P);
	}

	private static int countItem(LocalPlayer player, Item item) {
		Inventory inventory = player.getInventory();
		int total = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}
}
