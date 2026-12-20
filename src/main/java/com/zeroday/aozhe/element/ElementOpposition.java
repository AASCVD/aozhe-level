package com.zeroday.aozhe.element;

import com.zeroday.aozhe.api.AozheApi;
import com.zeroday.aozhe.api.AozheElement;
import net.minecraft.world.entity.LivingEntity;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 元素对立/克制表（开放 API）：有向边 A → B 表示 A 克制 B。
 * 克制方伤害 ×1.5；被克方伤害 ×0.75；同系、无关或无目标元素 ×1.0。
 * 与 ElementResistanceRegistry 的元素抗性乘区独立相乘。
 */
public final class ElementOpposition {
	public static final double ADVANTAGE_MULTIPLIER = 1.5;
	public static final double DISADVANTAGE_MULTIPLIER = 0.75;
	private static final Map<AozheElement, Set<AozheElement>> COUNTERS = new LinkedHashMap<>();

	static {
		// 古典循环：自然克土、土克水、水克火、火克金、金克自然
		define(AozheElement.NATURE, AozheElement.EARTH);
		define(AozheElement.EARTH, AozheElement.WATER);
		define(AozheElement.WATER, AozheElement.FIRE);
		define(AozheElement.FIRE, AozheElement.METAL);
		define(AozheElement.METAL, AozheElement.NATURE);
		// 光暗/生死循环
		define(AozheElement.LIGHT, AozheElement.SHADOW);
		define(AozheElement.SHADOW, AozheElement.DEATH);
		define(AozheElement.DEATH, AozheElement.HELL);
		define(AozheElement.HELL, AozheElement.HEAVEN);
		define(AozheElement.HEAVEN, AozheElement.LIGHT);
		// 冰风雷毒腐循环
		define(AozheElement.ICE, AozheElement.WIND);
		define(AozheElement.WIND, AozheElement.LIGHTNING);
		define(AozheElement.LIGHTNING, AozheElement.POISON);
		define(AozheElement.POISON, AozheElement.CORRUPTION);
		define(AozheElement.CORRUPTION, AozheElement.ICE);
		// 第二组交叉克制（保持每个元素克制 2 种、被 2 种克制）
		define(AozheElement.NATURE, AozheElement.POISON);
		define(AozheElement.POISON, AozheElement.WATER);
		define(AozheElement.WATER, AozheElement.ICE);
		define(AozheElement.ICE, AozheElement.METAL);
		define(AozheElement.METAL, AozheElement.EARTH);
		define(AozheElement.EARTH, AozheElement.WIND);
		define(AozheElement.WIND, AozheElement.FIRE);
		define(AozheElement.FIRE, AozheElement.LIGHT);
		define(AozheElement.LIGHT, AozheElement.CORRUPTION);
		define(AozheElement.CORRUPTION, AozheElement.SHADOW);
		define(AozheElement.SHADOW, AozheElement.HEAVEN);
		define(AozheElement.HEAVEN, AozheElement.NATURE);
		define(AozheElement.DEATH, AozheElement.LIGHTNING);
		define(AozheElement.LIGHTNING, AozheElement.HELL);
		define(AozheElement.HELL, AozheElement.DEATH);
	}

	private ElementOpposition() {
	}

	private static void define(AozheElement attacker, AozheElement defender) {
		if (attacker == null || defender == null || attacker == defender) {
			return;
		}
		COUNTERS.computeIfAbsent(attacker, k -> new LinkedHashSet<>()).add(defender);
	}

	/** 注册/声明“attacker 克制 defender”。可重复调用；A==B 或 null 忽略。 */
	public static synchronized void registerCounter(AozheElement attacker, AozheElement defender) {
		define(attacker, defender);
	}

	/** 移除一条克制关系；返回是否存在并被移除。 */
	public static synchronized boolean removeCounter(AozheElement attacker, AozheElement defender) {
		if (attacker == null || defender == null) {
			return false;
		}
		Set<AozheElement> set = COUNTERS.get(attacker);
		return set != null && set.remove(defender);
	}

	/** attacker 是否克制 defender。 */
	public static synchronized boolean counters(AozheElement attacker, AozheElement defender) {
		if (attacker == null || defender == null || attacker == defender) {
			return false;
		}
		Set<AozheElement> set = COUNTERS.get(attacker);
		return set != null && set.contains(defender);
	}

	/** 该元素克制的全部目标（只读快照）。 */
	public static synchronized Set<AozheElement> counteredElements(AozheElement attacker) {
		if (attacker == null) {
			return Collections.emptySet();
		}
		Set<AozheElement> set = COUNTERS.get(attacker);
		return set == null ? Collections.emptySet() : Collections.unmodifiableSet(new LinkedHashSet<>(set));
	}

	/** 克制该元素的全部来源（谁克制它，只读快照）。 */
	public static synchronized Set<AozheElement> counteringElements(AozheElement defender) {
		Set<AozheElement> result = new LinkedHashSet<>();
		if (defender == null) {
			return Collections.emptySet();
		}
		for (Map.Entry<AozheElement, Set<AozheElement>> entry : COUNTERS.entrySet()) {
			if (entry.getValue().contains(defender)) {
				result.add(entry.getKey());
			}
		}
		return Collections.unmodifiableSet(result);
	}

	/** 攻防元素倍率：攻方克制守方 ×1.5；攻方被守方克制 ×0.75；其余 ×1.0。 */
	public static synchronized double multiplier(AozheElement attacker, AozheElement defender) {
		if (attacker == null || defender == null || attacker == defender) {
			return 1.0;
		}
		if (counters(attacker, defender)) {
			return ADVANTAGE_MULTIPLIER;
		}
		if (counters(defender, attacker)) {
			return DISADVANTAGE_MULTIPLIER;
		}
		return 1.0;
	}

	/** 攻方元素对实体当前元素（个体覆盖优先，其次实体类型默认元素）的倍率。 */
	public static double multiplierAgainstEntity(AozheElement attacker, LivingEntity target) {
		if (attacker == null || target == null) {
			return 1.0;
		}
		AozheElement defender = AozheApi.getEntityElement(target);
		return multiplier(attacker, defender);
	}

	/** 全部关系只读快照（攻击方 -> 被克方集合）。 */
	public static synchronized Map<AozheElement, Set<AozheElement>> all() {
		Map<AozheElement, Set<AozheElement>> copy = new LinkedHashMap<>();
		for (Map.Entry<AozheElement, Set<AozheElement>> entry : COUNTERS.entrySet()) {
			copy.put(entry.getKey(), Collections.unmodifiableSet(new LinkedHashSet<>(entry.getValue())));
		}
		return Collections.unmodifiableMap(copy);
	}
}
