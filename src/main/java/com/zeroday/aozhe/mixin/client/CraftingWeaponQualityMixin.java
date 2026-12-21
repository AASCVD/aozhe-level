package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 玩家从合成台取出武器成品时，按品质概率与玩家等级-5/同步规则生成近战武器数据。 */
@Mixin(ResultSlot.class)
public abstract class CraftingWeaponQualityMixin {
	@Inject(method = "onTake", at = @At("HEAD"))
	private void aozhe$rollCraftedWeapon(Player player, ItemStack stack, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer && !serverPlayer.level().isClientSide()) {
			MeleeWeaponSystem.initializeCrafted(serverPlayer, stack);
		}
	}
}
