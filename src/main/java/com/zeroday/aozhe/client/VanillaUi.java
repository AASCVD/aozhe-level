package com.zeroday.aozhe.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 紧凑原版布局 + 原三套主题配色（祭坛金 / 聚法台青 / 奥秘台紫）的容器绘制辅助。 */
final class VanillaUi {
	private VanillaUi() {
	}

	/** 单套界面配色。 */
	static final class Palette {
		int dim;
		int panelBg;
		int glow;
		int borderTop1, borderTop2, borderSide, borderBottom, cornerA, cornerB;
		int cardBg, cardTop, cardBottom, cardSide;
		int slotOuter, slotEdge, slotBg, slotHi;
		int title, text, dimText, ok, bad, gold, rowBg, okBar, badBar;

		Palette(int dim, int panelBg, int glow, int borderTop1, int borderTop2, int borderSide, int borderBottom,
				int cornerA, int cornerB, int cardBg, int cardTop, int cardBottom, int cardSide,
				int slotOuter, int slotEdge, int slotBg, int slotHi, int title, int text, int dimText,
				int ok, int bad, int gold, int rowBg, int okBar, int badBar) {
			this.dim = dim;
			this.panelBg = panelBg;
			this.glow = glow;
			this.borderTop1 = borderTop1;
			this.borderTop2 = borderTop2;
			this.borderSide = borderSide;
			this.borderBottom = borderBottom;
			this.cornerA = cornerA;
			this.cornerB = cornerB;
			this.cardBg = cardBg;
			this.cardTop = cardTop;
			this.cardBottom = cardBottom;
			this.cardSide = cardSide;
			this.slotOuter = slotOuter;
			this.slotEdge = slotEdge;
			this.slotBg = slotBg;
			this.slotHi = slotHi;
			this.title = title;
			this.text = text;
			this.dimText = dimText;
			this.ok = ok;
			this.bad = bad;
			this.gold = gold;
			this.rowBg = rowBg;
			this.okBar = okBar;
			this.badBar = badBar;
		}
	}

	/** 祭坛：暖金主题色。 */
	static final Palette ALTAR = new Palette(
			0x66050A12, 0xF20B111E, 0x333A2B0E, 0xFF8A651C, 0xFFFFD86B, 0xFF3B2F14, 0xFF2E2410,
			0xFFFFD86B, 0xFFB08A2A, 0xCC0E1828, 0xFF4A3A16, 0xFF2E2410, 0xFF3B2F14,
			0xFF07101A, 0xFF3B2F14, 0xFF10121E, 0xFF8A651C,
			0xFFFFF2C8, 0xFFE8E0C8, 0xFF9FB8C8, 0xFF8FF5C0, 0xFFFF8A8A, 0xFFFFD86B, 0x99101828, 0xFF3FD68F, 0xFF8A3A3A);

	/** 聚法台：深青主题色。 */
	static final Palette FOCUS = new Palette(
			0x66050A12, 0xF20B111E, 0x331B4A63, 0xFF2B6D8E, 0xFF35D8FF, 0xFF1A4F6B, 0xFF123246,
			0xFFFFD86B, 0xFFB08A2A, 0xCC0E1828, 0xFF234B63, 0xFF123246, 0xFF1A4F6B,
			0xFF07101A, 0xFF1B3A4E, 0xFF101C2A, 0xFF2B607A,
			0xFFE8FBFF, 0xFFBDEFFF, 0xFF8FD8F0, 0xFF8FF5C0, 0xFFFF8A8A, 0xFFFFD86B, 0x99101828, 0xFF3FD68F, 0xFF8A3A3A);

