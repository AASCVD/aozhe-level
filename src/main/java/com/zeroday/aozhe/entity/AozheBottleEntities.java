package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** 投掷物实体：法力瓶 / 奥者经验瓶。 */
public final class AozheBottleEntities {
	public static final EntityType<AozheBottleEntity> MANA_BOTTLE = register("mana_bottle");
	public static final EntityType<AozheBottleEntity> EXP_BOTTLE = register("exp_bottle");

	private AozheBottleEntities() {
	}

	private static EntityType<AozheBottleEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<AozheBottleEntity> type = EntityType.Builder.<AozheBottleEntity>of(AozheBottleEntity::new, MobCategory.MISC)
				.sized(0.25F, 0.25F)
				.clientTrackingRange(4)
				.updateInterval(10)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
	}
}
