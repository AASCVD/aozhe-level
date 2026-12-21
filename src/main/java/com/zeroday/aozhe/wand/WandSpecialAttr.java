package com.zeroday.aozhe.wand;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 法杖特殊属性：旧版 6 条（spell_power/mana_cost/cooldown/cast_speed/heal/blade）保留兼容，
 * 新随机池为需求给出的 23 条特殊属性（固定数值，不随品质档位放大）。
 */
public record WandSpecialAttr(String id, double value) {
	// ---- 旧版 6 条（仅旧存档法杖使用，继续生效） ----
	public static final String SPELL_POWER = "spell_power";
	public static final String MANA_COST = "mana_cost";
	public static final String COOLDOWN = "cooldown";
	public static final String CAST_SPEED = "cast_speed";
	public static final String HEAL = "heal";
	public static final String BLADE = "blade";

	// ---- 新版 23 条特殊属性 ----
	public static final String ROAR = "roar";
	public static final String BLOOD_PACT = "blood_pact";
	public static final String ELEMENT_ROTATION = "element_rotation";
	public static final String CHARGED_ROAR = "charged_roar";
	public static final String GLIMMER_FOCUS = "glimmer_focus";
	public static final String XP_CHANT = "xp_chant";
	public static final String QUICK_COMBO = "quick_combo";
	public static final String ELEMENT_MARK = "element_mark";
	public static final String LOW_COST_ECHO = "low_cost_echo";
	public static final String STEADY_CAST = "steady_cast";
	public static final String LIGHT_RUNE = "light_rune";
	public static final String SAVE_GLIMMER = "save_glimmer";
	public static final String MANA_TUNE = "mana_tune";
	public static final String KILL_MANA = "kill_mana";
	public static final String HIT_MANA = "hit_mana";
	public static final String CD_SHRINK = "cd_shrink";
	public static final String SWIFT_PROJECTILE = "swift_projectile";
	public static final String KNOCKBACK = "knockback";
	public static final String DURATION_EXTEND = "duration_extend";
	public static final String HEAL_INCREASE = "heal_increase";
	public static final String CHARGE_SPEED = "charge_speed";
	public static final String XP_GAIN = "xp_gain";
	public static final String FALL_GUARD = "fall_guard";
	/** 极冰法杖专属词条“冰冰冰”：冰元素法术伤害提高 30% + 40 点（任何品质自带）。 */
	public static final String ICE_ICE_ICE = "ice_ice_ice";
	public static final double ICE_ICE_ICE_FLAT = 40.0;
	/** 自然法杖专属词条“自然祝福”：自然元素技能效果与伤害提高 20%（全品质自带），火/地狱元素技能伤害 -50%。 */
	public static final String NATURE_BLESSING = "nature_blessing";
	public static final double NATURE_BLESSING_BASE = 20.0;
	public static final double NATURE_BLESSING_FIRE_HELL_MULTIPLIER = 0.5;

	// ---- 扩展词条（177 条，分12个数值族；同类只取最高阶生效，单族有上限，防止200条叠加超模） ----
	public static final String EXT_PREFIX = "xa_";
	public static final String FAM_DMG = "dmg";
	public static final String FAM_HEAL = "heal";
	public static final String FAM_DURATION = "duration";
	public static final String FAM_AREA = "area";
	public static final String FAM_CD = "cd";
	public static final String FAM_MANA = "mana";
	public static final String FAM_CHARGE = "charge";
	public static final String FAM_SWIFT = "swift";
	public static final String FAM_LOWHP = "lowhp";
	public static final String FAM_HIGHP = "highhp";
	public static final String FAM_KILLMANA = "killmana";
	public static final String FAM_LOWMANA = "lowmana";
	public static final String[] EXT_FAMILIES = {
			FAM_DMG, FAM_HEAL, FAM_DURATION, FAM_AREA, FAM_CD, FAM_MANA,
			FAM_CHARGE, FAM_SWIFT, FAM_LOWHP, FAM_HIGHP, FAM_KILLMANA, FAM_LOWMANA
	};
	/** 每阶数值（百分比或回蓝百分比）。 */
	private static final double[] EXT_RATES = {0.5, 0.5, 0.6, 0.5, 0.4, 0.5, 0.7, 0.8, 0.6, 0.5, 0.08, 0.6};
	/** 单族叠加上限（按最高阶取值，不超过该上限）。 */
	public static final double[] EXT_CAPS = {7.5, 7.5, 9.0, 7.5, 6.0, 7.5, 10.5, 12.0, 9.0, 7.5, 1.2, 7.2};
	private static final int[] EXT_TIERS = {15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 12};

