package com.zeroday.aozhe.item;

import com.zeroday.aozhe.AozheLevelService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** 可饮用凝缩法力瓶：右键立即饮用并恢复固定法力值。 */
public class ManaBottleItem extends Item {
	private final int manaAmount;
	private final String key;

	public ManaBottleItem(Properties properties, int manaAmount, String key) {
		super(properties);
		this.manaAmount = manaAmount;
		this.key = key;
	}

	public int manaAmount() {
		return manaAmount;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		AozheLevelService.addMana(serverPlayer, manaAmount);
		if (!serverPlayer.getAbilities().instabuild) {
			stack.consume(1, serverPlayer);
		}
		level.playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
				SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.8F, 1.15F);
		serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.mana_bottle.drunk", manaAmount), true);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.aozhe." + key).withStyle(ChatFormatting.AQUA));
	}
}
