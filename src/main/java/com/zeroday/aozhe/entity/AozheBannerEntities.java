package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** 嘲讽旗实体类型与属性注册。 */
public final class AozheBannerEntities {
	public static final EntityType<AozheTauntBannerEntity> TAUNT_BANNER = register("taunt_banner");

	private AozheBannerEntities() {
	}

	private static EntityType<AozheTauntBannerEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<AozheTauntBannerEntity> type = EntityType.Builder.<AozheTauntBannerEntity>of(AozheTauntBannerEntity::new, MobCategory.MISC)
				.sized(0.9F, 2.4F)
				.noSave()
				.fireImmune()
				.clientTrackingRange(10)
				.updateInterval(2)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(TAUNT_BANNER, AozheTauntBannerEntity.createAttributes());
	}
}
