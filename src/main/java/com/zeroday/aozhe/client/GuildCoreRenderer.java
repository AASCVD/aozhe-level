package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.GuildCoreEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** 公会控制中心 3D 体素实体渲染：使用 MobRenderer + 128×128 UV 贴图模型，不再是平面 2D 自绘。 */
public final class GuildCoreRenderer extends MobRenderer<GuildCoreEntity, GuildCoreRenderState, GuildCoreModel> {
	private static final Identifier TEXTURE = AozheMod.id("textures/entity/guild_core.png");

	public GuildCoreRenderer(EntityRendererProvider.Context context) {
		super(context, new GuildCoreModel(), 0.65F);
		this.shadowStrength = 0.6F;
	}

	@Override
	public GuildCoreRenderState createRenderState() {
		return new GuildCoreRenderState();
	}

	@Override
	public void extractRenderState(GuildCoreEntity entity, GuildCoreRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.ageInTicks = entity.tickCount + partialTick;
	}

	@Override
	public Identifier getTextureLocation(GuildCoreRenderState state) {
		return TEXTURE;
	}
}
