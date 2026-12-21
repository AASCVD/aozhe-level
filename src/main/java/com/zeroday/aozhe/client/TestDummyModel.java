package com.zeroday.aozhe.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** 训练假人方块模型：木桩+麻布躯干靶+头+横臂，y=24为地面。 */
public final class TestDummyModel extends EntityModel<LivingEntityRenderState> {
	public TestDummyModel() {
		super(buildRoot());
	}

	private static ModelPart buildRoot() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeDeformation none = CubeDeformation.NONE;
		root.addOrReplaceChild("post", CubeListBuilder.create().texOffs(0, 16)
				.addBox(-1.5F, 0.0F, -1.5F, 3, 12, 3, none), PartPose.offset(0.0F, 12.0F, 0.0F));
		root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(16, 16)
				.addBox(-5.0F, 0.0F, -4.0F, 10, 2, 8, none), PartPose.offset(0.0F, 22.0F, 0.0F));
		root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0, 32)
				.addBox(-5.0F, -12.0F, -3.0F, 10, 12, 6, none), PartPose.offset(0.0F, 12.0F, 0.0F));
		root.addOrReplaceChild("arms", CubeListBuilder.create().texOffs(32, 32)
				.addBox(-12.0F, -1.5F, -2.0F, 24, 3, 4, none), PartPose.offset(0.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, none), PartPose.offset(0.0F, 0.0F, 0.0F));
		return LayerDefinition.create(mesh, 128, 64).bakeRoot();
	}
}
