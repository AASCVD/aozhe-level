package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.levelgen.Heightmap;

import java.lang.reflect.Method;

/** 巨牛实体、属性、生成蛋与温带主世界稀有自然生成。 */
public final class AozheGiantBullEntities {
	public static final EntityType<GiantBullEntity> GIANT_BULL = register("giant_bull");
	public static Item GIANT_BULL_SPAWN_EGG;

	private AozheGiantBullEntities() {
	}

	private static EntityType<GiantBullEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<GiantBullEntity> type = EntityType.Builder.<GiantBullEntity>of(GiantBullEntity::new, MobCategory.CREATURE)
				.sized(2.3F, 2.6F)
				.clientTrackingRange(10)
				.updateInterval(2)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(GIANT_BULL, GiantBullEntity.createAttributes());
		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, AozheMod.id("giant_bull_spawn_egg"));
		GIANT_BULL_SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, eggKey,
				new SpawnEggItem(new Item.Properties().setId(eggKey).stacksTo(64)
						.component(DataComponents.ENTITY_DATA, TypedEntityData.of(GIANT_BULL, new CompoundTag()))));
		try {
			Method register = SpawnPlacements.class.getDeclaredMethod("register", EntityType.class, SpawnPlacementType.class,
					Heightmap.Types.class, SpawnPlacements.SpawnPredicate.class);
			register.setAccessible(true);
			register.invoke(null, GIANT_BULL, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
					(SpawnPlacements.SpawnPredicate<GiantBullEntity>) GiantBullEntity::checkSpawnRules);
		} catch (Throwable throwable) {
			AozheMod.LOGGER.warn("Failed to register giant bull spawn placement: {}", throwable.toString());
		}
		// 温带/温暖主世界草系群系稀有自然生成（权重 1，每次 1 只）
		BiomeModifications.addSpawn(
				BiomeSelectors.foundInOverworld().and(context -> context.getBiome().getBaseTemperature() >= 0.15F),
				MobCategory.CREATURE, GIANT_BULL, 1, 1, 1);
	}
}
