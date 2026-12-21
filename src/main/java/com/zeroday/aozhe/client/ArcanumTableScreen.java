package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheSyncData;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.element.ElementRegistry;
import com.zeroday.aozhe.menu.ArcanumTableMenu;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.spell.LearnedSpell;
import com.zeroday.aozhe.spell.Spell;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.spell.SpellService;
import com.zeroday.aozhe.wand.WandQuality;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 奥秘台技能升级界面：点击“升级技能”打开类似原版背包网格的法术选择小界面（只显示图标和名字）。 */
public final class ArcanumTableScreen extends AbstractContainerScreen<ArcanumTableMenu> {
	private static final int PANEL_W = 208;
	private static final int PANEL_H = 256;
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;
	private static final int COLS = 3;
	private static final int CELL_W = 64;
	private static final int CELL_H = 24;
	private static String selectedSpellId;

	private SpellActionButton selectButton;
	private SpellActionButton upgradeButton;
	private SpellActionButton closeButton;
	private boolean pickerOpen;
	private int pickerX, pickerY, pickerW, pickerH;
	private List<String> pickerIds = List.of();

	public ArcanumTableScreen(ArcanumTableMenu menu, Inventory inventory, Component title) {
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
		selectButton = new SpellActionButton(leftPos + 8, buttonY, buttonW, buttonH,
				Component.translatable("button.aozhe.arcanum.select"),
				0xFFD59BFF, 0xFF6A3596, 0xEE2E1A4A, 0xEE4D2B78, 0xFFFFF0FF, this::openPicker);
		addRenderableWidget(selectButton);
		closeButton = new SpellActionButton(leftPos + 106, buttonY, buttonW, buttonH,
				Component.translatable("button.aozhe.close"),
				0xFF35D8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF, this::onClose);
		addRenderableWidget(closeButton);
		// 升级按钮独立放在界面底部；窗口较矮时上移到屏幕内，避免默认布局下被挤出屏幕。
		int upgradeY = Math.min(topPos + 231, Math.max(topPos + 42, this.height - buttonH - 4));
		upgradeButton = new SpellActionButton(leftPos + (PANEL_W - buttonW) / 2, upgradeY, buttonW, buttonH,
				Component.translatable("button.aozhe.arcanum.upgrade"),
				0xFFD59BFF, 0xFF6A3596, 0xEE2E1A4A, 0xEE4D2B78, 0xFFFFF0FF, this::upgradeSelected);
		addRenderableWidget(upgradeButton);
	}

	private void upgradeSelected() {
		ClientPlayNetworking.send(new WandPayloads.UpgradeSpell(selectedSpellId == null ? "" : selectedSpellId));
	}

	private static List<String> learnedSpellIds(LocalPlayer player) {
		AozheSyncData sync = AozheAttachments.synced(player);
		List<String> ids = new ArrayList<>();
		for (Spell spell : SpellRegistry.all()) {
			String id = spell.id().toString();
			if (sync.learnedSpells().containsKey(id)) {
				ids.add(id);
			}
		}
		for (String id : sync.learnedSpells().keySet()) {
			if (!ids.contains(id)) {
				ids.add(id);
			}
		}
		return ids;
	}

