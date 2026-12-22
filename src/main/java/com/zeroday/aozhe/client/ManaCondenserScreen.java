package com.zeroday.aozhe.client;

import com.zeroday.aozhe.blockentity.ManaCondenserBlockEntity;
import com.zeroday.aozhe.menu.ManaCondenserMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 法力凝聚器界面：三种法力瓶选择按钮 + 浓度/速率/进度显示 + 奥石输入与法力瓶输出槽。 */
public final class ManaCondenserScreen extends AbstractContainerScreen<ManaCondenserMenu> {
	private static final int PANEL_W = 220;
	private static final int PANEL_H = 238;
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;
	private static final String[] TIER_KEYS = {
			"screen.aozhe.mana_condenser.tier_basic",
			"screen.aozhe.mana_condenser.tier_medium",
			"screen.aozhe.mana_condenser.tier_advanced"
	};
	private static final int[] ACCENTS = {0xFF35D8FF, 0xFF5B9CFF, 0xFFC58BFF};
	private static final int[] DARKS = {0xFF1A6A86, 0xFF224A99, 0xFF5A3D99};
	private static final int[] FILLS = {0xEE0F3A4D, 0xEE12254D, 0xEE281A46};
	private static final int[] FILLS2 = {0xEE1D6685, 0xEE214A8A, 0xEE3A2A63};

	public ManaCondenserScreen(ManaCondenserMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PANEL_W, PANEL_H);
	}

	@Override
	protected void init() {
		super.init();
		topPos = Math.max(0, topPos);
		leftPos = Math.max(0, leftPos);
		int w = 64;
		for (int tier = 0; tier < 3; tier++) {
			final int id = tier;
			var button = new SpellActionButton(leftPos + 8 + tier * 70, topPos + 20, w, 18,
					Component.translatable(TIER_KEYS[tier]), ACCENTS[tier], DARKS[tier], FILLS[tier], FILLS2[tier],
					0xFFF2F8FF, () -> {
						if (this.minecraft != null && this.minecraft.gameMode != null) {
							this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
						}
					});
			addRenderableWidget(button);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int px = leftPos;
		int py = topPos;
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, px, py, imageWidth, imageHeight, P);
		VanillaUi.title(graphics, font, this.title, px + 8, py + 5, P);
		int selected = Math.max(0, Math.min(2, menu.selectedTier()));
		int active = menu.activeTier();
		int progress = Math.max(0, menu.progressMana());
		int target = Math.max(0, menu.targetMana());
		int conc = Math.max(0, Math.min(100, menu.concentrationPercent()));
		int rate = ManaCondenserBlockEntity.BASE_MANA_PER_SECOND
				+ (int) Math.round(ManaCondenserBlockEntity.MAX_MANA_PER_SECOND_BONUS * conc / 100.0);

		VanillaUi.inset(graphics, px + 7, py + 44, 206, 98, P);
		int recipeTier = active >= 0 ? active : selected;
		int bottleMana = ManaCondenserBlockEntity.MANA_VALUES[recipeTier];
		int stoneCost = ManaCondenserBlockEntity.AETHER_COSTS[recipeTier];
		graphics.text(font, Component.translatable("screen.aozhe.mana_condenser.concentration", conc),
				px + 14, py + 49, P.text, false);
		graphics.text(font, Component.translatable("screen.aozhe.mana_condenser.rate", rate),
				px + 114, py + 49, P.ok, false);
		graphics.text(font, Component.translatable("screen.aozhe.mana_condenser.recipe", bottleMana, stoneCost),
				px + 14, py + 60, P.gold, false);

		// 进度条
		int barX = px + 44;
		int barY = py + 108;
		int barW = 91;
		int barH = 5;
		graphics.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, 0xFF07101A);
		graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF1A1430);
		float ratio = target > 0 ? Math.max(0.0F, Math.min(1.0F, progress / (float) target)) : 0.0F;
		int filled = Math.round(barW * ratio);
		if (filled > 0) {
			graphics.fill(barX, barY, barX + filled, barY + barH, ACCENTS[recipeTier]);
		}
		String progressText = active >= 0
				? progress + " / " + target + " 法力"
				: Component.translatable("screen.aozhe.mana_condenser.idle_or_wait").getString();
		graphics.text(font, Component.literal(progressText), barX, barY + 9, active >= 0 ? P.text : P.dimText, false);
		if (active >= 0 && target > 0) {
			int remain = Math.max(0, target - progress);
			int eta = rate > 0 ? (int) Math.ceil(remain / (double) rate) : 0;
			String etaText = Component.translatable("screen.aozhe.mana_condenser.eta", eta).getString();
			graphics.text(font, Component.literal(etaText), barX, barY + 20, P.dimText, false);
		}
		// 输入/输出槽标注
		graphics.text(font, Component.translatable("screen.aozhe.mana_condenser.input"),
				px + 12, py + 68, P.dimText, false);
		graphics.text(font, Component.translatable("screen.aozhe.mana_condenser.output"),
				px + 134, py + 68, P.dimText, false);
		for (var slot : menu.slots) {
			VanillaUi.slot(graphics, px + slot.x, py + slot.y, P);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		VanillaUi.inventoryTitle(graphics, this.font, this.playerInventoryTitle, ManaCondenserMenu.INVENTORY_X, 143, P);
	}
}
