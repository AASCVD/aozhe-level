package com.zeroday.aozhe.api.client;

import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 奥者等级客户端 API。其他模组可在 client entrypoint 中调用
 * {@link #registerSpellIcon(Identifier, SpellIconRenderer)} 为自己的法术注册 G 界面与 HUD 法术槽图标。
 */
public final class AozheClientApi {
	private static final Map<String, SpellIconRenderer> SPELL_ICONS = new ConcurrentHashMap<>();
	private static final Map<String, SpellVfxRenderer> SPELL_VFX = new ConcurrentHashMap<>();

	private AozheClientApi() {
	}

	/**
	 * 注册/覆盖指定法术的图标（G 法术界面 2 倍绘制，HUD 法术槽 1 倍绘制）。
	 * spellId 为完整 id（如 mymod:fireball）；后注册覆盖先注册；null 参数抛 IllegalArgumentException。
	 */
	public static void registerSpellIcon(Identifier spellId, SpellIconRenderer renderer) {
		if (spellId == null || renderer == null) {
			throw new IllegalArgumentException("spellId and renderer must not be null");
		}
		SPELL_ICONS.put(spellId.toString(), renderer);
	}

	public static boolean hasSpellIcon(Identifier spellId) {
		return spellId != null && SPELL_ICONS.containsKey(spellId.toString());
	}

	public static Set<String> getRegisteredSpellIconIds() {
		return Collections.unmodifiableSet(SPELL_ICONS.keySet());
	}

	/** 内部渲染器查询；供 SpellIcons 使用。 */
	public static SpellIconRenderer getSpellIcon(String spellId) {
		return spellId == null ? null : SPELL_ICONS.get(spellId);
	}

	public static void registerSpellVfx(Identifier vfxId, SpellVfxRenderer renderer) {
		if (vfxId == null || renderer == null) throw new IllegalArgumentException("vfxId and renderer must not be null");
		SPELL_VFX.put(vfxId.toString(), renderer);
	}
	public static SpellVfxRenderer getSpellVfx(String vfxId) {
		return vfxId == null ? null : SPELL_VFX.get(vfxId);
	}
	public static Set<String> getRegisteredSpellVfxIds() {
		return Collections.unmodifiableSet(SPELL_VFX.keySet());
	}
}
