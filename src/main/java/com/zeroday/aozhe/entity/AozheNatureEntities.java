package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;

import java.lang.reflect.Method;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;

/** 自然精灵实体注册、属性与生成蛋（aozhe:nature_spirit / aozhe:nature_spirit_spawn_egg）。 */
public final class AozheNatureEntities {
	public static final EntityType<NatureSpiritEntity> NATURE_SPIRIT = register("nature_spirit");
	public static Item NATURE_SPIRIT_SPAWN_EGG;

	private AozheNatureEntities() {
	}

	private static EntityType<NatureSpiritEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<NatureSpiritEntity> type = EntityType.Builder.<NatureSpiritEntity>of(NatureSpiritEntity::new, MobCategory.CREATURE)
				.sized(1.0F, 1.0F)
				.clientTrackingRange(8)
				.updateInterval(2)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(NATURE_SPIRIT, NatureSpiritEntity.createAttributes());
		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, AozheMod.id("nature_spirit_spawn_egg"));
		NATURE_SPIRIT_SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, eggKey,
				new SpawnEggItem(new Item.Properties().setId(eggKey).stacksTo(64)
						.component(DataComponents.ENTITY_DATA, TypedEntityData.of(NATURE_SPIRIT, new CompoundTag()))));
		try {
			Method register = SpawnPlacements.class.getDeclaredMethod("register", EntityType.class, SpawnPlacementType.class,
					Heightmap.Types.class, SpawnPlacements.SpawnPredicate.class);
			register.setAccessible(true);
			register.invoke(null, NATURE_SPIRIT, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
					(SpawnPlacements.SpawnPredicate<NatureSpiritEntity>) NatureSpiritEntity::checkSpawnRules);
		} catch (Throwable throwable) {
			AozheMod.LOGGER.warn("Failed to register nature spirit spawn placement: {}", throwable.toString());
		}
		// 非寒冷主世界生物群系稀有自然生成（权重 2，每次 1 只）
		BiomeModifications.addSpawn(
				BiomeSelectors.foundInOverworld().and(context -> context.getBiome().getBaseTemperature() >= 0.15F),
				MobCategory.CREATURE, NATURE_SPIRIT, 2, 1, 1);
	}
}
