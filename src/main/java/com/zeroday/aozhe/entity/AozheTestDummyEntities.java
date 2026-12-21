package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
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

/** 测试假人实体与生成蛋注册（无自然生成，仅命令/生成蛋放置）。 */
public final class AozheTestDummyEntities {
	public static final EntityType<TestDummyEntity> TEST_DUMMY = register("test_dummy");
	public static Item TEST_DUMMY_SPAWN_EGG;

	private AozheTestDummyEntities() {
	}

	private static EntityType<TestDummyEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<TestDummyEntity> type = EntityType.Builder.<TestDummyEntity>of(TestDummyEntity::new, MobCategory.CREATURE)
				.sized(0.9F, 2.0F)
				.clientTrackingRange(8)
				.updateInterval(2)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(TEST_DUMMY, TestDummyEntity.createAttributes());
		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, AozheMod.id("test_dummy_spawn_egg"));
		TEST_DUMMY_SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, eggKey,
				new SpawnEggItem(new Item.Properties().setId(eggKey).stacksTo(64)
						.component(DataComponents.ENTITY_DATA, TypedEntityData.of(TEST_DUMMY, new CompoundTag()))));
	}
}
