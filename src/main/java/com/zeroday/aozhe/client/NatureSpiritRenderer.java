package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.NatureSpiritEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** 自然精灵渲染：3D 绿色球体模型 + 环绕光点，64×64 绿色渐变贴图。 */
public final class NatureSpiritRenderer extends MobRenderer<NatureSpiritEntity, NatureSpiritRenderState, NatureSpiritModel> {
	private static final Identifier TEXTURE = AozheMod.id("textures/entity/nature_spirit.png");

	public NatureSpiritRenderer(EntityRendererProvider.Context context) {
		super(context, new NatureSpiritModel(), 0.4F);
		this.shadowStrength = 0.55F;
	}

	@Override
	public NatureSpiritRenderState createRenderState() {
		return new NatureSpiritRenderState();
	}

	@Override
	public void extractRenderState(NatureSpiritEntity entity, NatureSpiritRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.ageInTicks = entity.tickCount + partialTick;
	}

	@Override
	public Identifier getTextureLocation(NatureSpiritRenderState state) {
		return TEXTURE;
	}

	@Override
	protected RenderType getRenderType(NatureSpiritRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
		return RenderTypes.entityTranslucent(TEXTURE);
	}
}
