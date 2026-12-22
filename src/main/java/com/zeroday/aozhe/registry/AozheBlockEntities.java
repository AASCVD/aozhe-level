package com.zeroday.aozhe.registry;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.blockentity.ManaCondenserBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Set;

public final class AozheBlockEntities {
	public static final BlockEntityType<ManaCondenserBlockEntity> MANA_CONDENSER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			AozheMod.id("mana_condenser"),
			new BlockEntityType<>(ManaCondenserBlockEntity::new, Set.of(AozheBlocks.MANA_CONDENSER)));

	private AozheBlockEntities() {
	}

	public static void init() {
	}
}
