package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.client.HolyCannonClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 圣光炮持续引导期间视角转动速度降至 35%（激光太粗拖动缓慢）。 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Shadow
	private double accumulatedDX;
	@Shadow
	private double accumulatedDY;

	@Inject(method = "turnPlayer", at = @At("HEAD"))
	private void aozhe$slowLookWhileChanneling(double delta, CallbackInfo ci) {
		if (HolyCannonClient.isChanneling()) {
			this.accumulatedDX *= 0.35D;
			this.accumulatedDY *= 0.35D;
		}
	}
}
