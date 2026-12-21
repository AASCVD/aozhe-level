package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.client.GlintTierHolder;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin implements GlintTierHolder {
	@Unique
	private int aozhe$glintTier;

	@Override
	public void aozhe$setGlintTier(int tier) {
		this.aozhe$glintTier = tier;
	}

	@Override
	public int aozhe$glintTier() {
		return this.aozhe$glintTier;
	}

	@Inject(method = "clear", at = @At("HEAD"))
	private void aozhe$clearTier(CallbackInfo ci) {
		this.aozhe$glintTier = 0;
	}
}
