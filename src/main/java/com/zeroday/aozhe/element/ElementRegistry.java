package com.zeroday.aozhe.element;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.spell.BladeSpell;
import com.zeroday.aozhe.spell.FireOilSpell;
import com.zeroday.aozhe.spell.FallingIceSpell;
import com.zeroday.aozhe.spell.FrostArmorSpell;
import com.zeroday.aozhe.spell.FrostTrapSpell;
import com.zeroday.aozhe.spell.IceHammerSpell;
import com.zeroday.aozhe.spell.InsightEyeSpell;
import com.zeroday.aozhe.spell.MirrorReflectionSpell;
import com.zeroday.aozhe.spell.NatureBurstSpell;
import com.zeroday.aozhe.spell.PaladinShieldSpell;
import com.zeroday.aozhe.spell.PurifySpell;
import com.zeroday.aozhe.spell.RejuvenationSpell;
import com.zeroday.aozhe.spell.ShadowStepSpell;
import com.zeroday.aozhe.spell.ShockArrowSpell;
import com.zeroday.aozhe.spell.StoneWallSpell;
import com.zeroday.aozhe.spell.ThornsSkinSpell;
import com.zeroday.aozhe.spell.ThunderSpearSpell;
import com.zeroday.aozhe.spell.ThunderSpell;
import com.zeroday.aozhe.spell.VineFieldSpell;
import com.zeroday.aozhe.spell.WindStepSpell;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 元素归属注册：
 * - 法术 -> 元素（内置现有法术归类 + 其他模组注册/覆盖）；
 * - 实体类型 -> 默认元素（其他模组设计元素生物时注册，实体逐个覆盖由 AozheAttachments.MOB_ELEMENT 持久化）。
 */
public final class ElementRegistry {
	private static final Map<Identifier, AozheElement> SPELL_ELEMENTS = new LinkedHashMap<>();
	private static final Map<EntityType<?>, AozheElement> ENTITY_TYPE_ELEMENTS = new LinkedHashMap<>();

	static {
		// ===== 现有法术元素归类 =====
		mapSpell(RejuvenationSpell.ID, AozheElement.NATURE);
		mapSpell(NatureBurstSpell.ID, AozheElement.NATURE);
		mapSpell(ThunderSpell.ID, AozheElement.NATURE);
		mapSpell(VineFieldSpell.ID, AozheElement.NATURE);
		mapSpell(WindStepSpell.ID, AozheElement.NATURE);
		mapSpell(StoneWallSpell.ID, AozheElement.NATURE);
		mapSpell(ShockArrowSpell.ID, AozheElement.NATURE);
		mapSpell(IceHammerSpell.ID, AozheElement.ICE);
		mapSpell(FrostTrapSpell.ID, AozheElement.ICE);
		mapSpell(FrostArmorSpell.ID, AozheElement.ICE);
		mapSpell(FallingIceSpell.ID, AozheElement.ICE);
		mapSpell(FireOilSpell.ID, AozheElement.FIRE);
		mapSpell(MirrorReflectionSpell.ID, AozheElement.WATER);
		mapSpell(ShadowStepSpell.ID, AozheElement.SHADOW);
		mapSpell(PaladinShieldSpell.ID, AozheElement.LIGHT);
		mapSpell(PurifySpell.ID, AozheElement.LIGHT);
		mapSpell(InsightEyeSpell.ID, AozheElement.LIGHT);
		mapSpell(ThornsSkinSpell.ID, AozheElement.POISON);
		mapSpell(ThunderSpearSpell.ID, AozheElement.LIGHTNING);
		// blade（剑刃）无元素，不注册（保留扩展能力）
		// 未归类（保留给未来设计/扩展）：taunt_banner 等
		// 内置实体默认元素：冰魔 = 冰
		registerEntityTypeElement(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON, AozheElement.ICE);
		// 内置实体默认元素：自然精灵 = 自然
		registerEntityTypeElement(com.zeroday.aozhe.entity.AozheNatureEntities.NATURE_SPIRIT, AozheElement.NATURE);
	}

	private ElementRegistry() {
	}

	private static void mapSpell(Identifier spellId, AozheElement element) {
		SPELL_ELEMENTS.put(spellId, element);
	}

	public static synchronized void registerSpellElement(Identifier spellId, AozheElement element) {
		if (spellId == null) {
			throw new IllegalArgumentException("spellId must not be null");
		}
		if (element == null) {
			SPELL_ELEMENTS.remove(spellId);
		} else {
			SPELL_ELEMENTS.put(spellId, element);
		}
	}

	public static synchronized AozheElement getSpellElement(Identifier spellId) {
		return spellId == null ? null : SPELL_ELEMENTS.get(spellId);
	}

	public static synchronized Map<Identifier, AozheElement> getSpellElements() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(SPELL_ELEMENTS));
	}

	public static synchronized void registerEntityTypeElement(EntityType<?> type, AozheElement element) {
		if (type == null) {
			throw new IllegalArgumentException("entity type must not be null");
		}
		if (element == null) {
			ENTITY_TYPE_ELEMENTS.remove(type);
		} else {
			ENTITY_TYPE_ELEMENTS.put(type, element);
		}
	}

	public static synchronized AozheElement getDefaultEntityElement(EntityType<?> type) {
		return type == null ? null : ENTITY_TYPE_ELEMENTS.get(type);
	}

	public static synchronized Map<EntityType<?>, AozheElement> getEntityTypeElements() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(ENTITY_TYPE_ELEMENTS));
	}
}
