package com.zeroday.aozhe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zeroday.aozhe.entity.AozheOrbEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ExperienceOrbRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** 仿原版经验球渲染：使用 64×64 的 4×4 动画/尺寸贴图集，面向相机绘制发光球体。 */
public final class AozheOrbRenderer extends EntityRenderer<AozheOrbEntity, ExperienceOrbRenderState> {
	private final RenderType renderType;

	public AozheOrbRenderer(EntityRendererProvider.Context context, Identifier texture) {
		super(context);
		this.renderType = RenderTypes.entityTranslucent(texture);
		this.shadowRadius = 0.0F;
		this.shadowStrength = 0.0F;
	}

	@Override
	public ExperienceOrbRenderState createRenderState() {
		return new ExperienceOrbRenderState();
	}

	@Override
	public void extractRenderState(AozheOrbEntity entity, ExperienceOrbRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.icon = entity.getIcon();
	}

	@Override
	public void submit(ExperienceOrbRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		int icon = state.icon;
		float u0 = (icon % 4 * 16) / 64.0F;
		float u1 = (icon % 4 * 16 + 16) / 64.0F;
		float v0 = (icon / 4 * 16) / 64.0F;
		float v1 = (icon / 4 * 16 + 16) / 64.0F;
		float halfAge = state.ageInTicks / 2.0F;
		float pulse = (Mth.sin(halfAge) + 1.0F) * 0.5F;
		int tint = 205 + (int) (pulse * 50.0F);
		poseStack.translate(0.0F, 0.1F, 0.0F);
		poseStack.rotate(camera.orientation);
		poseStack.scale(0.3F, 0.3F, 0.3F);
		int light = state.lightCoords;
		collector.submitCustomGeometry(poseStack, renderType, (pose, vertexConsumer) -> {
			vertex(vertexConsumer, pose, -0.5F, -0.25F, tint, 255, 255, u0, v1, light);
			vertex(vertexConsumer, pose, 0.5F, -0.25F, tint, 255, 255, u1, v1, light);
			vertex(vertexConsumer, pose, 0.5F, 0.75F, tint, 255, 255, u1, v0, light);
			vertex(vertexConsumer, pose, -0.5F, 0.75F, tint, 255, 255, u0, v0, light);
		});
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, int r, int g, int b,
			float u, float v, int light) {
		vc.addVertex(pose, x, y, 0.0F)
				.setColor(r, g, b, 128)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}
}
