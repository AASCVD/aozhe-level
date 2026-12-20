package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;

import java.lang.reflect.Method;

/** 冰魔实体注册、属性、生成规则与寒冷生物群系自然生成。 */
public final class AozheIceDemonEntities {
	public static final EntityType<IceDemonEntity> ICE_DEMON = register("ice_demon");
	public static Item ICE_DEMON_SPAWN_EGG;

	private AozheIceDemonEntities() {
	}

	private static EntityType<IceDemonEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<IceDemonEntity> type = EntityType.Builder.<IceDemonEntity>of(IceDemonEntity::new, MobCategory.MONSTER)
				.sized(0.8F, 2.35F)
				.clientTrackingRange(10)
				.updateInterval(2)
				.build(key);
		return net.minecraft.core.Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	@SuppressWarnings("unchecked")
	public static void init() {
		FabricDefaultAttributeRegistry.register(ICE_DEMON, IceDemonEntity.createAttributes());
		// 冰魔生成蛋：26.3 生成蛋通过 ENTITY_DATA 组件绑定实体类型
		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, AozheMod.id("ice_demon_spawn_egg"));
		ICE_DEMON_SPAWN_EGG = net.minecraft.core.Registry.register(BuiltInRegistries.ITEM, eggKey,
				new SpawnEggItem(new Item.Properties().setId(eggKey).stacksTo(64)
						.component(DataComponents.ENTITY_DATA, TypedEntityData.of(ICE_DEMON, new CompoundTag()))));
		try {
			Method register = SpawnPlacements.class.getDeclaredMethod("register", EntityType.class, SpawnPlacementType.class,
					Heightmap.Types.class, SpawnPlacements.SpawnPredicate.class);
			register.setAccessible(true);
			register.invoke(null, ICE_DEMON, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
					(SpawnPlacements.SpawnPredicate<IceDemonEntity>) IceDemonEntity::checkSpawnRules);
		} catch (Throwable throwable) {
			AozheMod.LOGGER.warn("Failed to register ice demon spawn placement: {}", throwable.toString());
		}
		// 只生成在寒冷地形（基础温度 <= 0.15 的 overworld 生物群系）
		BiomeModifications.addSpawn(
				BiomeSelectors.foundInOverworld().and(context -> context.getBiome().getBaseTemperature() <= 0.15F),
				MobCategory.MONSTER, ICE_DEMON, 8, 1, 2);
	}
}
