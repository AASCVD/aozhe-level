package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheSyncData;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.spell.BladeSpell;
import com.zeroday.aozhe.spell.LearnedSpell;
import com.zeroday.aozhe.spell.RejuvenationSpell;
import com.zeroday.aozhe.spell.Spell;
import com.zeroday.aozhe.spell.SpellCastManager;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.spell.ThunderSpell;
import com.zeroday.aozhe.spell.PaladinShieldSpell;
import com.zeroday.aozhe.spell.IceHammerSpell;
import com.zeroday.aozhe.spell.VineFieldSpell;
import com.zeroday.aozhe.spell.VineFieldManager;
import com.zeroday.aozhe.spell.ThornsSkinSpell;
import com.zeroday.aozhe.spell.ThornsSkinManager;
import com.zeroday.aozhe.spell.WindStepSpell;
import com.zeroday.aozhe.spell.WindStepManager;
import com.zeroday.aozhe.spell.FireOilSpell;
import com.zeroday.aozhe.spell.FireOilManager;
import com.zeroday.aozhe.spell.StoneWallSpell;
import com.zeroday.aozhe.spell.StoneWallManager;
import com.zeroday.aozhe.spell.PurifySpell;
import com.zeroday.aozhe.spell.ShockArrowSpell;
import com.zeroday.aozhe.spell.FrostTrapSpell;
import com.zeroday.aozhe.spell.ThunderSpearSpell;
import com.zeroday.aozhe.spell.MirrorReflectionSpell;
import com.zeroday.aozhe.spell.InsightEyeSpell;
import com.zeroday.aozhe.spell.FrostArmorSpell;
import com.zeroday.aozhe.spell.ShadowStepSpell;
import com.zeroday.aozhe.spell.TauntBannerSpell;
import com.zeroday.aozhe.spell.FallingIceSpell;
import com.zeroday.aozhe.spell.FlashTrapSpell;
import com.zeroday.aozhe.spell.HolyCannonSpell;
import com.zeroday.aozhe.spell.HolyBlessingSpell;
import com.zeroday.aozhe.spell.NatureBurstSpell;
import com.zeroday.aozhe.spell.ArcaneFlightSpell;
import com.zeroday.aozhe.spell.ArcaneOrbSpell;
import com.zeroday.aozhe.spell.UtilitySpells;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandSpecialAttr;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * G 键法术界面：紧凑暗蓝玻璃面板（最多显示 4 行，更多法术用滚轮翻页）、像素法术图标、
 * 每行右侧“施放”（不吃法术槽加成）与“装入槽 N”（写入法杖当前槽）按钮。
 * 注意：Screen.extractRenderState 负责渲染子控件，所以本类先画面板/卡片，最后再调用 super 让按钮显示在最上层。
 */
public final class WandSpellScreen extends Screen {
	private static final int HEADER_H = 46;
	private static final int ROW_H = 46;
	private static final int ROW_GAP = 4;
	private static final int FOOTER_H = 18;
	private static final int MAX_VISIBLE = 4;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int scroll;
	private int visibleRows = 1;
	private int totalSpells;
	private List<Spell> spells = new ArrayList<>();

	public WandSpellScreen() {
		super(Component.translatable("screen.aozhe.wand_spells"));
	}

	private record SpellStyle(int accent, int accentDark, int nameColor, int iconKind,
			String tagKey, String statsKey, String descKey) {
	}