	private void openPicker() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}
		pickerIds = learnedSpellIds(player);
		int rows = Math.max(1, (pickerIds.size() + COLS - 1) / COLS);
		pickerW = 208;
		pickerH = 34 + rows * CELL_H + 28;
		pickerX = (this.width - pickerW) / 2;
		pickerY = (this.height - pickerH) / 2;
		pickerOpen = true;
		if (selectButton != null) {
			selectButton.visible = false;
		}
		if (upgradeButton != null) {
			upgradeButton.visible = false;
		}
		if (closeButton != null) {
			closeButton.visible = false;
		}
	}

	private void closePicker() {
		pickerOpen = false;
		if (selectButton != null) {
			selectButton.visible = true;
		}
		if (upgradeButton != null) {
			upgradeButton.visible = true;
		}
		if (closeButton != null) {
			closeButton.visible = true;
		}
	}

	private int pickerBtnX() {
		return pickerX + (pickerW - 78) / 2;
	}

	private int pickerBtnY() {
		return pickerY + pickerH - 24;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (pickerOpen) {
			double mx = event.x();
			double my = event.y();
			int bx = pickerBtnX();
			int by = pickerBtnY();
			if (mx >= bx && mx < bx + 78 && my >= by && my < by + 18) {
				closePicker();
				return true;
			}
			int gridX = pickerX + 8;
			int gridY = pickerY + 28;
			for (int i = 0; i < pickerIds.size(); i++) {
				int cx = gridX + (i % COLS) * CELL_W;
				int cy = gridY + (i / COLS) * CELL_H;
				if (mx >= cx && mx < cx + CELL_W - 2 && my >= cy && my < cy + 22) {
					selectedSpellId = pickerIds.get(i);
					closePicker();
					return true;
				}
			}
			if (mx < pickerX || mx >= pickerX + pickerW || my < pickerY || my >= pickerY + pickerH) {
				closePicker();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (pickerOpen) {
			if (event.keycode() == 256) {
				closePicker();
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (pickerOpen) {
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (pickerOpen) {
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (pickerOpen) {
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (pickerOpen) {
			return;
		}
		super.extractTooltip(graphics, mouseX, mouseY);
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
		AozheSyncData sync = AozheAttachments.synced(player);
		List<String> ids = learnedSpellIds(player);
		if (selectedSpellId != null && !ids.contains(selectedSpellId)) {
			selectedSpellId = null;
		}

		VanillaUi.inset(graphics, px + 7, py + 42, 194, 96, P);
		boolean hasSelection = selectedSpellId != null;
		WandQuality costQuality = WandQuality.COMMON;
		boolean hasSpell = false;
		int needAether = 0;
		double needMana = 0.0;
		int needCores = 0;
		int needNatureCores = 0;
		if (!hasSelection) {
			String prompt = font.plainSubstrByWidth(
					Component.translatable("screen.aozhe.arcanum.select_prompt").getString(), 158);
			graphics.text(font, prompt, px + 38, py + 62, P.dimText, false);
		} else {
			int index = ids.indexOf(selectedSpellId);
			Identifier spellId = Identifier.tryParse(selectedSpellId);
			LearnedSpell learned = sync.learnedSpells().get(selectedSpellId);
			Component spellName = spellId == null ? Component.literal(selectedSpellId) : SpellRegistry.displayName(spellId);
			WandQuality quality = learned == null ? WandQuality.COMMON : learned.qualityEnum();
			int textX = px + 38;
			graphics.text(font, font.plainSubstrByWidth(spellName.getString(), 150), textX, py + 44, P.title, true);
			AozheElement element = spellId == null ? null : ElementRegistry.getSpellElement(spellId);
			String elementText = element != null
					? Component.translatable("tooltip.aozhe.book.element", Component.translatable(element.translationKey())).getString()
					: Component.translatable("tooltip.aozhe.book.element_none").getString();
			String qualityElement = font.plainSubstrByWidth(
					Component.translatable(quality.translationKey()).getString() + " · " + elementText, 150);
			graphics.text(font, qualityElement, textX, py + 53, P.gold, false);
			if (learned != null) {
				int maxLevel = spellId == null ? LearnedSpell.MAX_LEVEL : SpellRegistry.maxLevel(selectedSpellId);
				boolean infinite = maxLevel >= Spell.INFINITE_LEVEL;
				boolean playerCapped = learned.level() >= sync.level();
				String learnedQuality = Component.translatable(learned.qualityEnum().translationKey()).getString();
				String levelText = infinite
						? "Lv." + learned.level() + " · " + learnedQuality
						: "Lv." + learned.level() + " / " + maxLevel + " · " + learnedQuality;
				graphics.text(font, Component.literal(levelText), textX, py + 62, P.text, false);
				String indexText = (index + 1) + "/" + ids.size();
				graphics.text(font, indexText, px + 198 - font.width(indexText), py + 62, P.dimText, false);
				Component preview = !infinite && learned.level() >= maxLevel
						? Component.translatable("screen.aozhe.arcanum.maxed")
						: (playerCapped
								? Component.translatable("screen.aozhe.arcanum.player_level_cap", sync.level())
								: Component.translatable("screen.aozhe.arcanum.next_level", learned.level() + 1));
				graphics.text(font, font.plainSubstrByWidth(preview.getString(), 160), textX, py + 71, P.gold, true);
				costQuality = learned.qualityEnum();
				needAether = SpellService.aetherNeeded(costQuality);
				needMana = SpellService.manaNeeded(costQuality);
				int maxLevelForCost = spellId == null ? LearnedSpell.MAX_LEVEL : SpellRegistry.maxLevel(selectedSpellId);
				hasSpell = learned.level() < sync.level()
						&& (maxLevelForCost >= Spell.INFINITE_LEVEL || learned.level() < maxLevelForCost);
				needCores = spellId == null ? 0 : SpellService.iceCoresNeeded(spellId);
				needNatureCores = spellId == null ? 0 : SpellService.natureCoresNeeded(spellId);
			}
		}

		if (hasSelection) {
			int haveAether = menu.countStation(ArcanumTableMenu.AETHER_SLOT, AozheItems.AETHER_STONE);
			double haveMana = sync.mana();
			double maxMana = sync.maxMana();

			// 奥石（槽位 14,82）
			drawLabelRow(graphics, font, px + 36, py + 82, 164, Component.translatable("screen.aozhe.focus.aether"),
					haveAether + "/" + needAether, hasSpell && haveAether >= needAether);
			boolean iceSpell = needCores > 0;
			if (iceSpell) {
				int haveCores = SpellService.countPlayerItem(player, AozheItems.EXTREME_ICE_CORE);
				VanillaUi.slot(graphics, px + 14, py + 101, P);
				graphics.item(new ItemStack(AozheItems.EXTREME_ICE_CORE), px + 14, py + 101);
				drawLabelRow(graphics, font, px + 36, py + 100, 164, Component.translatable("screen.aozhe.arcanum.ice_core"),
						haveCores + "/" + needCores, hasSpell && haveCores >= needCores);
			}
			boolean natureSpell = needNatureCores > 0;
			if (natureSpell) {
				int haveNature = SpellService.countPlayerItem(player, AozheItems.NATURE_CORE);
				int rowY = py + (iceSpell ? 118 : 101);
				VanillaUi.slot(graphics, px + 14, rowY, P);
				graphics.item(new ItemStack(AozheItems.NATURE_CORE), px + 14, rowY);
				drawLabelRow(graphics, font, px + 36, rowY - 1, 164, Component.translatable("screen.aozhe.arcanum.nature_core"),
						haveNature + "/" + needNatureCores, hasSpell && haveNature >= needNatureCores);
			}
			int manaY = py + ((iceSpell || natureSpell) ? (natureSpell && iceSpell ? 135 : 118) : 100);
			String manaText = WandServiceFmt.fmt(Math.max(0.0, haveMana)) + " / " + WandServiceFmt.fmt(needMana)
					+ (maxMana > 0.0 ? " (" + WandServiceFmt.fmt(maxMana) + ")" : "");
			VanillaUi.manaLine(graphics, font, px + 36, manaY, 164, Component.translatable("screen.aozhe.focus.mana"), manaText,
					hasSpell && haveMana + 1.0E-9 >= needMana, P);
		}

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
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		if (pickerOpen) {
			drawPicker(graphics, mouseX, mouseY);
		}
	}

	/** 类似原版背包网格的法术选择小界面：三列槽位，只显示图标与名字。 */
	private void drawPicker(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Font font = this.font;
		// 模态隔离：强遮罩 + 不透明弹窗底板，阻断底层界面、物品提示与输入穿透
		graphics.fill(0, 0, this.width, this.height, 0xD8000000);
		graphics.fill(pickerX, pickerY, pickerX + pickerW, pickerY + pickerH, 0xFF0B111E);
		VanillaUi.panel(graphics, pickerX, pickerY, pickerW, pickerH, P);
		VanillaUi.title(graphics, font, Component.translatable("screen.aozhe.arcanum.select_title"), pickerX + 8, pickerY + 8, P);
		if (pickerIds.isEmpty()) {
			graphics.centeredText(font, Component.translatable("screen.aozhe.wand_empty"), pickerX + pickerW / 2, pickerY + 44, P.dimText);
		} else {
			int gridX = pickerX + 8;
			int gridY = pickerY + 28;
			for (int i = 0; i < pickerIds.size(); i++) {
				int cx = gridX + (i % COLS) * CELL_W;
				int cy = gridY + (i / COLS) * CELL_H;
				boolean hovered = mouseX >= cx && mouseX < cx + CELL_W - 2 && mouseY >= cy && mouseY < cy + 22;
				if (hovered) {
					graphics.fill(cx - 1, cy - 1, cx + CELL_W - 1, cy + 23, 0x664D2B78);
					graphics.fill(cx - 1, cy - 1, cx + CELL_W - 1, cy, 0xFFD59BFF);
					graphics.fill(cx - 1, cy + 22, cx + CELL_W - 1, cy + 23, 0xFF6A3596);
				}
				VanillaUi.slot(graphics, cx + 2, cy + 3, P);
				SpellIcons.drawFor(pickerIds.get(i), graphics, SpellIcons.kindOf(pickerIds.get(i)), cx + 2, cy + 3, 1);
				Identifier id = Identifier.tryParse(pickerIds.get(i));
				String name = id == null ? pickerIds.get(i) : SpellRegistry.displayName(id).getString();
				name = font.plainSubstrByWidth(name, CELL_W - 24);
				graphics.text(font, name, cx + 22, cy + 8, hovered ? P.gold : P.text, false);
			}
		}
		// 关闭按钮（主题色）
		int bx = pickerBtnX();
		int by = pickerBtnY();
		boolean hovered = mouseX >= bx && mouseX < bx + 78 && mouseY >= by && mouseY < by + 18;
		graphics.fill(bx, by, bx + 78, by + 18, 0xFF000000);
		graphics.fill(bx + 1, by + 1, bx + 77, by + 17, hovered ? 0xFF4D2B78 : 0xFF2E1A4A);
		graphics.fill(bx + 1, by + 1, bx + 77, by + 2, 0xFFD59BFF);
		graphics.fill(bx + 1, by + 16, bx + 77, by + 17, 0xFF6A3596);
		graphics.fill(bx + 1, by + 1, bx + 2, by + 17, 0xFF6A3596);
		graphics.fill(bx + 76, by + 1, bx + 77, by + 17, 0xFF6A3596);
		Component closeText = Component.translatable("button.aozhe.close");
		graphics.text(font, closeText, bx + 39 - font.width(closeText) / 2, by + 5, hovered ? 0xFFFFFFFF : 0xFFFFF0FF, true);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		VanillaUi.inventoryTitle(graphics, this.font, this.playerInventoryTitle, 23, 139, P);
	}
}
