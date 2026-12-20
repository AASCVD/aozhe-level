package com.zeroday.aozhe.client;

import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.element.ElementOpposition;
import com.zeroday.aozhe.spell.Spell;
import com.zeroday.aozhe.spell.SpellRegistry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** 奥者指南：玩法入门/祭坛搭建/掉落概率/公会领地 + 根据 SpellRegistry 自动生成的全部法术图鉴，滚轮滚动、按钮翻页。 */
public final class GuideBookScreen extends Screen {
	private static final VanillaUi.Palette P = VanillaUi.ARCANUM;
	private static final int SPELLS_PER_PAGE = 4;
	/** 静态页：以 '#' 开头为小标题，其余为正文翻译键。 */
	private static final String[][] STATIC_PAGE_KEYS = {
			{
					"#guide.aozhe.p1.h1", "guide.aozhe.p1.l1", "guide.aozhe.p1.l2",
					"#guide.aozhe.p1.h2", "guide.aozhe.p1.l3", "guide.aozhe.p1.l4", "guide.aozhe.p1.l5", "guide.aozhe.p1.l6",
					"#guide.aozhe.p1.h3", "guide.aozhe.p1.l7", "guide.aozhe.p1.l8", "guide.aozhe.p1.l9", "guide.aozhe.p1.l10"
			},
			{
					"#guide.aozhe.p2.h1", "guide.aozhe.p2.l1", "guide.aozhe.p2.l2", "guide.aozhe.p2.l3",
					"#guide.aozhe.p2.h2", "guide.aozhe.p2.l4", "guide.aozhe.p2.l5", "guide.aozhe.p2.l6", "guide.aozhe.p2.l7"
			},
			{
					"#guide.aozhe.p3.h1", "guide.aozhe.p3.l1", "guide.aozhe.p3.l2",
					"#guide.aozhe.p3.h2", "guide.aozhe.p3.l3",
					"#guide.aozhe.p3.h3", "guide.aozhe.p3.l4", "guide.aozhe.p3.l5",
					"#guide.aozhe.p3.h4", "guide.aozhe.p3.l6", "guide.aozhe.p3.l7"
			},
			{
					"#guide.aozhe.p4.h1", "guide.aozhe.p4.l1",
					"#guide.aozhe.p4.h2", "guide.aozhe.p4.l2", "guide.aozhe.p4.l3", "guide.aozhe.p4.l4",
					"#guide.aozhe.p4.h3", "guide.aozhe.p4.l5"
			}
	};

	private record RawEntry(String text, boolean heading) {
	}

	private record Page(String title, List<RawEntry> entries) {
	}

	private record Line(String text, boolean heading, int y) {
	}

	private final List<Page> pages = new ArrayList<>();
	private final List<Line> lines = new ArrayList<>();
	private int page;
	private int scroll;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int contentTop;
	private int contentBottom;
	private int textWidth;
	private int totalHeight;

	public GuideBookScreen() {
		super(Component.translatable("guide.aozhe.title"));
	}

	@Override
	protected void init() {
		super.init();
		panelW = Math.min(480, Math.max(300, this.width - 16));
		panelH = Math.min(350, Math.max(200, this.height - 16));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
		contentTop = panelY + 44;
		contentBottom = panelY + panelH - 38;
		textWidth = panelW - 36;
		if (pages.isEmpty()) {
			buildPages();
		}
		rebuildContent();
		addRenderableWidget(new SpellActionButton(panelX + 12, panelY + panelH - 28, 68, 18,
				Component.translatable("guide.aozhe.prev"),
				0xFF8C6CE0, 0xFF4A348A, 0xEE2A1F4D, 0xEE45357C, 0xFFE8E0FF, () -> turnPage(-1)));
		addRenderableWidget(new SpellActionButton(panelX + 86, panelY + panelH - 28, 68, 18,
				Component.translatable("guide.aozhe.next"),
				0xFF35D8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF, () -> turnPage(1)));
		addRenderableWidget(new SpellActionButton(panelX + panelW - 82, panelY + panelH - 28, 70, 18,
				Component.translatable("button.aozhe.close"),
				0xFF35D8FF, 0xFF1A6A86, 0xEE0F3A4D, 0xEE1D6685, 0xFFE8FBFF, this::onClose));
	}

