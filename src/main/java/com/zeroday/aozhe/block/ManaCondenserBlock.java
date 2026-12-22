package com.zeroday.aozhe.block;

import com.zeroday.aozhe.blockentity.ManaCondenserBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 法力凝聚器方块：右键打开 UI；方块实体按周围奥法浓度持续凝聚三种法力瓶。 */
public class ManaCondenserBlock extends Block implements EntityBlock {
	public ManaCondenserBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ManaCondenserBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide()) {
			return null;
		}
		return (lvl, pos, st, be) -> {
			if (be instanceof ManaCondenserBlockEntity condenser) {
				ManaCondenserBlockEntity.serverTick(lvl, pos, st, condenser);
			}
		};
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		return open(level, pos, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		return open(level, pos, player);
	}

	private InteractionResult open(Level level, BlockPos pos, Player player) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof ManaCondenserBlockEntity be) {
			serverPlayer.openMenu(be);
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ManaCondenserBlockEntity be) {
			if (!be.getInput().isEmpty()) {
				Block.popResource(level, pos, be.getInput());
			}
			if (!be.getOutput().isEmpty()) {
				Block.popResource(level, pos, be.getOutput());
			}
			be.clearContent();
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
