package com.zeroday.aozhe.client;

import com.zeroday.aozhe.network.GuildPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** 工会控制中心界面（仅会长可打开）：改名、邀请/踢出成员、反作弊开关、扩展领地。 */
public final class GuildCoreScreen extends Screen {
	private static final int PANEL_W = 368;
	private static final int PANEL_H = 326;
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;
	private GuildPayloads.GuildState state;
	private EditBox nameBox;
	private int panelX;
	private int panelY;

	public GuildCoreScreen(GuildPayloads.GuildState state) {
		super(Component.translatable("screen.aozhe.guild.title"));
		this.state = state;
	}

	public static void receive(GuildPayloads.GuildState payload) {
		Minecraft mc = Minecraft.getInstance();
		if (payload.open()) {
			if (mc.gui.screen() instanceof GuildCoreScreen screen) {
				screen.applyState(payload);
			} else {
				mc.gui.setScreen(new GuildCoreScreen(payload));
			}
		} else if (mc.gui.screen() instanceof GuildCoreScreen screen) {
			screen.applyState(payload);
		}
	}

	private void applyState(GuildPayloads.GuildState next) {
		if (next == null) {
			return;
		}
		this.state = next;
		if (nameBox != null) {
			nameBox.setValue(next.name());
		}
		rebuildGuildWidgets();
	}

	@Override
	protected void init() {
		super.init();
		panelX = Math.max(0, (this.width - PANEL_W) / 2);
		panelY = Math.max(0, (this.height - PANEL_H) / 2);
		rebuildGuildWidgets();
	}

