package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.TestDummyEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public final class TestDummyRenderer extends MobRenderer<TestDummyEntity, LivingEntityRenderState, TestDummyModel> {
	private static final Identifier TEXTURE = AozheMod.id("textures/entity/test_dummy.png");

	public TestDummyRenderer(EntityRendererProvider.Context context) {
		super(context, new TestDummyModel(), 0.55F);
		this.shadowStrength = 0.45F;
	}

	@Override
	public LivingEntityRenderState createRenderState() {
		return new LivingEntityRenderState();
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return TEXTURE;
	}
}
