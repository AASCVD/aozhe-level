package com.zeroday.aozhe.registry;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

/** 20 种常规法杖（aozhe:wand_01 ~ aozhe:wand_20）+ 极冰法杖（wand_21，冰魔掉落）+ 自然法杖（wand_22，自然精灵掉落）。 */
public final class AozheWands {
	public static final int COUNT = 20;
	public static final int ICE_WAND_KIND = 21;
	public static final int NATURE_WAND_KIND = 22;
	private static final List<WandItem> WANDS = new ArrayList<>();

	static {
		for (int kind = 1; kind <= COUNT; kind++) {
			registerKind(kind);
		}
		registerKind(ICE_WAND_KIND);
		registerKind(NATURE_WAND_KIND);
	}

	private static void registerKind(int kind) {
		String name = String.format("wand_%02d", kind);
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, AozheMod.id(name));
		Item.Properties properties = new Item.Properties().setId(key).stacksTo(1).durability(WandItem.MAX_DURABILITY);
		if (kind == ICE_WAND_KIND) {
			// 创造标签/直接 /give 的极冰法杖也自带冰冰冰词条与落冰槽位（任何品质）
			properties = properties.component(com.zeroday.aozhe.wand.WandComponents.WAND_DATA,
					com.zeroday.aozhe.wand.WandService.defaultIceWandData());
		} else if (kind == NATURE_WAND_KIND) {
			// 创造标签/直接 /give 的自然法杖也自带“自然祝福”词条（任何品质）
			properties = properties.component(com.zeroday.aozhe.wand.WandComponents.WAND_DATA,
					com.zeroday.aozhe.wand.WandService.defaultNatureWandData());
		}
		WandItem item = new WandItem(kind, properties);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		WANDS.add(item);
	}

	private AozheWands() {
	}

	public static void init() {
	}

	public static List<WandItem> all() {
		return List.copyOf(WANDS);
	}

	public static WandItem get(int kind1to20) {
		int index = Math.max(1, Math.min(NATURE_WAND_KIND, kind1to20)) - 1;
		return WANDS.get(index);
	}
}