	private static final String[] BASE_POOL = {
			ROAR, BLOOD_PACT, ELEMENT_ROTATION, CHARGED_ROAR, GLIMMER_FOCUS, XP_CHANT, QUICK_COMBO, ELEMENT_MARK,
			LOW_COST_ECHO, STEADY_CAST, LIGHT_RUNE, SAVE_GLIMMER, MANA_TUNE, KILL_MANA, HIT_MANA, CD_SHRINK,
			SWIFT_PROJECTILE, KNOCKBACK, DURATION_EXTEND, HEAL_INCREASE, CHARGE_SPEED, XP_GAIN, FALL_GUARD
	};

	/** 新法杖随机池（原23条 + 扩展177条 = 200条）。 */
	public static final String[] POOL = buildPool();
	public static final int BASE_COUNT = BASE_POOL.length;
	public static final int EXTENDED_COUNT = 177;
	public static final int TOTAL_COUNT = 200;

	public static final Set<String> NEW_ATTRS = buildNewAttrs();

	private static String[] buildPool() {
		List<String> list = new ArrayList<>();
		Collections.addAll(list, BASE_POOL);
		for (int f = 0; f < EXT_FAMILIES.length; f++) {
			for (int tier = 1; tier <= EXT_TIERS[f]; tier++) {
				list.add(EXT_PREFIX + EXT_FAMILIES[f] + "_" + tier);
			}
		}
		return list.toArray(new String[0]);
	}

	private static Set<String> buildNewAttrs() {
		LinkedHashSet<String> set = new LinkedHashSet<>(java.util.Arrays.asList(POOL));
		set.add(ICE_ICE_ICE);
		set.add(NATURE_BLESSING);
		return Collections.unmodifiableSet(set);
	}

	public static boolean isExtended(String id) {
		return id != null && id.startsWith(EXT_PREFIX);
	}

	public static int extendedFamilyIndex(String id) {
		if (!isExtended(id)) {
			return -1;
		}
		int cut = id.lastIndexOf('_');
		if (cut <= EXT_PREFIX.length()) {
			return -1;
		}
		String family = id.substring(EXT_PREFIX.length(), cut);
		for (int i = 0; i < EXT_FAMILIES.length; i++) {
			if (EXT_FAMILIES[i].equals(family)) {
				return i;
			}
		}
		return -1;
	}

	public static int extendedTier(String id) {
		int idx = extendedFamilyIndex(id);
		if (idx < 0) {
			return 0;
		}
		try {
			return Math.max(1, Math.min(EXT_TIERS[idx], Integer.parseInt(id.substring(id.lastIndexOf('_') + 1))));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	public static String extendedTierRoman(int tier) {
		String[] roman = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV"};
		return roman[Math.max(1, Math.min(15, tier)) - 1];
	}

	public static double extendedFamilyCap(String family) {
		for (int i = 0; i < EXT_FAMILIES.length; i++) {
			if (EXT_FAMILIES[i].equals(family)) {
				return EXT_CAPS[i];
			}
		}
		return 0.0;
	}

	public static final Codec<WandSpecialAttr> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("id").forGetter(WandSpecialAttr::id),
			Codec.DOUBLE.fieldOf("value").forGetter(WandSpecialAttr::value)
	).apply(instance, WandSpecialAttr::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, WandSpecialAttr> STREAM_CODEC = StreamCodec.of(
			(buf, attr) -> {
				buf.writeUtf(attr.id());
				buf.writeDouble(attr.value());
			},
			buf -> new WandSpecialAttr(buf.readUtf(), buf.readDouble()));

	public static double defaultValue(String id) {
		return switch (id) {
			case ROAR -> 20.0;
			case BLOOD_PACT -> 20.0;
			case ELEMENT_ROTATION -> 15.0;
			case CHARGED_ROAR -> 20.0;
			case GLIMMER_FOCUS -> 5.0;
			case XP_CHANT -> 18.0;
			case QUICK_COMBO -> 4.0;
			case ELEMENT_MARK -> 3.0;
			case LOW_COST_ECHO -> 4.0;
			case STEADY_CAST -> 5.0;
			case LIGHT_RUNE -> 3.0;
			case SAVE_GLIMMER -> 5.0;
			case MANA_TUNE -> 1.0;
			case KILL_MANA -> 3.0;
			case HIT_MANA -> 0.5;
			case CD_SHRINK -> 4.0;
			case SWIFT_PROJECTILE -> 5.0;
			case KNOCKBACK -> 5.0;
			case DURATION_EXTEND -> 3.0;
			case HEAL_INCREASE -> 3.0;
			case CHARGE_SPEED -> 5.0;
			case XP_GAIN -> 2.0;
			case FALL_GUARD -> 5.0;
			case ICE_ICE_ICE -> 30.0;
			case NATURE_BLESSING -> 20.0;
			default -> {
				int idx = extendedFamilyIndex(id);
				int tier = extendedTier(id);
				yield idx >= 0 && tier > 0 ? EXT_RATES[idx] * tier : 0.0;
			}
		};
	}

	public String translationKey() {
		return "wand_attr.aozhe." + id;
	}

	public String descriptionKey() {
		return "wand_attr.aozhe." + id + ".desc";
	}
}
