package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.spell.PaladinShieldManager;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 圣骑士盾：在 hurtServer 入口按 70% 减伤，并在致死时消耗护盾次数完全抵挡。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityShieldMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float aozhe$paladinShieldDamage(float amount) {
		return PaladinShieldManager.modifyIncomingDamage((LivingEntity) (Object) this, amount);
	}
}
