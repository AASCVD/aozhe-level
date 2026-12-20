package com.zeroday.aozhe.item;

import com.zeroday.aozhe.guild.GuildMedals;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** xxx公会勋章：记录所属公会；只有该公会成员可用，右键打开勋章界面（传送核心旁/团员传送请求）。 */
public final class GuildMedalItem extends Item {
	public GuildMedalItem(Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		GuildMedals.Medal medal = GuildMedals.medalOf(stack);
		if (medal != null && medal.guildName() != null && !medal.guildName().isEmpty()) {
			return Component.translatable("item.aozhe.guild_medal.named", GuildMedals.medalName(medal.guildName()));
		}
		return super.getName(stack);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);
		return GuildMedals.openFromItem(serverPlayer, stack) ? InteractionResult.CONSUME : InteractionResult.FAIL;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, tooltip, flag);
		GuildMedals.Medal medal = GuildMedals.medalOf(stack);
		if (medal == null || medal.guildName().isEmpty()) {
			tooltip.accept(Component.translatable("tooltip.aozhe.guild_medal.unbound").withStyle(ChatFormatting.RED));
			return;
		}
		tooltip.accept(Component.translatable("tooltip.aozhe.guild_medal.member", medal.guildName()).withStyle(ChatFormatting.GREEN));
		tooltip.accept(Component.translatable("tooltip.aozhe.guild_medal.hint").withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("tooltip.aozhe.guild_medal.core", GuildMedals.CORE_TELEPORT_MANA_COST).withStyle(ChatFormatting.AQUA));
	}
}