	private void buildPages() {
		pages.clear();
		for (int i = 0; i < STATIC_PAGE_KEYS.length; i++) {
			List<RawEntry> entries = new ArrayList<>();
			for (String raw : STATIC_PAGE_KEYS[i]) {
				boolean heading = raw.startsWith("#");
				String key = heading ? raw.substring(1) : raw;
				entries.add(new RawEntry(tr(key), heading));
			}
			pages.add(new Page(tr("guide.aozhe.page." + (i + 1)), entries));
			if (i == 0) {
				pages.add(buildElementPage());
			}
		}
		// 全部法术图鉴：按 SpellRegistry 顺序自动分页，包含品质/吟唱/法力/冷却/升级上限/描述
		List<Spell> spells = new ArrayList<>(SpellRegistry.all());
		int spellPages = Math.max(1, (spells.size() + SPELLS_PER_PAGE - 1) / SPELLS_PER_PAGE);
		for (int p = 0; p < spellPages; p++) {
			List<RawEntry> entries = new ArrayList<>();
			int from = p * SPELLS_PER_PAGE;
			int to = Math.min(spells.size(), from + SPELLS_PER_PAGE);
			for (int i = from; i < to; i++) {
				Spell spell = spells.get(i);
				String spellId = spell.id().toString();
				String quality = Component.translatable(spell.maxQuality().translationKey()).getString();
				String name = SpellRegistry.displayName(spell.id()).getString();
				entries.add(new RawEntry("【" + quality + "】" + name, true));
				entries.add(new RawEntry(statsLine(spell), false));
				String descKey = "spell." + spell.id().getNamespace() + "." + spell.id().getPath() + ".desc";
				String desc = tr(descKey);
				if (!desc.isBlank() && !desc.equals(descKey)) {
					entries.add(new RawEntry(desc, false));
				}
				String tagKey = "spell." + spell.id().getNamespace() + "." + spell.id().getPath() + ".tag";
				String tag = tr(tagKey);
				if (!tag.isBlank() && !tag.equals(tagKey)) {
					entries.add(new RawEntry("定位：" + tag, false));
				}
				entries.add(new RawEntry(" ", false));
			}
			String title = Component.translatable("guide.aozhe.page.spells", p + 1, spellPages).getString();
			pages.add(new Page(title, entries));
		}
	}

