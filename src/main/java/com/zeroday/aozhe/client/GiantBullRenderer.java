package com.zeroday.aozhe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.GiantBullEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import net.minecraft.resources.Identifier;

/** 巨牛渲染：原版牛模型 + 肩峰，深色野牛贴图，整体放大约1.95倍。 */
public final class GiantBullRenderer extends MobRenderer<GiantBullEntity, CowRenderState, GiantBullModel> {
	private static final Identifier TEXTURE = AozheMod.id("textures/entity/giant_bull.png");

	public GiantBullRenderer(EntityRendererProvider.Context context) {
		super(context, new GiantBullModel(), 1.25F);
		this.shadowStrength = 0.8F;
	}

	@Override
	public CowRenderState createRenderState() {
		return new CowRenderState();
	}

	@Override
	public Identifier getTextureLocation(CowRenderState state) {
		return TEXTURE;
	}

	@Override
	protected void scale(CowRenderState state, PoseStack poseStack) {
		// 保持肩高/宽度，纵向（前后）略微拉长，让野牛躯干不那么短墩
		poseStack.scale(1.95F, 2.00F, 2.35F);
	}
}
