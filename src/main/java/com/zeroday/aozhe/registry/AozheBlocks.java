package com.zeroday.aozhe.registry;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.block.AetherOreBlock;
import com.zeroday.aozhe.block.AltarCoreBlock;
import com.zeroday.aozhe.block.FractureOreBlock;
import com.zeroday.aozhe.block.FocusTableBlock;
import com.zeroday.aozhe.block.ArcanumTableBlock;
import com.zeroday.aozhe.block.WandRepairerBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class AozheBlocks {
	public static final Block AETHER_ORE = register("aether_ore", new AetherOreBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("aether_ore"))
					.mapColor(MapColor.STONE)
					.strength(3.0F, 3.0F)
					.sound(SoundType.STONE)
					.requiresCorrectToolForDrops()));

	public static final Block DEEPSLATE_AETHER_ORE = register("deepslate_aether_ore", new AetherOreBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("deepslate_aether_ore"))
					.mapColor(MapColor.DEEPSLATE)
					.strength(4.5F, 3.0F)
					.sound(SoundType.DEEPSLATE)
					.requiresCorrectToolForDrops()));

	public static final Block ALTAR_CORE = register("altar_core", new AltarCoreBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("altar_core"))
					.mapColor(MapColor.STONE)
					.strength(50.0F, 1200.0F)
					.sound(SoundType.STONE)
					.lightLevel(state -> 10)
					.requiresCorrectToolForDrops()));

	public static final Block FRACTURE_ORE = register("fracture_ore", new FractureOreBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("fracture_ore"))
					.mapColor(MapColor.STONE)
					.strength(3.0F, 3.0F)
					.sound(SoundType.STONE)
					.requiresCorrectToolForDrops()));

	public static final Block FOCUS_TABLE = register("focus_table", new FocusTableBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("focus_table"))
					.mapColor(MapColor.STONE)
					.strength(3.5F, 6.0F)
					.sound(SoundType.STONE)
					.lightLevel(state -> 7)
					.requiresCorrectToolForDrops()));

	public static final Block DEEPSLATE_FRACTURE_ORE = register("deepslate_fracture_ore", new FractureOreBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("deepslate_fracture_ore"))
					.mapColor(MapColor.DEEPSLATE)
					.strength(4.5F, 3.0F)
					.sound(SoundType.DEEPSLATE)
					.requiresCorrectToolForDrops()));

	public static final Block AETHER_BLOCK = register("aether_block", new Block(
			BlockBehaviour.Properties.of()
					.setId(blockKey("aether_block"))
					.mapColor(MapColor.COLOR_CYAN)
					.strength(5.0F, 6.0F)
					.sound(SoundType.METAL)
					.requiresCorrectToolForDrops()));

	public static final Block FRACTURE_BLOCK = register("fracture_block", new Block(
			BlockBehaviour.Properties.of()
					.setId(blockKey("fracture_block"))
					.mapColor(MapColor.COLOR_ORANGE)
					.strength(5.0F, 6.0F)
					.sound(SoundType.METAL)
					.requiresCorrectToolForDrops()));

	public static final Block MYSTIC_BLOCK = register("mystic_block", new Block(
			BlockBehaviour.Properties.of()
					.setId(blockKey("mystic_block"))
					.mapColor(MapColor.COLOR_PURPLE)
					.strength(5.0F, 6.0F)
					.sound(SoundType.METAL)
					.requiresCorrectToolForDrops()));

	public static final Block ARCANUM_TABLE = register("arcanum_table", new ArcanumTableBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("arcanum_table"))
					.mapColor(MapColor.COLOR_PURPLE)
					.strength(3.5F, 6.0F)
					.sound(SoundType.STONE)
					.lightLevel(state -> 9)
					.requiresCorrectToolForDrops()));

	/** 奥法法杖修复器：右键打开修复界面，消耗秘石恢复法杖耐久。 */
	public static final Block WAND_REPAIRER = register("wand_repairer", new WandRepairerBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("wand_repairer"))
					.mapColor(MapColor.COLOR_PURPLE)
					.strength(3.5F, 6.0F)
					.sound(SoundType.STONE)
					.lightLevel(state -> 9)
					.requiresCorrectToolForDrops()));

	/** 近战武器升级台：放入近战武器与以太石提升武器等级。 */
	public static final Block MELEE_UPGRADE_TABLE = register("melee_upgrade_table", new com.zeroday.aozhe.block.MeleeUpgradeTableBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("melee_upgrade_table"))
					.mapColor(MapColor.METAL)
					.strength(4.0F, 7.0F)
					.sound(SoundType.METAL)
					.lightLevel(state -> 6)
					.requiresCorrectToolForDrops()));

	/** 法力凝聚器：按周围奥法浓度消耗奥石凝聚三种法力瓶。 */
	public static final Block MANA_CONDENSER = register("mana_condenser", new com.zeroday.aozhe.block.ManaCondenserBlock(
			BlockBehaviour.Properties.of()
					.setId(blockKey("mana_condenser"))
					.mapColor(MapColor.COLOR_CYAN)
					.strength(3.5F, 6.0F)
					.sound(SoundType.METAL)
					.lightLevel(state -> 9)
					.requiresCorrectToolForDrops()));

	private AozheBlocks() {
	}

	public static void init() {
	}

	private static ResourceKey<Block> blockKey(String name) {
		return ResourceKey.create(Registries.BLOCK, AozheMod.id(name));
	}

	private static Block register(String name, Block block) {
		return Registry.register(BuiltInRegistries.BLOCK, blockKey(name), block);
	}
}
