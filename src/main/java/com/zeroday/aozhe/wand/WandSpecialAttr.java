package com.zeroday.aozhe.wand;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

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

	/** 新法杖随机池（23 条）。 */
	public static final String[] POOL = {
			ROAR, BLOOD_PACT, ELEMENT_ROTATION, CHARGED_ROAR, GLIMMER_FOCUS, XP_CHANT, QUICK_COMBO, ELEMENT_MARK,
			LOW_COST_ECHO, STEADY_CAST, LIGHT_RUNE, SAVE_GLIMMER, MANA_TUNE, KILL_MANA, HIT_MANA, CD_SHRINK,
			SWIFT_PROJECTILE, KNOCKBACK, DURATION_EXTEND, HEAL_INCREASE, CHARGE_SPEED, XP_GAIN, FALL_GUARD
	};

	public static final Set<String> NEW_ATTRS = Set.of(
			ROAR, BLOOD_PACT, ELEMENT_ROTATION, CHARGED_ROAR, GLIMMER_FOCUS, XP_CHANT, QUICK_COMBO, ELEMENT_MARK,
			LOW_COST_ECHO, STEADY_CAST, LIGHT_RUNE, SAVE_GLIMMER, MANA_TUNE, KILL_MANA, HIT_MANA, CD_SHRINK,
			SWIFT_PROJECTILE, KNOCKBACK, DURATION_EXTEND, HEAL_INCREASE, CHARGE_SPEED, XP_GAIN, FALL_GUARD, ICE_ICE_ICE, NATURE_BLESSING
	);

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
			default -> 1.0;
		};
	}

	public String translationKey() {
		return "wand_attr.aozhe." + id;
	}

	public String descriptionKey() {
		return "wand_attr.aozhe." + id + ".desc";
	}
}
