package com.zeroday.aozhe.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zeroday.aozhe.client.QualityGlintRender;
import com.zeroday.aozhe.client.GlintTierHolder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.item.ItemStackRenderState$LayerRenderState")
public abstract class ItemStackLayerRenderStateMixin {
	@Shadow
	@Final
	private ItemStackRenderState this$0;

	@Inject(method = "submit", at = @At("HEAD"))
	private void aozhe$pushTier(PoseStack poseStack, SubmitNodeCollector collector, int i, int j, int k, CallbackInfo ci) {
		QualityGlintRender.setCurrent(((GlintTierHolder) this.this$0).aozhe$glintTier());
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void aozhe$popTier(PoseStack poseStack, SubmitNodeCollector collector, int i, int j, int k, CallbackInfo ci) {
		QualityGlintRender.setCurrent(0);
	}
}
