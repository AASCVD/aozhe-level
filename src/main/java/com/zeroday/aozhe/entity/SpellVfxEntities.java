package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** 自绘法术特效实体类型：治疗光环、剑刃、命中爆裂、以及客户端本地吟唱光环（两种法术）。 */
public final class SpellVfxEntities {
	public static final EntityType<SpellVfxEntity> HEAL_VFX = register("heal_vfx");
	public static final EntityType<SpellVfxEntity> BLADE_VFX = register("blade_vfx");
	public static final EntityType<SpellVfxEntity> HIT_VFX = register("hit_vfx");
	public static final EntityType<SpellVfxEntity> CHANT_HEAL_VFX = register("chant_heal_vfx");
	public static final EntityType<SpellVfxEntity> CHANT_BLADE_VFX = register("chant_blade_vfx");
	public static final EntityType<SpellVfxEntity> THUNDER_VFX = register("thunder_vfx");
	public static final EntityType<SpellVfxEntity> SHIELD_VFX = register("shield_vfx");
	public static final EntityType<SpellVfxEntity> ICE_FIELD_VFX = register("ice_field_vfx");
	public static final EntityType<SpellVfxEntity> VINE_FIELD_VFX = register("vine_field_vfx");
	public static final EntityType<SpellVfxEntity> THORNS_VFX = register("thorns_vfx");
	public static final EntityType<SpellVfxEntity> WIND_STEP_VFX = register("wind_step_vfx");
	public static final EntityType<SpellVfxEntity> FIRE_OIL_VFX = register("fire_oil_vfx");
	public static final EntityType<SpellVfxEntity> SHOCK_ARROW_VFX = register("shock_arrow_vfx");
	public static final EntityType<SpellVfxEntity> FROST_CHILL_VFX = register("frost_chill_vfx");
	public static final EntityType<SpellVfxEntity> THUNDER_SPEAR_VFX = register("thunder_spear_vfx");
	public static final EntityType<SpellVfxEntity> THUNDER_CHAIN_VFX = register("thunder_chain_vfx");
	public static final EntityType<SpellVfxEntity> THUNDER_CHAIN_STRIKE_VFX = register("thunder_chain_strike_vfx");
	public static final EntityType<SpellVfxEntity> FROST_BURST_VFX = register("frost_burst_vfx");
	public static final EntityType<SpellVfxEntity> STONE_WALL_VFX = register("stone_wall_vfx");
	public static final EntityType<SpellVfxEntity> MIRROR_SHIELD_VFX = register("mirror_shield_vfx");
	public static final EntityType<SpellVfxEntity> MIRROR_BURST_VFX = register("mirror_burst_vfx");
	public static final EntityType<SpellVfxEntity> REVEALED_TRAP_VFX = register("revealed_trap_vfx");
	public static final EntityType<SpellVfxEntity> INSIGHT_EYE_VFX = register("insight_eye_vfx");
	public static final EntityType<SpellVfxEntity> FROST_ARMOR_VFX = register("frost_armor_vfx");
	public static final EntityType<SpellVfxEntity> FROST_ARMOR_TRIGGER_VFX = register("frost_armor_trigger_vfx");
	public static final EntityType<SpellVfxEntity> SHADOW_STEP_VFX = register("shadow_step_vfx");
	public static final EntityType<SpellVfxEntity> BANNER_BURST_VFX = register("banner_burst_vfx");
	public static final EntityType<SpellVfxEntity> FALLING_ICE_VFX = register("falling_ice_vfx");
	/** 公会领地保护罩边界（type 29）：vfxStyle 同步领地半边长（格），由 GuildManager 维护。 */
	public static final EntityType<SpellVfxEntity> GUILD_SHIELD_VFX = register("guild_shield_vfx");
	/** 圣光炮粗激光（type 30）：vfxStyle = 射程*2 + 模式(0=1秒立即释放,1=持续引导)。 */
	public static final EntityType<SpellVfxEntity> HOLY_BEAM_VFX = register("holy_beam_vfx");
	/** 圣光福照治疗球（type 31）：持续 10 秒的金色治疗光球与法阵。 */
	public static final EntityType<SpellVfxEntity> HOLY_BLESSING_VFX = register("holy_blessing_vfx");
	/** 自然小球（type 32）：vfxStyle 0=飞行绿球，1=命中绿色爆炸。 */
	public static final EntityType<SpellVfxEntity> NATURE_ORB_VFX = register("nature_orb_vfx");
	/** 奥能大球（type 33）：vfxStyle >= 0 为飞行/蓄力球（数值=充能百分比），<0 为爆炸（-(chargePercent+2)）。 */
	public static final EntityType<SpellVfxEntity> ARCANE_ORB_VFX = register("arcane_orb_vfx");
	/** 自然攻击法术特效（type 34）：style<0 藤蔓/叶刃射线 -(变体+1)；style>0 落点绽放 变体*100+半径。 */
	public static final EntityType<SpellVfxEntity> NATURE_ATTACK_VFX = register("nature_attack_vfx");
	/** 史诗·自然领域大法阵（type 35）：style 0=60格吟唱法阵，1=100格天空领域，2=缓慢淡出。 */
	public static final EntityType<SpellVfxEntity> NATURE_DOMAIN_VFX = register("nature_domain_vfx");

