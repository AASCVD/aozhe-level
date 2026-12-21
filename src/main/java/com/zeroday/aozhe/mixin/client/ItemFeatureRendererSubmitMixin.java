package com.zeroday.aozhe.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zeroday.aozhe.client.QualityGlintRender;
import com.zeroday.aozhe.client.GlintSubmitHolder;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(targets = "net.minecraft.client.renderer.feature.ItemFeatureRenderer$Submit")
public abstract class ItemFeatureRendererSubmitMixin implements GlintSubmitHolder {
	@Unique
	private int aozhe$glintTier;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void aozhe$captureTier(PoseStack.Pose pose, ItemDisplayContext displayContext, int lightCoords, int overlayCoords,
			int outlineColor, int[] tintLayers, List<?> quads, ItemStackRenderState.FoilType foilType, CallbackInfo ci) {
		this.aozhe$glintTier = QualityGlintRender.current();
	}

	@Override
	public int aozhe$glintTier() {
		return this.aozhe$glintTier;
	}
}
