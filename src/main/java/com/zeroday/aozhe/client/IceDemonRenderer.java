package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.IceDemonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** 冰魔渲染：3D 体素模型（IceDemonModel）+ 128×128 精细冰甲贴图。 */
public final class IceDemonRenderer extends MobRenderer<IceDemonEntity, IceDemonRenderState, IceDemonModel> {
	private static final Identifier TEXTURE = AozheMod.id("textures/entity/ice_demon.png");

	public IceDemonRenderer(EntityRendererProvider.Context context) {
		super(context, new IceDemonModel(), 0.55F);
		this.shadowStrength = 0.75F;
	}

	@Override
	public IceDemonRenderState createRenderState() {
		return new IceDemonRenderState();
	}

	@Override
	public void extractRenderState(IceDemonEntity entity, IceDemonRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.ageInTicks = entity.tickCount + partialTick;
		state.castAnim = entity.castAnimTicks();
	}

	@Override
	public Identifier getTextureLocation(IceDemonRenderState state) {
		return TEXTURE;
	}

	@Override
	protected RenderType getRenderType(IceDemonRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
		return RenderTypes.entityTranslucent(TEXTURE);
	}
}