	private static SpellStyle styleFor(Identifier id) {
		if (com.zeroday.aozhe.spell.NatureDomainSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFFD86A, 0xFF5A4218, 0xFFF2FFE8, SpellIcons.kindOf(id.toString()),
					"spell.aozhe.nature_domain.tag", "spell.aozhe.nature_domain.stats", "spell.aozhe.nature_domain.desc");
		}
		com.zeroday.aozhe.spell.NatureAttackSpells.NatureAttackSpell nature =
				com.zeroday.aozhe.spell.NatureAttackSpells.byId(id);
		if (nature != null) {
			int accent = switch (nature.maxQuality()) {
				case COMMON -> 0xFF9BE88A;
				case RARE -> 0xFF6FD8C8;
				case EPIC -> 0xFFE6C06A;
				default -> 0xFFB8F0A0;
			};
			return new SpellStyle(accent, darken(accent), 0xFFE8FFE0, SpellIcons.kindOf(id.toString()),
					"spell." + id.getNamespace() + "." + id.getPath() + ".tag",
					"spell." + id.getNamespace() + "." + id.getPath() + ".stats",
					"spell." + id.getNamespace() + "." + id.getPath() + ".desc");
		}
		if (RejuvenationSpell.ID.equals(id)) {
			return new SpellStyle(0xFF3FD68F, 0xFF14523F, 0xFF8FF5C0, 1,
					"spell.aozhe.rejuvenation.tag", "spell.aozhe.rejuvenation.stats", "spell.aozhe.rejuvenation.desc");
		}
		if (BladeSpell.ID.equals(id)) {
			return new SpellStyle(0xFF4FC4E8, 0xFF174A66, 0xFF9FDCFF, 2,
					"spell.aozhe.blade.tag", "spell.aozhe.blade.stats", "spell.aozhe.blade.desc");
		}
		if (ThunderSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFFD86B, 0xFF8A651C, 0xFFFFE8B0, 3,
					"spell.aozhe.thunder.tag", "spell.aozhe.thunder.stats", "spell.aozhe.thunder.desc");
		}
		if (PaladinShieldSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFFE37A, 0xFF8A651C, 0xFFFFF2C8, 4,
					"spell.aozhe.paladin_shield.tag", "spell.aozhe.paladin_shield.stats", "spell.aozhe.paladin_shield.desc");
		}
		if (IceHammerSpell.ID.equals(id)) {
			return new SpellStyle(0xFF9FE8FF, 0xFF2A5A78, 0xFFD6F6FF, 6,
					"spell.aozhe.ice_hammer.tag", "spell.aozhe.ice_hammer.stats", "spell.aozhe.ice_hammer.desc");
		}
		if (VineFieldSpell.ID.equals(id)) {
			return new SpellStyle(0xFF6CE07A, 0xFF1F5A2C, 0xFFBFFFC4, 7,
					"spell.aozhe.vines.tag", "spell.aozhe.vines.stats", "spell.aozhe.vines.desc");
		}
		if (ThornsSkinSpell.ID.equals(id)) {
			return new SpellStyle(0xFF8FE06A, 0xFF3A5A22, 0xFFD6FFC4, 8,
					"spell.aozhe.thorns_skin.tag", "spell.aozhe.thorns_skin.stats", "spell.aozhe.thorns_skin.desc");
		}
		if (WindStepSpell.ID.equals(id)) {
			return new SpellStyle(0xFF8FE8FF, 0xFF24607A, 0xFFD6F8FF, 9,
					"spell.aozhe.wind_step.tag", "spell.aozhe.wind_step.stats", "spell.aozhe.wind_step.desc");
		}
		if (FireOilSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFF9F4A, 0xFF7A3A14, 0xFFFFE0B8, 10,
					"spell.aozhe.fire_oil.tag", "spell.aozhe.fire_oil.stats", "spell.aozhe.fire_oil.desc");
		}
		if (StoneWallSpell.ID.equals(id)) {
			return new SpellStyle(0xFFB8C4CC, 0xFF4A5A66, 0xFFE8F2F8, 11,
					"spell.aozhe.stone_wall.tag", "spell.aozhe.stone_wall.stats", "spell.aozhe.stone_wall.desc");
		}
		if (PurifySpell.ID.equals(id)) {
			return new SpellStyle(0xFF7FE8E0, 0xFF1F5A66, 0xFFE0FFFA, 12,
					"spell.aozhe.purify.tag", "spell.aozhe.purify.stats", "spell.aozhe.purify.desc");
		}
		if (ShockArrowSpell.ID.equals(id)) {
			return new SpellStyle(0xFF8FE8FF, 0xFF245A7A, 0xFFE8FAFF, 13,
					"spell.aozhe.shock_arrow.tag", "spell.aozhe.shock_arrow.stats", "spell.aozhe.shock_arrow.desc");
		}
		if (FrostTrapSpell.ID.equals(id)) {
			return new SpellStyle(0xFF9FE0FF, 0xFF245A7A, 0xFFE8F8FF, 14,
					"spell.aozhe.frost_trap.tag", "spell.aozhe.frost_trap.stats", "spell.aozhe.frost_trap.desc");
		}
		if (ThunderSpearSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFFD86B, 0xFF7A5A1C, 0xFFE8FAFF, 15,
					"spell.aozhe.thunder_spear.tag", "spell.aozhe.thunder_spear.stats", "spell.aozhe.thunder_spear.desc");
		}
		if (MirrorReflectionSpell.ID.equals(id)) {
			return new SpellStyle(0xFFBFE8FF, 0xFF3A5A7A, 0xFFF0FAFF, 16,
					"spell.aozhe.mirror_reflection.tag", "spell.aozhe.mirror_reflection.stats", "spell.aozhe.mirror_reflection.desc");
		}
		if (InsightEyeSpell.ID.equals(id)) {
			return new SpellStyle(0xFF8FE0FF, 0xFF245A7A, 0xFFE8FAFF, 17,
					"spell.aozhe.insight_eye.tag", "spell.aozhe.insight_eye.stats", "spell.aozhe.insight_eye.desc");
		}
		if (FrostArmorSpell.ID.equals(id)) {
			return new SpellStyle(0xFF9FD8FF, 0xFF2A5A82, 0xFFE8F8FF, 18,
					"spell.aozhe.frost_armor.tag", "spell.aozhe.frost_armor.stats", "spell.aozhe.frost_armor.desc");
		}
		if (ShadowStepSpell.ID.equals(id)) {
			return new SpellStyle(0xFFB48CFF, 0xFF3A2466, 0xFFF0E6FF, 19,
					"spell.aozhe.shadow_step.tag", "spell.aozhe.shadow_step.stats", "spell.aozhe.shadow_step.desc");
		}
		if (TauntBannerSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFF7A6B, 0xFF7A241C, 0xFFFFE0D6, 20,
					"spell.aozhe.taunt_banner.tag", "spell.aozhe.taunt_banner.stats", "spell.aozhe.taunt_banner.desc");
		}
		if (FallingIceSpell.ID.equals(id)) {
			return new SpellStyle(0xFF9FE8FF, 0xFF245A82, 0xFFE8FAFF, 21,
					"spell.aozhe.falling_ice.tag", "spell.aozhe.falling_ice.stats", "spell.aozhe.falling_ice.desc");
		}
		if (FlashTrapSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFFF2B0, 0xFF8A7A2A, 0xFFFFFBE0, 22,
					"spell.aozhe.flash_trap.tag", "spell.aozhe.flash_trap.stats", "spell.aozhe.flash_trap.desc");
		}
		if (HolyCannonSpell.ID.equals(id)) {
			return new SpellStyle(0xFFFFD86B, 0xFF8A5A14, 0xFFFFF2C8, 23,
					"spell.aozhe.holy_cannon.tag", "spell.aozhe.holy_cannon.stats", "spell.aozhe.holy_cannon.desc");
		}
		if (HolyBlessingSpell.ID.equals(id)) {
			return new SpellStyle(0xFFB8F5C8, 0xFF2A6A42, 0xFFE8FFEE, 24,
					"spell.aozhe.holy_blessing.tag", "spell.aozhe.holy_blessing.stats", "spell.aozhe.holy_blessing.desc");
		}
		if (NatureBurstSpell.ID.equals(id)) {
			return new SpellStyle(0xFF5FE88A, 0xFF1F5A2C, 0xFFBFFFC4, 25,
					"spell.aozhe.nature_burst.tag", "spell.aozhe.nature_burst.stats", "spell.aozhe.nature_burst.desc");
		}
		if (ArcaneFlightSpell.ID.equals(id)) {
			return new SpellStyle(0xFFAFCBFF, 0xFF3B3A8F, 0xFFEAF4FF, 26,
					"spell.aozhe.arcane_flight.tag", "spell.aozhe.arcane_flight.stats", "spell.aozhe.arcane_flight.desc");
		}
		if (UtilitySpells.FEATHER_FALL_ID.equals(id)) {
			return new SpellStyle(0xFFB8F2FF, 0xFF2A5C7A, 0xFFE8FBFF, 27,
					"spell.aozhe.feather_fall.tag", "spell.aozhe.feather_fall.stats", "spell.aozhe.feather_fall.desc");
		}
		if (UtilitySpells.WATER_STRIDE_ID.equals(id)) {
			return new SpellStyle(0xFF8EE0FF, 0xFF1E4A8A, 0xFFE0F6FF, 28,
					"spell.aozhe.water_stride.tag", "spell.aozhe.water_stride.stats", "spell.aozhe.water_stride.desc");
		}
		if (UtilitySpells.CRAFTSMAN_BLESSING_ID.equals(id)) {
			return new SpellStyle(0xFFFFD27F, 0xFF7A4A16, 0xFFFFF1D6, 29,
					"spell.aozhe.craftsman_blessing.tag", "spell.aozhe.craftsman_blessing.stats", "spell.aozhe.craftsman_blessing.desc");
		}
		if (UtilitySpells.MENDING_RAIN_ID.equals(id)) {
			return new SpellStyle(0xFF9BFFC0, 0xFF1F5A3A, 0xFFE4FFEE, 30,
					"spell.aozhe.mending_rain.tag", "spell.aozhe.mending_rain.stats", "spell.aozhe.mending_rain.desc");
		}
		if (UtilitySpells.ORE_SENSE_ID.equals(id)) {
			return new SpellStyle(0xFFFFE08A, 0xFF5A4416, 0xFFFFF6D8, 31,
					"spell.aozhe.ore_sense.tag", "spell.aozhe.ore_sense.stats", "spell.aozhe.ore_sense.desc");
		}
		if (UtilitySpells.ARCANE_SIGHT_ID.equals(id)) {
			return new SpellStyle(0xFFD0AFFF, 0xFF3A2060, 0xFFF2E6FF, 32,
					"spell.aozhe.arcane_sight.tag", "spell.aozhe.arcane_sight.stats", "spell.aozhe.arcane_sight.desc");
		}
		if (ArcaneOrbSpell.ID.equals(id)) {
			return new SpellStyle(0xFFC58BFF, 0xFF3A1C6A, 0xFFF3E8FF, 33,
					"spell.aozhe.arcane_orb.tag", "spell.aozhe.arcane_orb.stats", "spell.aozhe.arcane_orb.desc");
		}
		return new SpellStyle(0xFF9A8CFF, 0xFF3A2F66, 0xFFD6CEFF, 5,
				"spell.aozhe.custom.tag", "spell.aozhe.custom.stats", "spell.aozhe.custom.desc");
	}

	/** 只列出已学习的法术；未学习的法术不显示。 */
	private List<Spell> learnedSpells() {
		LocalPlayer player = this.minecraft == null ? null : this.minecraft.player;
		AozheSyncData sync = player == null ? AozheSyncData.EMPTY : AozheAttachments.synced(player);
		List<Spell> list = new ArrayList<>();
		if (player == null) {
			return list;
		}
		for (Spell spell : SpellRegistry.all()) {
			if (sync.learnedSpells().containsKey(spell.id().toString())) {
				list.add(spell);
			}
		}
		return list;
	}

	@Override
	protected void init() {
		spells = learnedSpells();
		totalSpells = spells.size();
		// 按当前 GUI 高度动态决定可见行数：默认小窗（逻辑高度约 240）也能完整显示所有按钮，不再把底部行挤出屏幕。
		int maxRowsByHeight = Math.max(1, (this.height - 12 - HEADER_H - 6 - FOOTER_H + ROW_GAP) / (ROW_H + ROW_GAP));
		visibleRows = Math.max(1, Math.min(Math.min(MAX_VISIBLE, Math.max(1, totalSpells)), maxRowsByHeight));
		scroll = Math.max(0, Math.min(scroll, maxScroll()));
		panelW = Math.min(380, Math.max(200, this.width - 16));
		panelH = HEADER_H + visibleRows * ROW_H + (visibleRows - 1) * ROW_GAP + 6 + FOOTER_H;
		panelX = Math.max(4, (this.width - panelW) / 2);
		panelY = Math.max(4, Math.min((this.height - panelH) / 2, Math.max(4, this.height - panelH - 4)));
		rebuildButtons();
	}

	private int maxScroll() {
		return Math.max(0, totalSpells - visibleRows);
	}

	private void rebuildButtons() {
		clearWidgets();
		int cardX = panelX + 8;
		int cardW = panelW - 22;
		int btnW = 58;
		int btnH = 16;
		int btnX = cardX + cardW - btnW - 6;
		for (int row = 0; row < visibleRows; row++) {
			int index = scroll + row;
			if (index >= spells.size()) {
				break;
			}
			Spell spell = spells.get(index);
			int rowY = panelY + HEADER_H + row * (ROW_H + ROW_GAP);
			addRenderableWidget(new SpellActionButton(btnX, rowY + (ROW_H - btnH) / 2, btnW, btnH,
					Component.translatable("button.aozhe.install.short", WandClientState.selectedSlot + 1),
					0xFF8C6CE0, 0xFF4A348A, 0xEE2A1F4D, 0xEE45357C, 0xFFE8E0FF, () -> {
						ClientPlayNetworking.send(new WandPayloads.InstallSpell(spell.id()));
					}));
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int max = maxScroll();
		if (max > 0 && scrollY != 0.0) {
			// 一次滚轮直接翻一整页，避免多法术时逐行滚动过慢
			int step = Math.max(1, visibleRows);
			int next = Math.max(0, Math.min(max, scroll + (scrollY < 0.0 ? step : -step)));
			if (next != scroll) {
				scroll = next;
				rebuildButtons();
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Font font = this.minecraft.font;
		graphics.fill(0, 0, this.width, this.height, 0x66050A12);

		// 面板阴影与底板
		graphics.fill(panelX + 4, panelY + 4, panelX + panelW + 4, panelY + panelH + 4, 0x55000000);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF20B111E);
		graphics.fillGradient(panelX + 1, panelY + 3, panelX + panelW - 1, panelY + 34, 0x331B4A63, 0x001B4A63);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + 1, 0xFF2B6D8E);
		graphics.fill(panelX, panelY + 1, panelX + panelW, panelY + 3, 0xFF35D8FF);
		graphics.fill(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, 0xFF123246);
		graphics.fill(panelX, panelY, panelX + 1, panelY + panelH, 0xFF1A4F6B);
		graphics.fill(panelX + panelW - 1, panelY, panelX + panelW, panelY + panelH, 0xFF1A4F6B);
		graphics.fill(panelX, panelY, panelX + 2, panelY + 2, 0xFFFFD86B);
		graphics.fill(panelX + panelW - 2, panelY, panelX + panelW, panelY + 2, 0xFFFFD86B);
		graphics.fill(panelX, panelY + panelH - 2, panelX + 2, panelY + panelH, 0xFFB08A2A);
		graphics.fill(panelX + panelW - 2, panelY + panelH - 2, panelX + panelW, panelY + panelH, 0xFFB08A2A);

		// 头部
		graphics.text(font, this.title, panelX + 10, panelY + 8, 0xFFE8FBFF, true);
		graphics.text(font, Component.translatable("screen.aozhe.wand_hint"),
				panelX + 10, panelY + 21, 0xFF8FD8F0, false);
		int maxScroll = maxScroll();
		if (maxScroll > 0) {
			Component page = Component.translatable("screen.aozhe.wand_page", scroll + 1, maxScroll + 1);
			graphics.text(font, page, panelX + panelW - 10 - font.width(page), panelY + 8, 0xFF7FA8BD, false);
		}
		int dividerY = panelY + HEADER_H - 3;
		graphics.fill(panelX + 8, dividerY, panelX + panelW - 8, dividerY + 1, 0xFF1B435C);
		graphics.fill(panelX + 8, dividerY, panelX + 8 + Math.min(64, panelW / 5), dividerY + 1, 0xFF35D8FF);

		// 已学法術卡片（仅当前页；未学习法术隐藏）
		if (spells.isEmpty()) {
			Component empty = Component.translatable("screen.aozhe.wand_empty");
			graphics.centeredText(font, empty, panelX + panelW / 2,
					panelY + HEADER_H + (visibleRows * ROW_H) / 2 - 4, 0xFF8FD8F0);
		} else {
			for (int row = 0; row < visibleRows; row++) {
				int index = scroll + row;
				if (index >= spells.size()) {
					break;
				}
				int rowY = panelY + HEADER_H + row * (ROW_H + ROW_GAP);
				drawCard(graphics, font, spells.get(index), styleFor(spells.get(index).id()), rowY, mouseX, mouseY);
			}
		}

		// 滚动条
		if (maxScroll > 0) {
			int trackX = panelX + panelW - 7;
			int trackY = panelY + HEADER_H + 2;
			int trackH = visibleRows * ROW_H + (visibleRows - 1) * ROW_GAP - 4;
			int thumbH = Math.max(16, trackH * visibleRows / Math.max(1, totalSpells));
			int thumbY = trackY + (trackH - thumbH) * scroll / maxScroll;
			graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, 0xFF142A3A);
			graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFF35D8FF);
		}

		// 底部说明
		int footerY = panelY + panelH - FOOTER_H + 4;
		graphics.fill(panelX + 8, footerY - 3, panelX + panelW - 8, footerY - 2, 0xFF13303F);
		graphics.text(font, Component.translatable("screen.aozhe.wand_footer_bonus"), panelX + 10, footerY, 0xFF6F93A8, false);
		Component close = Component.translatable("screen.aozhe.wand_footer_close");
		graphics.text(font, close, panelX + panelW - 10 - font.width(close), footerY, 0xFF6F93A8, false);

		// 子控件（装入槽按钮在最上层）
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void drawCard(GuiGraphicsExtractor graphics, Font font, Spell spell, SpellStyle style, int y, int mouseX, int mouseY) {
		int x = panelX + 8;
		int w = panelW - 22;
		int btnW = 58;
		int btnX = x + w - btnW - 6;
		int textX = x + 4 + 34 + 6;
		int textW = Math.max(80, btnX - 8 - textX);
		boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + ROW_H;
		graphics.fill(x, y, x + w, y + ROW_H, hovered ? 0xF2152438 : 0xCC0E1828);
		if (hovered) {
			graphics.fillGradient(x + 1, y + 1, x + w - 1, y + ROW_H - 1, 0x221B7A96, 0x001B7A96);
		}
		graphics.fill(x, y, x + w, y + 1, hovered ? 0xFF4AC8EA : 0xFF234B63);
		graphics.fill(x, y + ROW_H - 1, x + w, y + ROW_H, 0xFF123246);
		graphics.fill(x, y, x + 1, y + ROW_H, 0xFF1A4F6B);
		graphics.fill(x + w - 1, y, x + w, y + ROW_H, 0xFF1A4F6B);
		graphics.fill(x, y, x + 3, y + ROW_H, style.accent());

		// 图标框 34×34 + 32×32 图标（16×16 像素图 2× 放大）
		int frameX = x + 4;
		int frameY = y + (ROW_H - 34) / 2;
		graphics.fill(frameX, frameY, frameX + 34, frameY + 34, 0xF208101C);
		graphics.fillGradient(frameX + 1, frameY + 1, frameX + 33, frameY + 16, 0x33204055, 0x00204055);
		graphics.fill(frameX, frameY, frameX + 34, frameY + 1, style.accentDark());
		graphics.fill(frameX, frameY + 33, frameX + 34, frameY + 34, style.accentDark());
		graphics.fill(frameX, frameY, frameX + 1, frameY + 34, style.accentDark());
		graphics.fill(frameX + 33, frameY, frameX + 34, frameY + 34, style.accentDark());
		SpellIcons.drawFor(spell.id().toString(), graphics, style.iconKind(), frameX + 1, frameY + 1, 2);
		int textY = y + 3;
		Component name = SpellRegistry.displayName(spell.id());
		String tagText = Component.translatable(style.tagKey()).getString();
		graphics.text(font, name.getString(), textX, textY, style.nameColor(), true);
		int tagX = textX + font.width(name.getString()) + 6;
		graphics.text(font, tagText, tagX, textY, 0xFF7FA8BD, false);

		LocalPlayer player = this.minecraft.player;
		AozheSyncData sync = player == null ? AozheSyncData.EMPTY : AozheAttachments.synced(player);
		LearnedSpell learned = sync.learnedSpells().get(spell.id().toString());
		boolean hasLearned = learned != null;
		int effectiveSpellLevel = hasLearned ? Math.max(1, Math.min(learned.level(), Math.max(1, sync.level()))) : 1;
		String levelBadge;
		int levelColor;
		if (hasLearned) {
			levelBadge = Component.translatable("screen.aozhe.spell_level", effectiveSpellLevel,
					Component.translatable(learned.qualityEnum().translationKey())).getString();
			levelColor = 0xFFFFD86B;
		} else {
			levelBadge = Component.translatable("screen.aozhe.spell_unlearned").getString();
			levelColor = 0xFFFF8A8A;
		}
		int badgeX = tagX + font.width(tagText) + 6;
		if (badgeX + font.width(levelBadge) > textX + textW) {
			badgeX = Math.max(tagX + font.width(tagText) + 4, textX + textW - font.width(levelBadge));
		}
		graphics.text(font, levelBadge, badgeX, textY, levelColor, true);

		ItemStack held = player == null ? ItemStack.EMPTY : player.getMainHandItem();
		WandData wandData = held.getItem() instanceof WandItem ? WandComponents.getOrDefault(held) : null;
		int wandLevel = wandData != null ? wandData.level() : 1;
		double spellPower = wandData != null ? SpellCastManager.totalSpellPower(wandData) : 0.0;
		long chantTicks = wandData != null ? SpellCastManager.requiredChantTicks(spell, wandData, false) : Math.max(1L, Math.round(spell.baseChantTicks()));
		double manaCost = wandData != null ? clientManaCost(spell, wandData, sync) : baseManaCost(spell, sync);
		long cooldownTicks = wandData != null ? clientCooldownTicks(spell, wandData) : Math.max(1L, Math.round(spell.baseCooldownTicks()));
		String statsText = spell.instantCast() && spell.baseManaCost() <= 0.0 && spell.manaCostPercentOfMax() <= 0.0
				? Component.translatable(style.statsKey()).getString()
				: Component.translatable("screen.aozhe.spell_stats_dynamic",
						WandServiceFmt.fmt(chantTicks / 20.0), WandServiceFmt.fmt(manaCost),
						WandServiceFmt.fmt(cooldownTicks / 20.0)).getString();
		graphics.text(font, font.plainSubstrByWidth(statsText, textW), textX, textY + 11, 0xFFBDEFFF, false);

		// 品质 × (1 + 法术等级×2% + 法杖等级×5%)，与服务器 SpecialAttrEngine / 法术公式一致
		double learnedMult = hasLearned ? learned.withLevel(effectiveSpellLevel).combinedPowerWithWand(wandLevel) : 1.0;
		double flatSpellBonus = Math.max(0, sync.attributePoints().getOrDefault("spell_damage", 0)) * 1.0;
		double damageMult = learnedMult;
		Component effectLine;
		int effectColor = 0xFF9FB8C8;
		if (!hasLearned) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_locked");
			effectColor = 0xFFFF8A8A;
		} else if (RejuvenationSpell.ID.equals(spell.id())) {
			double healBonus = wandData != null ? wandData.special(WandSpecialAttr.HEAL) : 0.0;
			double increase = wandData != null ? wandData.special(WandSpecialAttr.HEAL_INCREASE) : 0.0;
			double durationExtend = wandData != null ? wandData.special(WandSpecialAttr.DURATION_EXTEND) : 0.0;
			double basePercent = 0.20;
			double healFraction = basePercent * (1.0 + (spellPower + healBonus) / 100.0) * learnedMult
					* (1.0 + Math.max(0.0, Math.min(100.0, increase)) / 100.0);
			double percent = Math.min(0.70, healFraction) * 100.0;
			double resistanceSeconds = 10.0 * (1.0 + Math.max(0.0, Math.min(100.0, durationExtend)) / 100.0);
			effectLine = Component.translatable("screen.aozhe.spell_effect_rejuv",
					WandServiceFmt.fmt(percent), WandServiceFmt.fmt(resistanceSeconds), WandServiceFmt.fmt(learnedMult));
		} else if (ThunderSpell.ID.equals(spell.id())) {
			double total = Math.min(ThunderSpell.DAMAGE_CAP, 35.0 * (1.0 + spellPower / 100.0) * damageMult + flatSpellBonus);
			effectLine = Component.translatable("screen.aozhe.spell_effect_thunder",
					WandServiceFmt.fmt(total), WandServiceFmt.fmt(damageMult));
		} else if (PaladinShieldSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_paladin");
			effectColor = 0xFFFFE8B0;
		} else if (IceHammerSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_ice_hammer");
			effectColor = 0xFFBFEFFF;
		} else if (VineFieldSpell.ID.equals(spell.id())) {
			int lv = effectiveSpellLevel;
			double slowPct = Math.min(VineFieldManager.MAX_SLOW_PERCENT,
					VineFieldManager.BASE_SLOW_PERCENT + Math.max(0, lv - 1) * VineFieldManager.SLOW_PERCENT_PER_LEVEL
							+ Math.max(0, wandLevel - 1) * 0.5);
			double perTick = Math.min(VineFieldManager.PER_TICK_DAMAGE_CAP, 1.0
					* (1.0 + spellPower / 100.0) * damageMult + flatSpellBonus);
			effectLine = Component.translatable("screen.aozhe.spell_effect_vines",
					WandServiceFmt.fmt(slowPct), WandServiceFmt.fmt(perTick));
			effectColor = 0xFFBFFFC4;
		} else if (ThornsSkinSpell.ID.equals(spell.id())) {
			int lv = effectiveSpellLevel;
			double reflectPct = Math.min(ThornsSkinManager.MAX_REFLECT_PERCENT,
					ThornsSkinManager.BASE_REFLECT_PERCENT + Math.max(0, lv - 1) * ThornsSkinManager.REFLECT_PERCENT_PER_LEVEL
							+ Math.max(0, wandLevel - 1) * 0.25);
			effectLine = Component.translatable("screen.aozhe.spell_effect_thorns", WandServiceFmt.fmt(reflectPct));
			effectColor = 0xFFD6FFC4;
		} else if (WindStepSpell.ID.equals(spell.id())) {
			int lv = effectiveSpellLevel;
			double speedPct = Math.min(WindStepManager.MAX_SPEED_PERCENT,
					WindStepManager.BASE_SPEED_PERCENT + Math.max(0, lv - 1) * WindStepManager.SPEED_PERCENT_PER_LEVEL
							+ Math.max(0, wandLevel - 1) * 0.5);
			effectLine = Component.translatable("screen.aozhe.spell_effect_wind_step", WandServiceFmt.fmt(speedPct));
			effectColor = 0xFFD6F8FF;
		} else if (FireOilSpell.ID.equals(spell.id())) {
			double perTick = Math.min(FireOilManager.PER_TICK_DAMAGE_CAP, 3.0
					* (1.0 + spellPower / 100.0) * damageMult + flatSpellBonus);
			effectLine = Component.translatable("screen.aozhe.spell_effect_fire_oil", WandServiceFmt.fmt(perTick));
			effectColor = 0xFFFFE0B8;
		} else if (StoneWallSpell.ID.equals(spell.id())) {
			double powerFactor = hasLearned ? learned.withLevel(effectiveSpellLevel).combinedPowerWithWand(wandLevel) : 1.0;
			int durationTicks = (int) Math.round(Math.max(20.0,
					Math.min((double) StoneWallManager.MAX_DURATION_TICKS, StoneWallManager.BASE_DURATION_TICKS * powerFactor)));
			effectLine = Component.translatable("screen.aozhe.spell_effect_stone_wall",
					StoneWallManager.WALL_COUNT, WandServiceFmt.fmt(durationTicks / 20.0));
			effectColor = 0xFFE8F2F8;
		} else if (PurifySpell.ID.equals(spell.id())) {
			double powerFactor = hasLearned ? learned.withLevel(effectiveSpellLevel).combinedPowerWithWand(wandLevel) : 1.0;
			double healPercent = Math.min(PurifySpell.MAX_HEAL_PERCENT, PurifySpell.BASE_HEAL_PERCENT * powerFactor);
			int clearCount = powerFactor >= PurifySpell.EXTRA_CLEAR_FACTOR ? PurifySpell.MAX_CLEAR : PurifySpell.BASE_CLEAR;
			effectLine = Component.translatable("screen.aozhe.spell_effect_purify",
					clearCount, WandServiceFmt.fmt(healPercent));
			effectColor = 0xFFE0FFFA;
		} else if (ShockArrowSpell.ID.equals(spell.id())) {
			double damage = Math.min(ShockArrowSpell.DAMAGE_CAP, ShockArrowSpell.BASE_DAMAGE
					* (1.0 + spellPower / 100.0) * damageMult + flatSpellBonus);
			effectLine = Component.translatable("screen.aozhe.spell_effect_shock_arrow",
					WandServiceFmt.fmt(damage), WandServiceFmt.fmt(ShockArrowSpell.KNOCKBACK_BLOCKS));
			effectColor = 0xFFE8FAFF;
		} else if (FrostTrapSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_frost_trap");
			effectColor = 0xFFE8F8FF;
		} else if (ThunderSpearSpell.ID.equals(spell.id())) {
			double power = 1.0 + spellPower / 100.0;
			double spearDamage = ThunderSpearSpell.BASE_SPEAR_DAMAGE * power * damageMult + flatSpellBonus;
			double chainDamage = ThunderSpearSpell.BASE_CHAIN_DAMAGE * power * damageMult + flatSpellBonus;
			effectLine = Component.translatable("screen.aozhe.spell_effect_thunder_spear",
					WandServiceFmt.fmt(spearDamage), WandServiceFmt.fmt(chainDamage));
			effectColor = 0xFFE8FAFF;
		} else if (MirrorReflectionSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_mirror_reflection");
			effectColor = 0xFFF0FAFF;
		} else if (InsightEyeSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_insight_eye");
			effectColor = 0xFFE8FAFF;
		} else if (FrostArmorSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_frost_armor");
			effectColor = 0xFFE8F8FF;
		} else if (ShadowStepSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_shadow_step");
			effectColor = 0xFFF0E6FF;
		} else if (TauntBannerSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_taunt_banner");
			effectColor = 0xFFFFE0D6;
		} else if (FallingIceSpell.ID.equals(spell.id())) {
			double flat = Math.min(FallingIceSpell.FLAT_CAP, FallingIceSpell.BASE_FLAT_DAMAGE * damageMult + flatSpellBonus);
			double percent = Math.min(FallingIceSpell.PERCENT_CAP, FallingIceSpell.BASE_PERCENT_DAMAGE * damageMult) * 100.0;
			effectLine = Component.translatable("screen.aozhe.spell_effect_falling_ice",
					WandServiceFmt.fmt(flat), WandServiceFmt.fmt(percent));
			effectColor = 0xFFE8FAFF;
		} else if (BladeSpell.ID.equals(spell.id())) {
			double bladeBonus = wandData != null ? wandData.special(WandSpecialAttr.BLADE) : 0.0;
			double damage = Math.min(1.5E10, 15.0 * (1.0 + (spellPower + bladeBonus) / 100.0) * damageMult + flatSpellBonus);
			effectLine = Component.translatable("screen.aozhe.spell_effect_blade",
					WandServiceFmt.fmt(damage), WandServiceFmt.fmt(damageMult));
		} else if (FlashTrapSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_flash_trap");
			effectColor = 0xFFFFF2B0;
		} else if (HolyBlessingSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_holy_blessing");
			effectColor = 0xFFD6FFE0;
		} else if (NatureBurstSpell.ID.equals(spell.id())) {
			double burstDamage = Math.min(NatureBurstSpell.DAMAGE_CAP, NatureBurstSpell.BASE_DAMAGE
					* (1.0 + spellPower / 100.0) * damageMult + flatSpellBonus);
			effectLine = Component.translatable("screen.aozhe.spell_effect_nature_burst",
					WandServiceFmt.fmt(burstDamage), WandServiceFmt.fmt(damageMult));
			effectColor = 0xFFBFFFC4;
		} else if (ArcaneFlightSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_arcane_flight");
			effectColor = 0xFFBFD8FF;
		} else if (UtilitySpells.FEATHER_FALL_ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_feather_fall");
			effectColor = 0xFFB8F2FF;
		} else if (UtilitySpells.WATER_STRIDE_ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_water_stride");
			effectColor = 0xFF8EE0FF;
		} else if (UtilitySpells.CRAFTSMAN_BLESSING_ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_craftsman_blessing");
			effectColor = 0xFFFFD27F;
		} else if (UtilitySpells.MENDING_RAIN_ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_mending_rain");
			effectColor = 0xFF9BFFC0;
		} else if (UtilitySpells.ORE_SENSE_ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_ore_sense");
			effectColor = 0xFFFFE08A;
		} else if (UtilitySpells.ARCANE_SIGHT_ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_arcane_sight");
			effectColor = 0xFFD0AFFF;
		} else if (ArcaneOrbSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("screen.aozhe.spell_effect_arcane_orb");
			effectColor = 0xFFC58BFF;
		} else if (HolyCannonSpell.ID.equals(spell.id())) {
			double flatImm = Math.min(HolyCannonSpell.FLAT_CAP, HolyCannonSpell.BASE_FLAT_IMMEDIATE * damageMult + flatSpellBonus);
			double pctImm = Math.min(HolyCannonSpell.PERCENT_CAP, HolyCannonSpell.BASE_PERCENT_IMMEDIATE * damageMult) * 100.0;
			double flatCh = Math.min(HolyCannonSpell.FLAT_CAP, HolyCannonSpell.BASE_FLAT_CHANNEL * damageMult + flatSpellBonus);
			double pctCh = Math.min(HolyCannonSpell.PERCENT_CAP, HolyCannonSpell.BASE_PERCENT_CHANNEL * damageMult) * 100.0;
			effectLine = Component.translatable("screen.aozhe.spell_effect_holy_cannon",
					WandServiceFmt.fmt(flatImm), WandServiceFmt.fmt(pctImm), WandServiceFmt.fmt(flatCh), WandServiceFmt.fmt(pctCh));
			effectColor = 0xFFFFE8B0;
		} else if (com.zeroday.aozhe.spell.NatureDomainSpell.ID.equals(spell.id())) {
			effectLine = Component.translatable("spell.aozhe.nature_domain.desc");
			effectColor = 0xFFD8FFD0;
		} else if (com.zeroday.aozhe.spell.NatureAttackSpells.byId(spell.id()) != null) {
			effectLine = Component.translatable("spell.aozhe." + spell.id().getPath() + ".desc");
			effectColor = 0xFFD8FFD0;
		} else {
			effectLine = Component.translatable("screen.aozhe.spell_effect_custom", WandServiceFmt.fmt(damageMult));
			effectColor = 0xFFD6CEFF;
		}
		drawWrapped(graphics, font, effectLine.getString(), textX, textY + 22, textW, effectColor, 2);
	}

	/** 在限定宽度内换行绘制（最多 maxLines 行，超出末尾加省略号），避免文字压到右侧按钮和滚动条。 */
	private static void drawWrapped(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int maxW,
			int color, int maxLines) {
		String rest = text;
		for (int line = 0; line < maxLines && !rest.isEmpty(); line++) {
			String part = font.plainSubstrByWidth(rest, maxW);
			if (part.isEmpty()) {
				break;
			}
			boolean lastLine = line == maxLines - 1 && part.length() < rest.length();
			String draw = part;
			if (lastLine) {
				while (draw.length() > 1 && font.width(draw + "…") > maxW) {
					draw = draw.substring(0, draw.length() - 1);
				}
				draw = draw + "…";
			}
			graphics.text(font, draw, x, y + line * 10, color, false);
			rest = rest.substring(part.length());
		}
	}

	/** 与 SpellCastManager.spellCost 对应的客户端预览（不计入有冷却的省魔微光）。 */
	private static double baseManaCost(Spell spell, AozheSyncData sync) {
		if (spell.manaCostPercentOfMax() > 0.0) {
			double maxMana = sync.maxMana() > 0.0 ? sync.maxMana() : 100.0;
			return maxMana * spell.manaCostPercentOfMax() / 100.0;
		}
		return spell.baseManaCost();
	}

	private static double clientManaCost(Spell spell, WandData data, AozheSyncData sync) {
		double factor = 1.0 - Math.min(WandData.MANA_COST_REDUCTION_CAP, data.manaCostReductionPercent()) / 100.0;
		factor *= 1.0 - Math.max(0.0, Math.min(80.0, data.special(WandSpecialAttr.MANA_COST))) / 100.0;
		double light = data.special(WandSpecialAttr.LIGHT_RUNE);
		if (light > 0.0) {
			factor *= 1.0 - Math.max(0.0, Math.min(50.0, light)) / 100.0;
		}
		double save = data.special(WandSpecialAttr.SAVE_GLIMMER);
		if (save > 0.0) {
			factor *= 1.0 - Math.max(0.0, Math.min(50.0, save)) / 100.0;
		}
		factor *= 1.0 - com.zeroday.aozhe.spell.SpecialAttrEngine.extendedValue(data, WandSpecialAttr.FAM_MANA) / 100.0;
		LearnedSpell learned = sync.learnedSpells().get(spell.id().toString());
		int spellLevel = learned == null ? 1 : Math.max(1, Math.min(learned.level(), Math.max(1, sync.level())));
		factor *= 1.0 + 0.005 * Math.max(0, spellLevel - 1);
		return Math.max(0.0, baseManaCost(spell, sync) * factor);
	}

	private static long clientCooldownTicks(Spell spell, WandData data) {
		long ticks = SpellCastManager.cooldownTicks(spell, data);
		double shrink = data.special(WandSpecialAttr.CD_SHRINK);
		if (shrink > 0.0) {
			ticks = Math.round(ticks * (1.0 - Math.max(0.0, Math.min(50.0, shrink)) / 100.0));
		}
		double extCd = com.zeroday.aozhe.spell.SpecialAttrEngine.extendedValue(data, WandSpecialAttr.FAM_CD);
		if (extCd > 0.0) {
			ticks = Math.round(ticks * (1.0 - extCd / 100.0));
		}
		return Math.max(1L, ticks);
	}

	private static void drawStar(GuiGraphicsExtractor graphics, int cx, int cy) {
		graphics.fill(cx - 1, cy - 8, cx + 1, cy + 8, 0xFF35D8FF);
		graphics.fill(cx - 8, cy - 1, cx + 8, cy + 1, 0xFF35D8FF);
		graphics.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xFFFFD86B);
		graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFFFFF);
	}

	private static int darken(int argb) {
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		return 0xFF000000 | ((r / 3) << 16) | ((g / 3) << 8) | (b / 3);
	}


	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
