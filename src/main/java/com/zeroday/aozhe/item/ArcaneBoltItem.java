package com.zeroday.aozhe.item;

import com.zeroday.aozhe.api.SkillCastResult;
import com.zeroday.aozhe.api.SkillRegistry;
import com.zeroday.aozhe.skill.ArcaneBoltSkill;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;

/** 奥术弹技能物品：右键通过 SkillRegistry 施放 aozhe:arcane_bolt。 */
public class ArcaneBoltItem extends Item {
	public ArcaneBoltItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			SkillCastResult result = SkillRegistry.cast(ArcaneBoltSkill.ID, serverPlayer);
			switch (result) {
				case SUCCESS -> serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.skill.success",
						Component.translatable("skill.aozhe.arcane_bolt")));
				case NO_MANA -> serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.skill.no_mana"));
				case ON_COOLDOWN -> serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.skill.on_cooldown"));
				case FAILED -> serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.skill.no_target"));
				case UNKNOWN_SKILL -> serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.skill.unknown"));
			}
		}
		return InteractionResult.CONSUME;
	}
}
