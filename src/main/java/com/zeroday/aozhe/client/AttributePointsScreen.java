package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheSyncData;
import com.zeroday.aozhe.network.WandPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** 自由属性加点界面：每级获得 1 点，可分配到生命/力量/移动速度/法力上限/法术伤害。 */
public final class AttributePointsScreen extends Screen {
	private static final int PANEL_W = 260;
	private static final int PANEL_H = 222;
	private static final VanillaUi.Palette P = VanillaUi.ALTAR;
	private static final String[] KEYS = {
			AozheLevelService.ATTR_HEALTH,
			AozheLevelService.ATTR_STRENGTH,
			AozheLevelService.ATTR_MOVE_SPEED,
			AozheLevelService.ATTR_MANA,
			AozheLevelService.ATTR_SPELL_DAMAGE
	};
	private int panelX;
	private int panelY;

	public AttributePointsScreen() {
		super(Component.translatable("screen.aozhe.attributes.title"));
	}

	@Override
	protected void init() {
		super.init();
		panelX = (this.width - PANEL_W) / 2;
		panelY = (this.height - PANEL_H) / 2;
		for (int i = 0; i < KEYS.length; i++) {
			final String key = KEYS[i];
			int rowY = panelY + 36 + i * 28;
			addRenderableWidget(new SpellActionButton(panelX + 234, rowY + 5, 18, 18, Component.literal("+"),
					0xFFFFD86B, 0xFF8A651C, 0xEE3A2E14, 0xEE5A4720, 0xFFFFF2C8,
					() -> ClientPlayNetworking.send(new WandPayloads.AllocateAttribute(key))));
		}
		addRenderableWidget(new SpellActionButton(panelX + 12, panelY + 194, 110, 18,
				Component.translatable("button.aozhe.attributes.reset"),
				0xFFD59BFF, 0xFF6A3596, 0xEE2E1A4A, 0xEE4D2B78, 0xFFFFF0FF,
				() -> ClientPlayNetworking.send(new WandPayloads.ResetAttributes())));
		addRenderableWidget(new SpellActionButton(panelX + 138, panelY + 194, 110, 18,
				Component.translatable("button.aozhe.close"),
				0xFF35D8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF, this::onClose));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Font font = this.minecraft.font;
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, panelX, panelY, PANEL_W, PANEL_H, P);
		LocalPlayer player = this.minecraft.player;
		AozheSyncData sync = player == null ? AozheSyncData.EMPTY : AozheAttachments.synced(player);
		int available = Math.max(0, sync.level() - totalAllocated(sync));
		graphics.text(font, this.title, panelX + 10, panelY + 8, P.title, true);
		String availText = Component.translatable("screen.aozhe.attributes.available", available).getString();
		graphics.text(font, availText, panelX + PANEL_W - 10 - font.width(availText), panelY + 8,
				available > 0 ? P.gold : P.dimText, false);
		graphics.text(font, Component.translatable("screen.aozhe.attributes.hint"), panelX + 10, panelY + 20, P.dimText, false);
		graphics.fill(panelX + 8, panelY + 32, panelX + PANEL_W - 8, panelY + 33, P.borderTop1);

		for (int i = 0; i < KEYS.length; i++) {
			String key = KEYS[i];
			int rowY = panelY + 36 + i * 28;
			int points = Math.max(0, sync.attributePoints().getOrDefault(key, 0));
			graphics.fill(panelX + 8, rowY, panelX + PANEL_W - 8, rowY + 26, P.rowBg);
			graphics.fill(panelX + 8, rowY, panelX + 10, rowY + 26, points > 0 ? P.okBar : P.gold);
			graphics.text(font, Component.translatable("screen.aozhe.attributes." + key), panelX + 14, rowY + 8, P.title, false);
			graphics.text(font, Component.translatable("screen.aozhe.attributes.allocated", points),
					panelX + 72, rowY + 8, points > 0 ? P.gold : P.dimText, false);
			String desc = font.plainSubstrByWidth(
					Component.translatable("screen.aozhe.attributes." + key + ".desc").getString(), 100);
			graphics.text(font, desc, panelX + 126, rowY + 8, P.text, false);
		}
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private static int totalAllocated(AozheSyncData sync) {
		int sum = 0;
		for (int value : sync.attributePoints().values()) {
			sum += Math.max(0, value);
		}
		return sum;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
