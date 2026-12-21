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
		// 近战武器规则与全部200条特殊词条图鉴
		pages.add(buildMeleeOverviewPage());
		for (int e = 0; e < AozheElement.builtins().size(); e++) {
			pages.add(buildAffixPage(e));
		}
		pages.add(buildUniversalAffixPage());
		pages.add(buildWandAffixPage());
		for (int family = 0; family < com.zeroday.aozhe.wand.WandSpecialAttr.EXT_FAMILIES.length; family++) {
			pages.add(buildWandFamilyPage(family));
		}
		pages.add(buildWandExclusivePage());
		pages.add(buildArmorAffixPage());
	}

	private Page buildArmorAffixPage() {
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry("装备（盔甲）品质与词条", true));
		entries.add(new RawEntry("适用：全部头盔/胸甲/护腿/靴子（含模组盔甲）。品质概率与武器相同：普通75.4478% / 优秀15% / 精良5% / 稀有3% / 史诗1.5% / 传说0.05% / 神话0.002% / 传奇0.0002%。", false));
		entries.add(new RawEntry("品质加成(仅乘基础护甲)：优秀护甲+3%/+韧性0.1；精良+6%/+0.2；稀有+9%/+0.3；史诗+12%/+0.5；传说+15%/+0.8；神话+18%/+1.2；传奇+20%/+1.6。", false));
		entries.add(new RawEntry("等级：Lv.1起无上限；成长递减并渐近，每件护甲加成最多+0.6、韧性最多+0.2（Lv30约+0.279护甲/+0.093韧性）；在升级台与近战武器共用以太石规则（每5级+1颗）。", false));
		entries.add(new RawEntry("耐久：品质附加耐久 普通+0 / 优秀+400 / 精良+800 / 稀有+1200 / 史诗+1600 / 传说+2000 / 神话+2400 / 传奇+2800；装备等级每1级额外+0.1%耐久（Lv.1为0%，在品质附加后的耐久上乘算）。", false));
		entries.add(new RawEntry("远区生存额外减伤：品质附加减伤 普通0/优秀2%/精良4%/稀有6%/史诗8%/传说11%/神话14%/传奇18%；每件装备等级减伤渐近最多+8%（Lv30约+3.68%）；四件合计上限50%，在护甲公式之后乘算（不减免无视护甲的伤害），与护甲80%上限叠乘最高约90%总减伤。", false));
		entries.add(new RawEntry("特殊词条：共56条 = 属性词条32条（7族，同类只取最高阶；单件上限：护甲+0.5、韧性+0.3、生命+1、击退抗性+7.5%、移速+1%、元素抗性+1%、荆棘反伤0.5点） + 元素反击/小技能16条（概率+冷却） + 大数值负作用词条8条（常驻生效，正面与负面同时结算，同名多件取每件各自效果）。", false));
		entries.add(new RawEntry(" ", false));
		for (int id = 1; id <= com.zeroday.aozhe.armor.ArmorQualitySystem.AFFIX_COUNT; id++) {
			com.zeroday.aozhe.armor.ArmorQualitySystem.Affix a = com.zeroday.aozhe.armor.ArmorQualitySystem.affixById(id);
			if (a == null) continue;
			entries.add(new RawEntry("【词条】" + tr("armor_attr.aozhe." + a.key()), true));
			entries.add(new RawEntry(tr("armor_attr.aozhe." + a.key() + ".desc"), false));
			entries.add(new RawEntry(" ", false));
		}
		return new Page("装备特殊词条（56条）", entries);
	}

	private Page buildWandAffixPage() {
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry("法杖特殊词条（原23条）", true));
		entries.add(new RawEntry("法杖品质：普通/优秀/精良/稀有/史诗/传说/神话/传奇；法术强度与法力消耗降低按品质概率出现，传说及以上可额外强化。特殊词条随机池共200条=原23条+扩展177条（后续12页按数值族列出）。", false));
		entries.add(new RawEntry(" ", false));
		for (int poolIndex = 0; poolIndex < com.zeroday.aozhe.wand.WandSpecialAttr.BASE_COUNT; poolIndex++) {
			String id = com.zeroday.aozhe.wand.WandSpecialAttr.POOL[poolIndex];
			String name = tr("wand_attr.aozhe." + id);
			String desc = tr("wand_attr.aozhe." + id + ".desc");
			double value = com.zeroday.aozhe.wand.WandSpecialAttr.defaultValue(id);
			entries.add(new RawEntry("【词条】" + name + "（默认数值 " + fmtCompact(value) + "）", true));
			entries.add(new RawEntry(desc, false));
			entries.add(new RawEntry(" ", false));
		}
		return new Page("法杖特殊词条 · 原23条", entries);
	}

	private Page buildWandFamilyPage(int familyIndex) {
		String family = com.zeroday.aozhe.wand.WandSpecialAttr.EXT_FAMILIES[familyIndex];
		String familyName = tr("wand_ext.aozhe." + family);
		String familyDesc = tr("wand_ext.aozhe." + family + ".desc");
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry(familyName + "（扩展词条族）", true));
		entries.add(new RawEntry(familyDesc + "；同类多阶只取最高阶生效，单族上限 +" + fmtCompact(com.zeroday.aozhe.wand.WandSpecialAttr.EXT_CAPS[familyIndex]) + "%。", false));
		entries.add(new RawEntry(" ", false));
		for (String id : com.zeroday.aozhe.wand.WandSpecialAttr.POOL) {
			if (!id.startsWith(com.zeroday.aozhe.wand.WandSpecialAttr.EXT_PREFIX + family + "_")) {
				continue;
			}
			String name = tr("wand_attr.aozhe." + id);
			String desc = tr("wand_attr.aozhe." + id + ".desc");
			double value = com.zeroday.aozhe.wand.WandSpecialAttr.defaultValue(id);
			entries.add(new RawEntry("【词条】" + name + "（默认数值 " + fmtCompact(value) + "%）", true));
			entries.add(new RawEntry(desc, false));
			entries.add(new RawEntry(" ", false));
		}
		return new Page("法杖扩展词条 · " + familyName, entries);
	}

	private Page buildWandExclusivePage() {
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry("专属法杖词条", true));
		entries.add(new RawEntry(" ", false));
		for (String id : new String[]{com.zeroday.aozhe.wand.WandSpecialAttr.ICE_ICE_ICE, com.zeroday.aozhe.wand.WandSpecialAttr.NATURE_BLESSING}) {
			entries.add(new RawEntry("【专属】" + tr("wand_attr.aozhe." + id), true));
			entries.add(new RawEntry(tr("wand_attr.aozhe." + id + ".desc"), false));
			entries.add(new RawEntry(" ", false));
		}
		entries.add(new RawEntry("旧版法杖词条（旧存档兼容，仍生效）", true));
		for (String id : new String[]{com.zeroday.aozhe.wand.WandSpecialAttr.SPELL_POWER, com.zeroday.aozhe.wand.WandSpecialAttr.MANA_COST,
				com.zeroday.aozhe.wand.WandSpecialAttr.COOLDOWN, com.zeroday.aozhe.wand.WandSpecialAttr.CAST_SPEED,
				com.zeroday.aozhe.wand.WandSpecialAttr.HEAL, com.zeroday.aozhe.wand.WandSpecialAttr.BLADE}) {
			entries.add(new RawEntry("· " + tr("wand_attr.aozhe." + id), false));
		}
		return new Page("法杖专属与旧版词条", entries);
	}

	private static String fmtCompact(double value) {
		return Math.abs(value - Math.rint(value)) < 1.0E-9
				? Long.toString(Math.round(value)) : String.format(java.util.Locale.ROOT, "%.2f", value);
	}

	private Page buildMeleeOverviewPage() {
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry("近战武器系统", true));
		entries.add(new RawEntry("适用：原版全部剑、斧、重锤、三叉戟，以及巨牛之剑、自然之剑。", false));
		entries.add(new RawEntry("等级：Lv.1 起无上限；每升1级攻击力 +1.3。击杀生物不会自动升级，必须在近战武器升级台消耗以太石升级（Lv.1-5每次1颗，Lv.6-10每次2颗，每5级+1颗）。", false));
		entries.add(new RawEntry("品质：普通75.4478% / 优秀15% / 精良5% / 稀有3% / 史诗1.5% / 传说0.05% / 神话0.002% / 传奇0.0002%。", false));
		entries.add(new RawEntry("品质加成：优秀+10%（0~2词条）；精良+15%（0~3）；稀有+20%（1~5，元素祝福0.005%/10%）；史诗+30%+20（2~6，0.015%/20%）；传说+40%+40（3~8，0.115%/30%）；神话+50%+50（3~10，1.115%/40%）；传奇+60%+60（3~12，5.115%/60%）。", false));
		entries.add(new RawEntry("原版武器元素替换：稀有0.5% / 史诗1% / 传说1.5% / 神话2% / 传奇3%概率获得15元素之一并替换原版物理攻击。", false));
		entries.add(new RawEntry("特殊词条：共200条（自然/冰/火/水/暗影/光明/毒/腐化/死亡/地狱/天堂/雷/金/土/风 各13条 + 通用5条），后续页面按元素列出全部词条与效果。", false));
		return new Page("近战武器规则", entries);
	}

	private Page buildAffixPage(int elementIndex) {
		AozheElement element = AozheElement.builtins().get(elementIndex);
		String elementName = tr(element.translationKey());
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry(elementName + "系特殊词条（13条）", true));
		entries.add(new RawEntry(" ", false));
		int base = elementIndex * 13 + 1;
		for (int id = base; id < base + 13; id++) {
			com.zeroday.aozhe.melee.MeleeAffix def = com.zeroday.aozhe.melee.MeleeAffixes.byId(id);
			if (def == null) continue;
			entries.add(new RawEntry("【T" + def.tier + "】" + tr(def.translationKey()), true));
			entries.add(new RawEntry(com.zeroday.aozhe.melee.MeleeAffixText.describe(def), false));
			entries.add(new RawEntry(" ", false));
		}
		return new Page("特殊词条 · " + elementName + "（" + (elementIndex + 1) + "/16）", entries);
	}

	private Page buildUniversalAffixPage() {
		List<RawEntry> entries = new ArrayList<>();
		entries.add(new RawEntry("通用特殊词条（5条）", true));
		entries.add(new RawEntry(" ", false));
		for (int id = 196; id <= 200; id++) {
			com.zeroday.aozhe.melee.MeleeAffix def = com.zeroday.aozhe.melee.MeleeAffixes.byId(id);
			if (def == null) continue;
			entries.add(new RawEntry("【T" + def.tier + "】" + tr(def.translationKey()), true));
			entries.add(new RawEntry(com.zeroday.aozhe.melee.MeleeAffixText.describe(def), false));
			entries.add(new RawEntry(" ", false));
		}
		return new Page("特殊词条 · 通用（16/16）", entries);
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
		String chant = spell.baseChantTicks() <= 0.0 ? "无" : WandServiceFmt.fmt(spell.baseChantTicks() / 20.0) + "秒";
		String mana;
		if (spell.manaCostPercentOfMax() > 0.0) {
			mana = WandServiceFmt.fmt(spell.manaCostPercentOfMax()) + "% 最大法力";
		} else if (spell.baseManaCost() <= 0.0) {
			mana = "无";
		} else {
			mana = WandServiceFmt.fmt(spell.baseManaCost());
		}
		long cd = Math.round(spell.baseCooldownTicks());
		String cooldown = cd <= 0L ? "无"
				: cd >= 1200L ? WandServiceFmt.fmt(cd / 1200.0) + "分钟" : WandServiceFmt.fmt(cd / 20.0) + "秒";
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
