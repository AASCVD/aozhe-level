package com.zeroday.aozhe.client;

import com.zeroday.aozhe.mixin.client.RenderTypeAccessor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 品质彩色光泽渲染：复制原版 ITEM_CUTOUT_GLINT 的 RenderSetup 结构，
 * 只把 GlintSampler 指向本模组按品质生成的着色纹理；采样器0仍绑定物品所在图集。
 * 7档：优秀绿、精良青、稀有蓝、史诗紫、传说金、神话红、传奇彩虹。
 */
public final class QualityGlintRender {
	private static final ThreadLocal<Integer> CURRENT_TIER = ThreadLocal.withInitial(() -> 0);
	private static final Map<String, RenderType> CACHE = new ConcurrentHashMap<>();
	private static final int MAX_TIER = 7;

	private QualityGlintRender() {
	}

	public static void setCurrent(int tier) {
		CURRENT_TIER.set(tier);
	}

	public static int current() {
		return CURRENT_TIER.get();
	}

	public static RenderType renderTypeFor(int tier, Identifier atlas, RenderType original) {
		int clamped = Math.max(1, Math.min(MAX_TIER, tier));
		if (original == null || atlas == null) {
			return original;
		}
		String key = atlas + "#" + clamped;
		return CACHE.computeIfAbsent(key, ignored -> {
			Identifier glintTexture = Identifier.fromNamespaceAndPath("aozhe", "textures/misc/glint/tier" + clamped + ".png");
			RenderSetup setup = RenderSetup.builder(RenderPipelines.ITEM_CUTOUT_GLINT)
					.withTexture("Sampler0", atlas)
					.withTexture("GlintSampler", glintTexture)
					.setTextureTransform(TextureTransform.GLINT_TEXTURING)
					.useLightmap()
					.useOverlay()
					.affectsCrumbling()
					.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
					.createRenderSetup();
			String safeAtlas = atlas.getNamespace() + "_" + atlas.getPath().replace('/', '_').replace('.', '_');
			return RenderTypeAccessor.aozhe$create("aozhe_quality_glint_" + clamped + "_" + safeAtlas, setup);
		});
	}
}