	private SpellVfxEntities() {
	}

	private static EntityType<SpellVfxEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<SpellVfxEntity> type = EntityType.Builder.<SpellVfxEntity>of(SpellVfxEntity::new, MobCategory.MISC)
				.sized(1.0F, 1.0F)
				.noSave()
				.noSummon()
				.clientTrackingRange(16)
				.updateInterval(1)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
	}

	/** 1=治疗 2=剑刃 3=命中 0=未知。 */
	public static int kindOf(EntityType<?> type) {
		if (type == HEAL_VFX || type == CHANT_HEAL_VFX) {
			return 1;
		}
		if (type == BLADE_VFX || type == CHANT_BLADE_VFX) {
			return 2;
		}
		if (type == HIT_VFX) {
			return 3;
		}
		if (type == THUNDER_VFX) {
			return 4;
		}
		if (type == SHIELD_VFX) {
			return 5;
		}
		if (type == ICE_FIELD_VFX) {
			return 6;
		}
		if (type == VINE_FIELD_VFX) {
			return 7;
		}
		if (type == THORNS_VFX) {
			return 8;
		}
		if (type == WIND_STEP_VFX) {
			return 9;
		}
		if (type == FIRE_OIL_VFX) {
			return 10;
		}
		if (type == SHOCK_ARROW_VFX) {
			return 13;
		}
		if (type == FROST_CHILL_VFX) {
			return 14;
		}
		if (type == THUNDER_SPEAR_VFX) {
			return 15;
		}
		if (type == THUNDER_CHAIN_VFX) {
			return 16;
		}
		if (type == THUNDER_CHAIN_STRIKE_VFX) {
			return 17;
		}
		if (type == FROST_BURST_VFX) {
			return 18;
		}
		if (type == STONE_WALL_VFX) {
			return 19;
		}
		if (type == MIRROR_SHIELD_VFX) {
			return 20;
		}
		if (type == MIRROR_BURST_VFX) {
			return 21;
		}
		if (type == REVEALED_TRAP_VFX) {
			return 22;
		}
		if (type == INSIGHT_EYE_VFX) {
			return 23;
		}
		if (type == FROST_ARMOR_VFX) {
			return 24;
		}
		if (type == FROST_ARMOR_TRIGGER_VFX) {
			return 25;
		}
		if (type == SHADOW_STEP_VFX) {
			return 26;
		}
		if (type == BANNER_BURST_VFX) {
			return 27;
		}
		if (type == FALLING_ICE_VFX) {
			return 28;
		}
		if (type == GUILD_SHIELD_VFX) {
			return 29;
		}
		if (type == HOLY_BEAM_VFX) {
			return 30;
		}
		if (type == HOLY_BLESSING_VFX) {
			return 31;
		}
		if (type == NATURE_ORB_VFX) {
			return 32;
		}
		if (type == ARCANE_ORB_VFX) {
			return 33;
		}
		if (type == NATURE_ATTACK_VFX) {
			return 34;
		}
		if (type == NATURE_DOMAIN_VFX) {
			return 35;
		}
		return 0;
	}

	public static boolean isChant(EntityType<?> type) {
		return type == CHANT_HEAL_VFX || type == CHANT_BLADE_VFX;
	}
}
