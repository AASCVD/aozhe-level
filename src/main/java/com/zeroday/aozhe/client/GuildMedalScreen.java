package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheSyncData;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.network.GuildPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * xxx公会勋章界面：
 * - 消耗 120 点法力传送到公会核心旁；
 * - 向在线公会成员发起传送请求；
 * - 查看并接受/拒绝收到的团员传送请求（请求方传送到接受方身边）。
 */
public final class GuildMedalScreen extends Screen {
	private static final int PANEL_W = 388;
	private static final int PANEL_H = 294;
	private static final int MAX_MEMBER_ROWS = 5;
	private static final int MAX_INCOMING_ROWS = 3;
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;
	private GuildPayloads.GuildMedalState state;
	private int panelX;
	private int panelY;
	private int incomingTop;

	public GuildMedalScreen(GuildPayloads.GuildMedalState state) {
		super(Component.translatable("screen.aozhe.guild_medal.title", com.zeroday.aozhe.guild.GuildMedals.medalName(state.guildName())));
		this.state = state;
	}

	public static void receive(GuildPayloads.GuildMedalState payload) {
		Minecraft mc = Minecraft.getInstance();
		if (payload.open()) {
			if (mc.gui.screen() instanceof GuildMedalScreen screen) {
				screen.applyState(payload);
			} else {
				mc.gui.setScreen(new GuildMedalScreen(payload));
			}
		} else if (mc.gui.screen() instanceof GuildMedalScreen screen) {
			if (payload.guildId() == null || payload.guildId().isEmpty()) {
				screen.onClose();
			} else {
				screen.applyState(payload);
			}
		}
	}

	private void applyState(GuildPayloads.GuildMedalState next) {
		if (next == null) {
			return;
		}
		this.state = next;
		refreshWidgets();
	}

	@Override
	protected void init() {
		super.init();
		panelX = Math.max(0, (this.width - PANEL_W) / 2);
		panelY = Math.max(0, (this.height - PANEL_H) / 2);
		refreshWidgets();
	}

	private static List<String[]> parseEntries(List<String> raw) {
		List<String[]> list = new ArrayList<>();
		if (raw == null) {
			return list;
		}
		for (String s : raw) {
			int idx = s.indexOf('|');
			if (idx > 0) {
				list.add(new String[] {s.substring(0, idx), s.substring(idx + 1)});
			}
		}
		return list;
	}

