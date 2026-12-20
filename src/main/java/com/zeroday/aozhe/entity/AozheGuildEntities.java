package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** 工会控制中心实体注册。 */
public final class AozheGuildEntities {
	public static final EntityType<GuildCoreEntity> GUILD_CORE = register();

	private AozheGuildEntities() {
	}

	private static EntityType<GuildCoreEntity> register() {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id("guild_core"));
		EntityType<GuildCoreEntity> type = EntityType.Builder.<GuildCoreEntity>of(GuildCoreEntity::new, MobCategory.MISC)
				.sized(2.0F, 3.2F)
				.noSave()
				.fireImmune()
				.clientTrackingRange(10)
				.updateInterval(2)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(GUILD_CORE, GuildCoreEntity.createAttributes());
	}
}
