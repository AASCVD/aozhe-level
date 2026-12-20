package com.zeroday.aozhe.world;

import com.zeroday.aozhe.AozheMod;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** 秘石矿世界生成：overworld 所有生物群系，地下矿石步；具体 Y 范围/数量/矿脉大小见 data/aozhe/worldgen。 */
public final class AozheWorldGen {
	public static final ResourceKey<PlacedFeature> AETHER_ORE = ResourceKey.create(Registries.PLACED_FEATURE, AozheMod.id("aether_ore"));
	public static final ResourceKey<PlacedFeature> FRACTURE_ORE = ResourceKey.create(Registries.PLACED_FEATURE, AozheMod.id("fracture_ore"));

	private AozheWorldGen() {
	}

	public static void init() {
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, AETHER_ORE);
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, FRACTURE_ORE);
	}
}
