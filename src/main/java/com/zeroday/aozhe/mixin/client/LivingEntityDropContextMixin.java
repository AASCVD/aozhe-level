package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.AozheEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在生物死亡掉落调用链(同步生成 ItemEntity)外围压入掉落者上下文，供装备按掉落者等级初始化。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDropContextMixin {
	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
	private void aozhe$beginDropContext(ServerLevel level, DamageSource source, CallbackInfo ci) {
		AozheEvents.pushDropSource((LivingEntity) (Object) this);
	}

	@Inject(method = "dropAllDeathLoot", at = @At("RETURN"))
	private void aozhe$endDropContext(ServerLevel level, DamageSource source, CallbackInfo ci) {
		AozheEvents.popDropSource();
	}
}
