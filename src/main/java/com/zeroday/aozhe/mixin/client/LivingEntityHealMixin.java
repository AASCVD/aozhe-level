package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.spell.HolyCannonManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 圣光炮【透支】：生命恢复 -90%（所有 LivingEntity.heal 来源）。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHealMixin {
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
	private float aozhe$overdraftHeal(float amount) {
		if ((Object) this instanceof ServerPlayer player && HolyCannonManager.isOverdrafted(player)) {
			return amount * 0.1F;
		}
		return amount;
	}
}
