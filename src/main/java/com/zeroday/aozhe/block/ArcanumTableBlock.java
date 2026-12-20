package com.zeroday.aozhe.block;

import com.zeroday.aozhe.menu.ArcanumTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 奥秘台：右键打开技能升级界面（技能书槽 + 奥石槽 + 原版背包）。 */
public class ArcanumTableBlock extends Block {
	public ArcanumTableBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			open(serverPlayer);
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			open(serverPlayer);
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}

	private static void open(ServerPlayer player) {
		player.openMenu(new SimpleMenuProvider(
				(containerId, inventory, p) -> new ArcanumTableMenu(containerId, inventory),
				Component.translatable("screen.aozhe.arcanum_table")));
	}
}
