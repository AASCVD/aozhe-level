package com.zeroday.aozhe.registry;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** 独立的“奥者等级”创造模式标签页。 */
public final class AozheCreativeTabs {
	public static final ResourceKey<CreativeModeTab> AOZHE_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, AozheMod.id("aozhe"));

	private AozheCreativeTabs() {
	}

	public static void init() {
		CreativeModeTab tab = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
				.title(Component.translatable("itemGroup.aozhe"))
				.icon(() -> new ItemStack(AozheItems.MYSTIC_STONE))
				.displayItems((parameters, output) -> {
					output.accept(AozheItems.AETHER_STONE);
					output.accept(AozheItems.MYSTIC_STONE);
					output.accept(AozheItems.ARCANE_BOLT);
					output.accept(AozheItems.MANA_BOTTLE);
					output.accept(AozheItems.EXP_BOTTLE);
					output.accept(AozheItems.MANA_BOTTLE_BASIC);
					output.accept(AozheItems.MANA_BOTTLE_MEDIUM);
					output.accept(AozheItems.MANA_BOTTLE_ADVANCED);
					output.accept(AozheItems.EXTREME_ICE_CORE);
					output.accept(AozheItems.NATURE_CORE);
					output.accept(AozheItems.NATURE_SWORD);
					output.accept(AozheItems.RAW_GIANT_BEEF);
					output.accept(AozheItems.COOKED_GIANT_BEEF);
					output.accept(AozheItems.GIANT_BULL_SWORD);
					output.accept(AozheItems.GREEN_RADIANCE_HELMET);
					output.accept(AozheItems.GREEN_RADIANCE_CHESTPLATE);
					output.accept(AozheItems.GREEN_RADIANCE_LEGGINGS);
					output.accept(AozheItems.GREEN_RADIANCE_BOOTS);
					output.accept(AozheItems.GUILD_EMBLEM);
					output.accept(AozheItems.GUILD_HEART);
					output.accept(AozheItems.GUILD_MEDAL);
					output.accept(AozheItems.GUIDE_BOOK);
					output.accept(AozheItems.WAND_REPAIRER);
					output.accept(AozheItems.MELEE_UPGRADE_TABLE);
					output.accept(AozheItems.MANA_CONDENSER);
					output.accept(AozheItems.ALTAR_CORE);
					output.accept(AozheItems.AETHER_ORE);
					output.accept(AozheItems.DEEPSLATE_AETHER_ORE);
					output.accept(AozheItems.FRACTURE_STONE);
					output.accept(AozheItems.FRACTURE_ORE);
					output.accept(AozheItems.DEEPSLATE_FRACTURE_ORE);
					output.accept(AozheItems.AETHER_BLOCK);
					output.accept(AozheItems.FRACTURE_BLOCK);
					output.accept(AozheItems.MYSTIC_BLOCK);
					output.accept(AozheItems.FOCUS_TABLE);
					output.accept(AozheItems.ARCANUM_TABLE);
					for (com.zeroday.aozhe.spell.Spell spell : com.zeroday.aozhe.spell.SpellRegistry.all()) {
						output.accept(com.zeroday.aozhe.item.SkillBookItem.createStack(spell.id(), spell.maxQuality()));
					}
					for (com.zeroday.aozhe.wand.WandItem wand : AozheWands.all()) {
						output.accept(wand);
					}
					if (com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON_SPAWN_EGG != null) {
						output.accept(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON_SPAWN_EGG);
					}
					if (com.zeroday.aozhe.entity.AozheNatureEntities.NATURE_SPIRIT_SPAWN_EGG != null) {
						output.accept(com.zeroday.aozhe.entity.AozheNatureEntities.NATURE_SPIRIT_SPAWN_EGG);
					}
					if (com.zeroday.aozhe.entity.AozheGiantBullEntities.GIANT_BULL_SPAWN_EGG != null) {
						output.accept(com.zeroday.aozhe.entity.AozheGiantBullEntities.GIANT_BULL_SPAWN_EGG);
					}
					if (com.zeroday.aozhe.entity.AozheTestDummyEntities.TEST_DUMMY_SPAWN_EGG != null) {
						output.accept(com.zeroday.aozhe.entity.AozheTestDummyEntities.TEST_DUMMY_SPAWN_EGG);
					}
				})
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, AOZHE_TAB, tab);
	}
}