	private void refreshWidgets() {
		clearWidgets();
		if (state == null) {
			return;
		}
		final String guildId = state.guildId();
		// 1) 传送到公会核心旁
		addRenderableWidget(new SpellActionButton(panelX + 12, panelY + 36, PANEL_W - 24, 20,
				Component.translatable("screen.aozhe.guild_medal.core_teleport", WandServiceFmt.fmt(com.zeroday.aozhe.guild.GuildMedals.CORE_TELEPORT_MANA_COST)),
				0xFF5FE8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF,
				() -> ClientPlayNetworking.send(new GuildPayloads.MedalAction(guildId, "core_teleport", ""))));
		// 2) 发起团员传送
		List<String[]> members = parseEntries(state.members());
		int shownMembers = Math.min(MAX_MEMBER_ROWS, members.size());
		int memberTop = panelY + 76;
		for (int i = 0; i < shownMembers; i++) {
			final String uuid = members.get(i)[0];
			int rowY = memberTop + i * 18;
			addRenderableWidget(new SpellActionButton(panelX + 286, rowY, 88, 15,
					Component.translatable("screen.aozhe.guild_medal.request"),
					0xFF8C6CE0, 0xFF4A348A, 0xEE2A1F4D, 0xEE45357C, 0xFFE8E0FF,
					() -> ClientPlayNetworking.send(new GuildPayloads.MedalAction(guildId, "request", uuid))));
		}
		// 3) 收到的传送请求：接受/拒绝
		incomingTop = memberTop + Math.max(1, shownMembers) * 18 + 8;
		List<String[]> incoming = parseEntries(state.incoming());
		int shownIncoming = Math.min(MAX_INCOMING_ROWS, incoming.size());
		int incomingRowsTop = incomingTop + 14;
		for (int i = 0; i < shownIncoming; i++) {
			final String fromUuid = incoming.get(i)[0];
			int rowY = incomingRowsTop + i * 18;
			addRenderableWidget(new SpellActionButton(panelX + 226, rowY, 72, 15,
					Component.translatable("screen.aozhe.guild_medal.accept"),
					0xFF6CE07A, 0xFF1F5A2C, 0xEE12321D, 0xEE1E4A2A, 0xFFD6FFD8,
					() -> ClientPlayNetworking.send(new GuildPayloads.MedalAction(guildId, "accept", fromUuid))));
			addRenderableWidget(new SpellActionButton(panelX + 302, rowY, 72, 15,
					Component.translatable("screen.aozhe.guild_medal.deny"),
					0xFFFF8A8A, 0xFF7A2424, 0xEE3A1A1A, 0xEE5A2626, 0xFFFFE8E8,
					() -> ClientPlayNetworking.send(new GuildPayloads.MedalAction(guildId, "deny", fromUuid))));
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Font font = this.minecraft.font;
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, panelX, panelY, PANEL_W, PANEL_H, P);
		Component screenTitle = state == null ? this.title : Component.translatable("screen.aozhe.guild_medal.title", com.zeroday.aozhe.guild.GuildMedals.medalName(state.guildName()));
		graphics.text(font, screenTitle, panelX + 12, panelY + 9, P.title, true);
		LocalPlayer player = this.minecraft.player;
		AozheSyncData sync = player == null ? AozheSyncData.EMPTY : AozheAttachments.synced(player);
		String manaText = WandServiceFmt.fmt(Math.max(0.0, sync.mana())) + " / " + WandServiceFmt.fmt(Math.max(0.0, sync.maxMana()));
		graphics.text(font, Component.translatable("screen.aozhe.guild_medal.mana", manaText), panelX + 12, panelY + 23, P.dimText, false);
		if (state == null) {
			super.extractRenderState(graphics, mouseX, mouseY, partialTick);
			return;
		}
		int memberTop = panelY + 76;
		graphics.text(font, Component.translatable("screen.aozhe.guild_medal.members"), panelX + 12, panelY + 63, P.gold, false);
		List<String[]> members = parseEntries(state.members());
		if (members.isEmpty()) {
			graphics.text(font, Component.translatable("screen.aozhe.guild_medal.no_members"), panelX + 16, memberTop + 3, P.dimText, false);
		} else {
			int shownMembers = Math.min(MAX_MEMBER_ROWS, members.size());
			for (int i = 0; i < shownMembers; i++) {
				int rowY = memberTop + i * 18;
				graphics.fill(panelX + 12, rowY, panelX + 280, rowY + 15, P.rowBg);
				graphics.fill(panelX + 12, rowY, panelX + 14, rowY + 15, P.okBar);
				graphics.text(font, font.plainSubstrByWidth(members.get(i)[1], 246), panelX + 18, rowY + 4, P.text, false);
			}
		}
		graphics.text(font, Component.translatable("screen.aozhe.guild_medal.incoming"), panelX + 12, incomingTop, P.gold, false);
		List<String[]> incoming = parseEntries(state.incoming());
		int incomingRowsTop = incomingTop + 14;
		if (incoming.isEmpty()) {
			graphics.text(font, Component.translatable("screen.aozhe.guild_medal.no_incoming"), panelX + 16, incomingRowsTop + 3, P.dimText, false);
		} else {
			int shownIncoming = Math.min(MAX_INCOMING_ROWS, incoming.size());
			for (int i = 0; i < shownIncoming; i++) {
				int rowY = incomingRowsTop + i * 18;
				graphics.fill(panelX + 12, rowY, panelX + 220, rowY + 15, P.rowBg);
				graphics.fill(panelX + 12, rowY, panelX + 14, rowY + 15, P.okBar);
				String text = Component.translatable("screen.aozhe.guild_medal.incoming_line", incoming.get(i)[1]).getString();
				graphics.text(font, font.plainSubstrByWidth(text, 190), panelX + 18, rowY + 4, P.text, false);
			}
			if (incoming.size() > MAX_INCOMING_ROWS) {
				graphics.text(font, Component.literal("+" + (incoming.size() - MAX_INCOMING_ROWS)), panelX + 18, incomingRowsTop + MAX_INCOMING_ROWS * 18 + 2, P.dimText, false);
			}
		}
		List<String[]> outgoing = parseEntries(state.outgoing());
		int outgoingY = panelY + PANEL_H - 25;
		if (outgoing.isEmpty()) {
			graphics.text(font, Component.translatable("screen.aozhe.guild_medal.no_outgoing"), panelX + 12, outgoingY, P.dimText, false);
		} else {
			StringBuilder names = new StringBuilder();
			for (String[] e : outgoing) {
				if (names.length() > 0) {
					names.append("、");
				}
				names.append(e[1]);
			}
			String line = Component.translatable("screen.aozhe.guild_medal.outgoing", names.toString()).getString();
			graphics.text(font, font.plainSubstrByWidth(line, PANEL_W - 24), panelX + 12, outgoingY, P.dimText, false);
		}
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}
}
