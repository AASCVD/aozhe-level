package com.zeroday.aozhe.block;

import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 裂石矿：掉落裂化石（1~2 个，时运可额外增加）。 */
public class FractureOreBlock extends Block {
	public FractureOreBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, BlockEntity blockEntity, ItemStack tool) {
		if (player.isCreative()) {
			return;
		}
		int fortune = getFortuneLevel(level, tool);
		int count = 1 + level.getRandom().nextInt(2);
		if (fortune > 0) {
			count += level.getRandom().nextInt(fortune + 1);
		}
		Block.popResource(level, pos, new ItemStack(AozheItems.FRACTURE_STONE, count));
		com.zeroday.aozhe.entity.AozheOrbEntities.dropMagicOre(level, pos, false);
	}

	private static int getFortuneLevel(ServerLevel level, ItemStack tool) {
		try {
			return EnchantmentHelper.getItemEnchantmentLevel(
					level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), tool);
		} catch (RuntimeException ex) {
			return 0;
		}
	}
}