	private void rebuildGuildWidgets() {
		clearWidgets();
		if (state == null) {
			return;
		}
		Font font = this.font;
		nameBox = new EditBox(font, panelX + 10, panelY + 30, 218, 18, Component.translatable("screen.aozhe.guild.name_hint"));
		nameBox.setMaxLength(24);
		nameBox.setValue(state.name());
		addRenderableWidget(nameBox);
		addRenderableWidget(new SpellActionButton(panelX + 234, panelY + 30, 74, 18,
				Component.translatable("screen.aozhe.guild.save"),
				0xFFD59BFF, 0xFF6A3596, 0xEE2E1A4A, 0xEE4D2B78, 0xFFFFF0FF,
				() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("rename", nameBox.getValue()))));
		addRenderableWidget(new SpellActionButton(panelX + 10, panelY + 104, 170, 18,
				Component.translatable("screen.aozhe.guild.expand"),
				0xFFFFD86B, 0xFF8A651C, 0xEE3A2E14, 0xEE5A4720, 0xFFFFF2C8,
				() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("expand", ""))));
		addRenderableWidget(new SpellActionButton(panelX + 186, panelY + 104, 172, 18,
				Component.translatable("screen.aozhe.guild.anticheat",
						Component.translatable(state.antiCheat() ? "screen.aozhe.guild.on" : "screen.aozhe.guild.off")),
				0xFF35D8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF,
				() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("toggle_anticheat", ""))));
		List<String[]> members = parseEntries(state.members());
		int maxMembers = Math.min(6, members.size());
		for (int i = 0; i < maxMembers; i++) {
			String[] entry = members.get(i);
			if (isOwnerEntry(entry)) {
				continue;
			}
			final String uuid = entry[0];
			int rowY = panelY + 150 + i * 14;
			addRenderableWidget(new SpellActionButton(panelX + 302, rowY, 56, 12,
					Component.translatable("screen.aozhe.guild.kick"),
					0xFFFF8A8A, 0xFF7A2424, 0xEE3A1A1A, 0xEE5A2626, 0xFFFFE8E8,
					() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("kick", uuid))));
		}
		List<String[]> invites = parseEntries(state.invites());
		int maxInvites = Math.min(3, invites.size());
		for (int i = 0; i < maxInvites; i++) {
			final String uuid = invites.get(i)[0];
			int rowY = panelY + 248 + i * 14;
			addRenderableWidget(new SpellActionButton(panelX + 302, rowY, 56, 12,
					Component.translatable("screen.aozhe.guild.invite"),
					0xFF8C6CE0, 0xFF4A348A, 0xEE2A1F4D, 0xEE45357C, 0xFFE8E0FF,
					() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("invite", uuid))));
		}
		int footerY = Math.min(panelY + 298, Math.max(panelY + 104, this.height - 22));
		addRenderableWidget(new SpellActionButton(panelX + 10, footerY, 140, 18,
				Component.translatable("screen.aozhe.guild.core_template"),
				0xFFD59BFF, 0xFF6A3596, 0xEE2E1A4A, 0xEE4D2B78, 0xFFFFF0FF,
				() -> ClientPlayNetworking.send(new GuildPayloads.GuildAction("open_template", ""))));
		addRenderableWidget(new SpellActionButton(panelX + 244, footerY, 114, 18,
				Component.translatable("button.aozhe.close"),
				0xFF35D8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF, this::onClose));
	}

	private static boolean isOwnerEntry(String[] entry) {
		return entry.length > 2 && entry[2].equals("1");
	}

	/** 条目格式 "uuid|name" 或 "uuid|name|1"（1 表示会长）。 */
	private static List<String[]> parseEntries(List<String> raw) {
		List<String[]> list = new ArrayList<>();
		if (raw == null) {
			return list;
		}
		for (String s : raw) {
			int idx = s.indexOf('|');
			if (idx > 0) {
				String uuid = s.substring(0, idx);
				String rest = s.substring(idx + 1);
				boolean owner = rest.endsWith("|1");
				if (owner) {
					rest = rest.substring(0, rest.length() - 2);
				}
				list.add(new String[] { uuid, rest, owner ? "1" : "0" });
			}
		}
		return list;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Font font = this.minecraft.font;
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, panelX, panelY, PANEL_W, PANEL_H, P);
		graphics.text(font, this.title, panelX + 10, panelY + 8, P.title, true);
		if (state != null) {
			graphics.text(font, Component.translatable("screen.aozhe.guild.name_hint"), panelX + 10, panelY + 20, P.dimText, false);
			int side = state.halfSize() * 2;
			graphics.text(font, Component.translatable("screen.aozhe.guild.owner", state.ownerName(), state.members().size()),
					panelX + 10, panelY + 54, P.text, false);
			graphics.text(font, Component.translatable("screen.aozhe.guild.shield", fmt(state.shieldCurrent()), fmt(state.shieldMax())),
					panelX + 10, panelY + 66, state.shieldCurrent() > 0 ? P.text : P.bad, false);
			graphics.text(font, Component.translatable("screen.aozhe.guild.core", fmt(state.coreCurrent()), fmt(state.coreMax())),
					panelX + 10, panelY + 78, P.text, false);
			graphics.text(font, Component.translatable("screen.aozhe.guild.territory", side, side),
					panelX + 10, panelY + 90, P.dimText, false);
			graphics.text(font, Component.translatable("screen.aozhe.guild.expand_hint"), panelX + 10, panelY + 126, P.dimText, false);
			graphics.text(font, Component.translatable("screen.aozhe.guild.members"), panelX + 10, panelY + 138, P.gold, false);
			List<String[]> members = parseEntries(state.members());
			int shown = Math.min(6, members.size());
			for (int i = 0; i < shown; i++) {
				String[] e = members.get(i);
				int rowY = panelY + 150 + i * 14;
				graphics.fill(panelX + 10, rowY, panelX + 298, rowY + 12, P.rowBg);
				graphics.fill(panelX + 10, rowY, panelX + 12, rowY + 12, isOwnerEntry(e) ? P.gold : P.okBar);
				String name = font.plainSubstrByWidth(e[1], 230) + (isOwnerEntry(e) ? " ★" : "");
				graphics.text(font, name, panelX + 16, rowY + 2, P.text, false);
			}
			graphics.text(font, Component.translatable("screen.aozhe.guild.invites"), panelX + 10, panelY + 238, P.gold, false);
			List<String[]> invites = parseEntries(state.invites());
			if (invites.isEmpty()) {
				graphics.text(font, Component.translatable("screen.aozhe.guild.no_invites"), panelX + 14, panelY + 250, P.dimText, false);
			} else {
				int shownInv = Math.min(3, invites.size());
				for (int i = 0; i < shownInv; i++) {
					String[] e = invites.get(i);
					int rowY = panelY + 248 + i * 14;
					graphics.fill(panelX + 10, rowY, panelX + 298, rowY + 12, P.rowBg);
					graphics.fill(panelX + 10, rowY, panelX + 12, rowY + 12, P.okBar);
					graphics.text(font, font.plainSubstrByWidth(e[1], 240), panelX + 16, rowY + 2, P.text, false);
				}
			}
		}
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private static String fmt(double v) {
		return String.format(java.util.Locale.ROOT, "%,.0f", v);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
