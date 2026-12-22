package com.zeroday.aozhe.client;

import com.zeroday.aozhe.api.client.AozheClientApi;
import com.zeroday.aozhe.api.client.SpellIconRenderer;
import com.zeroday.aozhe.spell.NatureAttackSpells;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;


/**
 * 内置法术图标（32×32 美术贴图，G 界面 1:1 绘制 32px；HUD 法术槽使用 16×16 版本）。
 * 可通过 com.zeroday.aozhe.api.client.AozheClientApi.registerSpellIcon 覆盖或为第三方法术注册自定义图标。
 */
final class SpellIcons {
	private static final Identifier[] TEXTURE = new Identifier[43];
	private static final Identifier[] TEXTURE_16 = new Identifier[43];
	private static final Map<String, Integer> CUSTOM_KINDS = new HashMap<>();

	static {
		register(1, "rejuvenation");
		register(2, "blade");
		register(3, "thunder");
		register(4, "paladin_shield");
		register(5, "custom");
		register(6, "ice_hammer");
		register(7, "vines");
		register(8, "thorns_skin");
		register(9, "wind_step");
		register(10, "fire_oil");
		register(11, "stone_wall");
		register(12, "purify");
		register(13, "shock_arrow");
		register(14, "frost_trap");
		register(15, "thunder_spear");
		register(16, "mirror_reflection");
		register(17, "insight_eye");
		register(18, "frost_armor");
		register(19, "shadow_step");
		register(20, "taunt_banner");
		register(21, "falling_ice");
		register(22, "flash_trap");
		register(23, "holy_cannon");
		register(24, "holy_blessing");
		register(25, "nature_burst");
		register(26, "arcane_flight");
		register(27, "feather_fall");
		register(28, "water_stride");
		register(29, "craftsman_blessing");
		register(30, "mending_rain");
		register(31, "ore_sense");
		register(32, "arcane_sight");
		register(33, "arcane_orb");
		int kind = 34;
		for (NatureAttackSpells.NatureAttackSpell spell : NatureAttackSpells.all()) {
			CUSTOM_KINDS.put(spell.id().toString(), kind);
			register(kind, spell.path());
			kind++;
		}
		CUSTOM_KINDS.put("aozhe:nature_domain", kind);
		register(kind, "nature_domain");
	}

	private SpellIcons() {
	}

	private static void register(int kind, String name) {
		TEXTURE[kind] = Identifier.fromNamespaceAndPath("aozhe", "textures/gui/spell_" + name + ".png");
		TEXTURE_16[kind] = Identifier.fromNamespaceAndPath("aozhe", "textures/gui/spell_" + name + "_16.png");
	}

	static int kindOf(String spellId) {
		if (spellId == null || spellId.isEmpty()) {
			return 0;
		}
		Integer custom = CUSTOM_KINDS.get(spellId);
		if (custom != null) {
			return custom;
		}
		if (spellId.endsWith("rejuvenation")) {
			return 1;
		}
		if (spellId.endsWith("blade")) {
			return 2;
		}
		if (spellId.endsWith("thunder")) {
			return 3;
		}
		if (spellId.endsWith("paladin_shield")) {
			return 4;
		}
		if (spellId.endsWith("ice_hammer")) {
			return 6;
		}
		if (spellId.endsWith("vines")) {
			return 7;
		}
		if (spellId.endsWith("thorns_skin")) {
			return 8;
		}
		if (spellId.endsWith("wind_step")) {
			return 9;
		}
		if (spellId.endsWith("fire_oil")) {
			return 10;
		}
		if (spellId.endsWith("stone_wall")) {
			return 11;
		}
		if (spellId.endsWith("purify")) {
			return 12;
		}
		if (spellId.endsWith("shock_arrow")) {
			return 13;
		}
		if (spellId.endsWith("frost_trap")) {
			return 14;
		}
		if (spellId.endsWith("thunder_spear")) {
			return 15;
		}
		if (spellId.endsWith("mirror_reflection")) {
			return 16;
		}
		if (spellId.endsWith("insight_eye")) {
			return 17;
		}
		if (spellId.endsWith("frost_armor")) {
			return 18;
		}
		if (spellId.endsWith("shadow_step")) {
			return 19;
		}
		if (spellId.endsWith("taunt_banner")) {
			return 20;
		}
		if (spellId.endsWith("falling_ice")) {
			return 21;
		}
		if (spellId.endsWith("flash_trap")) {
			return 22;
		}
		if (spellId.endsWith("holy_cannon")) {
			return 23;
		}
		if (spellId.endsWith("holy_blessing")) {
			return 24;
		}
		if (spellId.endsWith("nature_burst")) {
			return 25;
		}
		if (spellId.endsWith("arcane_flight")) {
			return 26;
		}
		if (spellId.endsWith("feather_fall")) {
			return 27;
		}
		if (spellId.endsWith("water_stride")) {
			return 28;
		}
		if (spellId.endsWith("craftsman_blessing")) {
			return 29;
		}
		if (spellId.endsWith("mending_rain")) {
			return 30;
		}
		if (spellId.endsWith("ore_sense")) {
			return 31;
		}
		if (spellId.endsWith("arcane_sight")) {
			return 32;
		}
		if (spellId.endsWith("arcane_orb")) {
			return 33;
		}
		return 5;
	}



	/** 内置图标：scale=2 用 32×32 贴图绘 32px；scale=1（HUD）用 16×16 版本绘 16px。 */
	static void draw(GuiGraphicsExtractor graphics, int kind, int x, int y, int scale) {
		if (kind <= 0 || kind >= TEXTURE.length) {
			return;
		}
		int s = Math.max(1, scale);
		Identifier texture = s <= 1 ? TEXTURE_16[kind] : TEXTURE[kind];
		if (texture == null) {
			return;
		}
		// 26.3 blit(Identifier, x0, y0, x1, y1, u0, u1, v0, v1)：整数是绝对矩形，浮点顺序为 u0,u1,v0,v1
		graphics.blit(texture, x, y, x + 16 * s, y + 16 * s, 0.0F, 1.0F, 0.0F, 1.0F);
	}

	/** 优先使用通过 AozheClientApi 注册的自定义图标；未注册则回退到内置图标；异常回退，避免整屏崩溃。 */
	static void drawFor(String spellId, GuiGraphicsExtractor graphics, int fallbackKind, int x, int y, int scale) {
		SpellIconRenderer custom = null;
		try {
			custom = AozheClientApi.getSpellIcon(spellId);
		} catch (RuntimeException ignored) {
		}
		if (custom != null) {
			try {
				custom.draw(graphics, x, y, scale);
				return;
			} catch (RuntimeException ex) {
				com.zeroday.aozhe.AozheMod.LOGGER.error("Custom spell icon for {} failed: {}", spellId, ex.toString());
			}
		}
		draw(graphics, fallbackKind, x, y, scale);
	}
}