	/** 元素对立表页：按 AozheElement.all() 与 ElementOpposition 实时生成，自定义/API 元素与关系自动出现。 */
	private Page buildElementPage() {
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry(tr("guide.aozhe.elements.intro"), false));
		entries.add(new RawEntry(" ", false));
		for (AozheElement element : AozheElement.all()) {
			String name = tr(element.translationKey());
			String out = elementNames(ElementOpposition.counteredElements(element));
			String in = elementNames(ElementOpposition.counteringElements(element));
			entries.add(new RawEntry(name + "：克制 " + out + " ｜ 被克 " + in, false));
		}
		return new Page(tr("guide.aozhe.page.elements"), entries);
	}

	private static String elementNames(java.util.Collection<AozheElement> elements) {
		if (elements == null || elements.isEmpty()) {
			return tr("guide.aozhe.elements.none");
		}
		StringBuilder sb = new StringBuilder();
		for (AozheElement element : elements) {
			if (sb.length() > 0) {
				sb.append("、");
			}
			sb.append(tr(element.translationKey()));
		}
		return sb.toString();
	}

	private static String statsLine(Spell spell) {
		String chant = WandServiceFmt.fmt(spell.baseChantTicks() / 20.0) + "秒";
		String mana = spell.manaCostPercentOfMax() > 0.0
				? WandServiceFmt.fmt(spell.manaCostPercentOfMax()) + "% 最大法力"
				: WandServiceFmt.fmt(spell.baseManaCost());
		long cd = Math.round(spell.baseCooldownTicks());
		String cooldown = cd >= 1200L ? WandServiceFmt.fmt(cd / 1200.0) + "分钟" : WandServiceFmt.fmt(cd / 20.0) + "秒";
		String upgrade;
		if (spell.maxLevel() <= 1) {
			upgrade = "不可升级";
		} else if (spell.maxLevel() >= Spell.INFINITE_LEVEL) {
			upgrade = "可升级（无等级上限）";
		} else {
			upgrade = "可升级（上限 Lv." + spell.maxLevel() + "）";
		}
		return "吟唱 " + chant + " · 法力 " + mana + " · 冷却 " + cooldown + " · " + upgrade;
	}

	private static String tr(String key) {
		return Component.translatable(key).getString();
	}

	private void turnPage(int delta) {
		int next = Math.max(0, Math.min(pages.size() - 1, page + delta));
		if (next != page) {
			page = next;
			scroll = 0;
			rebuildContent();
		}
	}

	private void rebuildContent() {
		lines.clear();
		totalHeight = 0;
		if (page < 0 || page >= pages.size()) {
			return;
		}
		Font font = this.font;
		int y = 0;
		for (RawEntry entry : pages.get(page).entries()) {
			if (entry.heading()) {
				if (y > 0) {
					y += 5;
				}
				y = wrapAndAdd(font, entry.text(), true, y);
				y += 1;
			} else {
				y = wrapAndAdd(font, entry.text(), false, y);
			}
		}
		totalHeight = y;
	}

	private int wrapAndAdd(Font font, String text, boolean heading, int y) {
		int lineH = 10;
		String normalized = text.replace("\r", "");
		for (String paragraph : normalized.split("\n")) {
			String rest = paragraph;
			if (rest.isEmpty()) {
				continue;
			}
			if (rest.equals(" ")) {
				y += 4;
				continue;
			}
			while (!rest.isEmpty()) {
				String part = font.plainSubstrByWidth(rest, textWidth - (heading ? 0 : 8));
				if (part.isEmpty()) {
					break;
				}
				lines.add(new Line(part, heading, y));
				y += lineH;
				rest = rest.substring(part.length());
			}
		}
		return y;
	}

	private int maxScroll() {
		return Math.max(0, totalHeight - (contentBottom - contentTop) + 6);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0.0) {
			return false;
		}
		int next = Math.max(0, Math.min(maxScroll(), scroll + (scrollY < 0.0 ? 26 : -26)));
		if (next != scroll) {
			scroll = next;
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Font font = this.minecraft.font;
		graphics.fill(0, 0, this.width, this.height, P.dim);
		VanillaUi.panel(graphics, panelX, panelY, panelW, panelH, P);
		graphics.text(font, this.title, panelX + 12, panelY + 8, P.title, true);
		graphics.text(font, Component.translatable("guide.aozhe.subtitle"), panelX + 12, panelY + 20, P.dimText, false);
		graphics.fill(panelX + 10, panelY + 33, panelX + panelW - 10, panelY + 34, P.borderTop1);

		int scrollNow = Math.max(0, Math.min(maxScroll(), scroll));
		scroll = scrollNow;
		for (Line line : lines) {
			int ly = contentTop + line.y() - scrollNow;
			if (ly < contentTop - 1 || ly + 10 > contentBottom + 1) {
				continue;
			}
			if (line.heading()) {
				graphics.fill(panelX + 12, ly, panelX + 15, ly + 8, P.gold);
				graphics.text(font, line.text(), panelX + 19, ly, P.gold, true);
			} else {
				graphics.text(font, line.text(), panelX + 25, ly, P.text, false);
			}
		}
		if (maxScroll() > 0) {
			int trackX = panelX + panelW - 9;
			int trackY = contentTop;
			int trackH = contentBottom - contentTop;
			graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, P.slotBg);
			int thumbH = Math.max(16, trackH * trackH / Math.max(1, totalHeight));
			int thumbY = trackY + (trackH - thumbH) * scrollNow / Math.max(1, maxScroll());
			graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, P.gold);
		}
		String pageTitle = page >= 0 && page < pages.size() ? pages.get(page).title() : "";
		Component pageLabel = Component.translatable("guide.aozhe.page_footer", page + 1, pages.size(), pageTitle);
		graphics.text(font, pageLabel, panelX + panelW / 2 - font.width(pageLabel) / 2,
				panelY + panelH - 23, P.dimText, false);
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
