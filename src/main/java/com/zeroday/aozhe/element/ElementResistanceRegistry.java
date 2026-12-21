package com.zeroday.aozhe.element;

import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.entity.AozheIceDemonEntities;
import com.zeroday.aozhe.entity.AozheNatureEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * 元素伤害抗性注册表：
 * 抗性百分比 r 表示受到该元素伤害的倍率 = 1 - r/100；正数减伤，负数增伤（-70 即受到 170% 伤害）。
 * 默认按实体类型注册；查询时按实体类型读取（同一 EntityType 的所有个体共享）。
 */
public final class ElementResistanceRegistry {
	private static final Map<EntityType<?>, Map<AozheElement, Double>> TYPE_RESISTANCES = new HashMap<>();

	static {
		// 冰魔：水 90%、自然 20%、火 -70%、地狱 -70%
		register(AozheIceDemonEntities.ICE_DEMON, AozheElement.WATER, 90.0);
		register(AozheIceDemonEntities.ICE_DEMON, AozheElement.NATURE, 20.0);
		register(AozheIceDemonEntities.ICE_DEMON, AozheElement.FIRE, -70.0);
		register(AozheIceDemonEntities.ICE_DEMON, AozheElement.HELL, -70.0);
		// 自然精灵：自然 90%、冰 -30%、火 -80%、地狱 -80%
		register(AozheNatureEntities.NATURE_SPIRIT, AozheElement.NATURE, 90.0);
		register(AozheNatureEntities.NATURE_SPIRIT, AozheElement.ICE, -30.0);
		register(AozheNatureEntities.NATURE_SPIRIT, AozheElement.FIRE, -80.0);
		register(AozheNatureEntities.NATURE_SPIRIT, AozheElement.HELL, -80.0);
	}

	private ElementResistanceRegistry() {
	}

	public static synchronized void register(EntityType<?> type, AozheElement element, double resistancePercent) {
		if (type == null || element == null) {
			throw new IllegalArgumentException("entity type and element must not be null");
		}
		TYPE_RESISTANCES.computeIfAbsent(type, key -> new HashMap<>()).put(element, Math.max(-100.0, Math.min(100.0, resistancePercent)));
	}

	public static synchronized double getResistance(LivingEntity entity, AozheElement element) {
		if (entity == null || element == null) {
			return 0.0;
		}
		Map<AozheElement, Double> map = TYPE_RESISTANCES.get(entity.getType());
		if (map == null) {
			return 0.0;
		}
		Double value = map.get(element);
		return value == null ? 0.0 : value;
	}

	/** 按目标元素抗性与元素克制关系缩放伤害：抗性乘区 × 对立表乘区（克制 1.5 / 被克 0.75 / 其他 1.0），结果下限 0。 */
	public static double modifyDamage(LivingEntity target, AozheElement element, double damage) {
		if (target == null || element == null || damage <= 0.0) {
			return Math.max(0.0, damage);
		}
		double resistance = getResistance(target, element);
		double relation = ElementOpposition.multiplierAgainstEntity(element, target);
		if (resistance == 0.0 && relation == 1.0) {
			return damage;
		}
		double multiplier = (1.0 - resistance / 100.0) * relation;
		if (target instanceof net.minecraft.world.entity.player.Player player) {
			multiplier *= 1.0 - com.zeroday.aozhe.armor.ArmorQualitySystem.elementalResistFraction(player);
		}
		return Math.max(0.0, damage * multiplier);
	}

	/** 按法术 id 的元素归属缩放伤害；未归类法术原样返回。 */
	public static double modifySpellDamage(LivingEntity target, net.minecraft.resources.Identifier spellId, double damage) {
		AozheElement element = ElementRegistry.getSpellElement(spellId);
		return element == null ? damage : modifyDamage(target, element, damage);
	}
}