	/** 奥秘台：深紫主题色。 */
	static final Palette ARCANUM = new Palette(
			0x66050A12, 0xF20B111E, 0x332A1B63, 0xFF5A3D99, 0xFFB56BFF, 0xFF362260, 0xFF231446,
			0xFFFFD86B, 0xFFB08A2A, 0xCC0E1828, 0xFF3A2A63, 0xFF231446, 0xFF362260,
			0xFF07101A, 0xFF2A2146, 0xFF10101E, 0xFF5A3D99,
			0xFFF3E8FF, 0xFFE2D0FF, 0xFFC9A8FF, 0xFF8FF5C0, 0xFFFF8A8A, 0xFFFFD86B, 0x99101828, 0xFF3FD68F, 0xFF8A3A3A);

	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, Palette p) {
		g.fill(x, y, x + w, y + h, p.panelBg);
		g.fillGradient(x + 1, y + 3, x + w - 1, y + 40, p.glow, 0x00000000);
		g.fill(x, y, x + w, y + 1, p.borderTop1);
		g.fill(x, y + 1, x + w, y + 3, p.borderTop2);
		g.fill(x, y + h - 1, x + w, y + h, p.borderBottom);
		g.fill(x, y, x + 1, y + h, p.borderSide);
		g.fill(x + w - 1, y, x + w, y + h, p.borderSide);
		g.fill(x, y, x + 2, y + 2, p.cornerA);
		g.fill(x + w - 2, y, x + w, y + 2, p.cornerA);
		g.fill(x, y + h - 2, x + 2, y + h, p.cornerB);
		g.fill(x + w - 2, y + h - 2, x + w, y + h, p.cornerB);
	}

	static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h, Palette p) {
		g.fill(x, y, x + w, y + h, p.cardBg);
		g.fill(x, y, x + w, y + 1, p.cardTop);
		g.fill(x, y + h - 1, x + w, y + h, p.cardBottom);
		g.fill(x, y, x + 1, y + h, p.cardSide);
		g.fill(x + w - 1, y, x + w, y + h, p.cardSide);
	}

	static void slot(GuiGraphicsExtractor g, int sx, int sy, Palette p) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, p.slotOuter);
		g.fill(sx - 1, sy - 1, sx + 17, sy, p.slotEdge);
		g.fill(sx - 1, sy - 1, sx, sy + 17, p.slotEdge);
		g.fill(sx, sy, sx + 16, sy + 16, p.slotBg);
		g.fill(sx + 15, sy, sx + 17, sy + 17, p.slotHi);
		g.fill(sx, sy + 15, sx + 16, sy + 17, p.slotHi);
	}

	static void title(GuiGraphicsExtractor g, Font font, Component title, int x, int y, Palette p) {
		g.text(font, title, x, y, p.title, true);
	}

	static void inventoryTitle(GuiGraphicsExtractor g, Font font, Component title, int x, int y, Palette p) {
		g.text(font, title, x, y, p.text, false);
	}

	/** 紧凑材料格（18px 高暗条 + 左侧绿/红条 + 16×16 图标 + 标签 + 右侧数量）。 */
	static void iconCell(GuiGraphicsExtractor g, Font font, int x, int y, int w, ItemStack icon, Component label,
			String amount, boolean enough, Palette p) {
		rowStrip(g, x, y, w, enough, p);
		g.item(icon, x + 1, y + 1);
		g.text(font, label, x + 17, y + 5, p.text, false);
		g.text(font, amount, x + w - 3 - font.width(amount), y + 5, enough ? p.ok : p.bad, false);
	}

	/** 完整一行暗条（供工具条/等级条等自行绘制）。 */
	static void rowStrip(GuiGraphicsExtractor g, int x, int y, int w, boolean enough, Palette p) {
		g.fill(x, y, x + w, y + 18, p.rowBg);
		g.fill(x, y, x + 2, y + 18, enough ? p.okBar : p.badBar);
	}

	/** 紧凑法力条：暗条 + 蓝水滴 + 标签 + 数量。 */
	static void manaLine(GuiGraphicsExtractor g, Font font, int x, int y, int w, Component label,
			String amount, boolean enough, Palette p) {
		rowStrip(g, x, y, w, enough, p);
		int ix = x + 3;
		int iy = y;
		g.fill(ix + 5, iy + 3, ix + 9, iy + 14, 0xFF1A5A9A);
		g.fill(ix + 2, iy + 5, ix + 12, iy + 11, 0xFF1A5A9A);
		g.fill(ix + 4, iy + 3, ix + 10, iy + 12, 0xFF4F8FFF);
		g.fill(ix + 5, iy + 4, ix + 8, iy + 8, 0xFFC4E2FF);
		g.text(font, label, x + 18, y + 5, p.text, false);
		g.text(font, amount, x + w - 3 - font.width(amount), y + 5, enough ? p.ok : p.bad, false);
	}

	/** 紧凑等级格：暗条 + 金色星标 + 标签 + 数量。 */
	static void levelCell(GuiGraphicsExtractor g, Font font, int x, int y, int w, Component label,
			String amount, boolean enough, Palette p) {
		rowStrip(g, x, y, w, enough, p);
		int cx = x + 9;
		int cy = y + 9;
		g.fill(cx - 1, cy - 6, cx + 1, cy + 6, 0xFFB88620);
		g.fill(cx - 6, cy - 1, cx + 6, cy + 1, 0xFFB88620);
		g.fill(cx - 2, cy - 3, cx + 2, cy + 3, 0xFFF0C850);
		g.fill(cx - 3, cy - 2, cx + 3, cy + 2, 0xFFF0C850);
		g.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFF0B0);
		g.text(font, label, x + 18, y + 5, p.text, false);
		g.text(font, amount, x + w - 3 - font.width(amount), y + 5, enough ? p.ok : p.bad, false);
	}
}
