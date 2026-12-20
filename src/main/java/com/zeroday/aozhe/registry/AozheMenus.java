package com.zeroday.aozhe.registry;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.menu.FocusTableMenu;
import com.zeroday.aozhe.menu.ArcanumTableMenu;
import com.zeroday.aozhe.menu.AltarMenu;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** 聚法台容器菜单类型。 */
public final class AozheMenus {
	public static final MenuType<FocusTableMenu> FOCUS_TABLE = Registry.register(
			BuiltInRegistries.MENU,
			AozheMod.id("focus_table"),
			new MenuType<>(FocusTableMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<ArcanumTableMenu> ARCANUM_TABLE = Registry.register(
			BuiltInRegistries.MENU,
			AozheMod.id("arcanum_table"),
			new MenuType<>(ArcanumTableMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<AltarMenu> ALTAR = Registry.register(
			BuiltInRegistries.MENU,
			AozheMod.id("altar"),
			new MenuType<>(AltarMenu::new, FeatureFlags.VANILLA_SET));

	private AozheMenus() {
	}

	public static void init() {
	}
}
