package com.zeroday.aozhe.client;

import com.zeroday.aozhe.network.GuildPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 公会核心模板界面：只有“退出公会”和“获得xxx公会勋章”两个功能。 */
public final class GuildCoreTemplateScreen extends Screen {
	private static final int PANEL_W = 280;
	private static final int PANEL_H = 148;
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;
	private GuildPayloads.CoreTemplateState state;
	private int panelX;
	private int panelY;

	public GuildCoreTemplateScreen(GuildPayloads.CoreTemplateState state) {
		super(Component.translatable("screen.aozhe.guild.core_template"));
		this.state = state;
	}

	public static void receive(GuildPayloads.CoreTemplateState payload) {
		Minecraft mc = Minecraft.getInstance();
		if (payload.open()) {
			if (mc.gui.screen() instanceof GuildCoreTemplateScreen screen) {
				screen.applyState(payload);
			} else {
				mc.gui.setScreen(new GuildCoreTemplateScreen(payload));
			}
		} else if (mc.gui.screen() instanceof GuildCoreTemplateScreen screen) {
			if (payload.guildName() == null || payload.guildName().isEmpty()) {
				screen.onClose();
			} else {
				screen.applyState(payload);
			}
		}
	}

	private void applyState(GuildPayloads.CoreTemplateState next) {
		if (next == null) {
			return;
		}
		this.state = next;
		refreshWidgets();
	}

	@Override
	protected void init() {
		super.init();
		panelX = (this.width - PANEL_W) / 2;
		panelY = (this.height - PANEL_H) / 2;
		refreshWidgets();
	}

	private void refreshWidgets() {
		clearWidgets();
		if (state == null) {
			return;
		}
		String guildName = com.zeroday.aozhe.guild.GuildMedals.medalName(state.guildName());
		addRenderableWidget(new SpellActionButton(panelX + 14, panelY + 74, PANEL_W - 28, 24,
				Component.translatable("screen.aozhe.guild.leave"),
				0xFFFF8A8A, 0xFF7A2424, 0xEE3A1A1A, 0xEE5A2626, 0xFFFFE8E8,
				() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("leave_guild", ""))));
		addRenderableWidget(new SpellActionButton(panelX + 14, panelY + 106, PANEL_W - 28, 24,
				Component.translatable("screen.aozhe.guild.claim_medal", guildName),
				0xFFFFD86B, 0xFF8A651C, 0xEE3A2E14, 0xEE5A4720, 0xFFFFF2C8,
				() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("claim_medal", ""))));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Font font = this.minecraft.font;
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, panelX, panelY, PANEL_W, PANEL_H, P);
		graphics.text(font, this.title, panelX + 14, panelY + 10, P.title, true);
		if (state != null) {
			graphics.text(font, Component.translatable("screen.aozhe.guild.template_guild", state.guildName()),
					panelX + 14, panelY + 26, P.gold, false);
			Component warning = Component.translatable(state.leader()
					? "screen.aozhe.guild.leave_warning_leader" : "screen.aozhe.guild.leave_warning_member");
			graphics.text(font, font.plainSubstrByWidth(warning.getString(), PANEL_W - 28), panelX + 14, panelY + 42, P.dimText, false);
			graphics.text(font, Component.translatable("screen.aozhe.guild.template_hint"), panelX + 14, panelY + 54, P.dimText, false);
		}
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}
}
