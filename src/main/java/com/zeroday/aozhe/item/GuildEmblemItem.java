package com.zeroday.aozhe.item;

import com.zeroday.aozhe.guild.GuildManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** 奥法师工会徽章：使用后在原地创建 40×40 工会领地与公会控制中心；已有公会的玩家无法使用。 */
public class GuildEmblemItem extends Item {
	public GuildEmblemItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();
		if (player == null) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		BlockPos center = context.getClickedPos().above();
		if (GuildManager.createGuild(serverPlayer, center)) {
			if (!serverPlayer.getAbilities().instabuild) {
				context.getItemInHand().shrink(1);
			}
			return InteractionResult.CONSUME;
		}
		return InteractionResult.FAIL;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		BlockPos center = player.blockPosition().above();
		if (GuildManager.createGuild(serverPlayer, center)) {
			ItemStack stack = player.getItemInHand(hand);
			if (!serverPlayer.getAbilities().instabuild) {
				stack.shrink(1);
			}
			return InteractionResult.CONSUME;
		}
		return InteractionResult.FAIL;
	}
}
