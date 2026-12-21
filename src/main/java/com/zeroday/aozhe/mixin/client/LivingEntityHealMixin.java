package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.spell.HolyCannonManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 圣光炮：超频/极限扣血阶段压制治疗（避免自然恢复完全抵消扣血）；【透支】期间生命恢复 -90%。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHealMixin {
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
	private float aozhe$overdraftHeal(float amount) {
		if ((Object) this instanceof ServerPlayer player) {
			if (HolyCannonManager.isDrainingHealth(player)) {
				return 0.0F;
			}
			if (HolyCannonManager.isOverdrafted(player)) {
				return amount * 0.1F;
			}
		}
		return amount;
	}
}
