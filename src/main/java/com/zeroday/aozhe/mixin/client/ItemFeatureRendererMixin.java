package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.client.QualityGlintRender;
import com.zeroday.aozhe.client.GlintSubmitHolder;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemFeatureRenderer.class)
public abstract class ItemFeatureRendererMixin {
	@Inject(method = "prepareMainSubmit", at = @At("HEAD"))
	private void aozhe$headSubmit(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
		QualityGlintRender.setCurrent(((GlintSubmitHolder) (Object) submit).aozhe$glintTier());
	}

	@Inject(method = "prepareMainSubmit", at = @At("RETURN"))
	private void aozhe$tailSubmit(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
		QualityGlintRender.setCurrent(0);
	}

	@Redirect(method = "prepareMainSubmit",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/geometry/BakedQuad$MaterialInfo;itemGlintRenderType()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
	private static RenderType aozhe$qualityGlintType(BakedQuad.MaterialInfo info) {
		RenderType original = info.itemGlintRenderType();
		int tier = QualityGlintRender.current();
		if (tier <= 0) {
			return original;
		}
		return QualityGlintRender.renderTypeFor(tier, info.sprite().atlasLocation(), original);
	}
}
