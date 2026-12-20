package com.zeroday.aozhe.api;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 奥者元素定义（开放 API）：内置 15 种元素 + 允许其他模组注册自定义元素。
 * 元素对象按 Identifier 唯一；同 id 重复注册返回既有实例。
 */
public final class AozheElement {
	private static final Map<Identifier, AozheElement> REGISTRY = new LinkedHashMap<>();

	// ===== 内置 15 元素 =====
	public static final AozheElement NATURE = registerBuiltin("nature");
	public static final AozheElement ICE = registerBuiltin("ice");
	public static final AozheElement FIRE = registerBuiltin("fire");
	public static final AozheElement WATER = registerBuiltin("water");
	public static final AozheElement SHADOW = registerBuiltin("shadow");
	public static final AozheElement LIGHT = registerBuiltin("light");
	public static final AozheElement POISON = registerBuiltin("poison");
	public static final AozheElement CORRUPTION = registerBuiltin("corruption");
	public static final AozheElement DEATH = registerBuiltin("death");
	public static final AozheElement HELL = registerBuiltin("hell");
	public static final AozheElement HEAVEN = registerBuiltin("heaven");
	public static final AozheElement LIGHTNING = registerBuiltin("lightning");
	public static final AozheElement METAL = registerBuiltin("metal");
	public static final AozheElement EARTH = registerBuiltin("earth");
	public static final AozheElement WIND = registerBuiltin("wind");

	private static final List<AozheElement> BUILTINS = List.of(NATURE, ICE, FIRE, WATER, SHADOW, LIGHT, POISON, CORRUPTION, DEATH, HELL, HEAVEN, LIGHTNING, METAL, EARTH, WIND);

	private final Identifier id;
	private final boolean builtin;

	private AozheElement(Identifier id, boolean builtin) {
		this.id = id;
		this.builtin = builtin;
	}

	private static AozheElement registerBuiltin(String path) {
		Identifier id = Identifier.fromNamespaceAndPath("aozhe", path);
		AozheElement element = new AozheElement(id, true);
		REGISTRY.put(id, element);
		return element;
	}

	/**
	 * 注册/获取自定义元素：同 id 已存在时直接返回既有实例（可安全重复调用）。
	 * 建议在模组初始化阶段调用；元素名称翻译键为 element.&lt;namespace&gt;.&lt;path&gt;。
	 */
	public static synchronized AozheElement register(Identifier id) {
		if (id == null) {
			throw new IllegalArgumentException("element id must not be null");
		}
		AozheElement existing = REGISTRY.get(id);
		if (existing != null) {
			return existing;
		}
		AozheElement element = new AozheElement(id, false);
		REGISTRY.put(id, element);
		return element;
	}

	public static synchronized AozheElement register(String namespace, String path) {
		return register(Identifier.fromNamespaceAndPath(namespace, path));
	}

	public Identifier id() {
		return id;
	}

	public String path() {
		return id.getPath();
	}

	public String namespace() {
		return id.getNamespace();
	}

	/** 翻译键：内置元素 element.aozhe.&lt;path&gt;，自定义元素 element.&lt;namespace&gt;.&lt;path&gt;。 */
	public String translationKey() {
		return "element." + id.getNamespace() + "." + id.getPath();
	}

	public boolean isBuiltin() {
		return builtin;
	}

	public static synchronized AozheElement byIdentifier(Identifier id) {
		return id == null ? null : REGISTRY.get(id);
	}

	/** 接受完整 id（如 "aozhe:ice"、"mymod:arcane"）或内置元素的短名（如 "ice"）。未知返回 null。 */
	public static synchronized AozheElement byId(String raw) {
		if (raw == null || raw.isEmpty()) {
			return null;
		}
		String value = raw.trim().toLowerCase(java.util.Locale.ROOT);
		Identifier full = Identifier.tryParse(value);
		if (full != null) {
			AozheElement direct = REGISTRY.get(full);
			if (direct != null) {
				return direct;
			}
		}
		if (!value.contains(":")) {
			return REGISTRY.get(Identifier.fromNamespaceAndPath("aozhe", value));
		}
		return null;
	}

	public static List<AozheElement> builtins() {
		return BUILTINS;
	}

	public static synchronized Collection<AozheElement> all() {
		return Collections.unmodifiableList(new ArrayList<>(REGISTRY.values()));
	}

	@Override
	public String toString() {
		return id.toString();
	}
}
