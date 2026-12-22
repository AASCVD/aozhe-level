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
	// 按图集缓存各品质 RenderType：避免每帧每物品拼接 String/创建捕获 lambda 与临时 byte[]
	private static final Map<Identifier, RenderType[]> CACHE = new ConcurrentHashMap<>();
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
		RenderType[] tiers = CACHE.computeIfAbsent(atlas, ignored -> new RenderType[MAX_TIER + 1]);
		RenderType cached = tiers[clamped];
		if (cached != null) {
			return cached;
		}
		synchronized (tiers) {
			cached = tiers[clamped];
			if (cached == null) {
				cached = build(clamped, atlas);
				tiers[clamped] = cached;
			}
			return cached;
		}
	}

	private static RenderType build(int tier, Identifier atlas) {
		Identifier glintTexture = Identifier.fromNamespaceAndPath("aozhe", "textures/misc/glint/tier" + tier + ".png");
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
		return RenderTypeAccessor.aozhe$create("aozhe_quality_glint_" + tier + "_" + safeAtlas, setup);
	}
}
