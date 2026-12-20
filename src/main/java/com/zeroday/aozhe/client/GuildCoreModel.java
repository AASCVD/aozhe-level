package com.zeroday.aozhe.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** 公会控制中心 3D 体素模型：石金底座 + 双层金环 + 能量柱 + 旋转悬浮八面冰晶/水晶核心；贴图 128×128。 */
public final class GuildCoreModel extends EntityModel<GuildCoreRenderState> {
	private final ModelPart crystal;
	private final ModelPart ringUpper;
	private final ModelPart ringLower;
	private final ModelPart ringOuter;

	public GuildCoreModel() {
		super(buildRoot());
		ModelPart root = this.root;
		this.crystal = root.getChild("crystal");
		this.ringUpper = root.getChild("ring_upper");
		this.ringLower = root.getChild("ring_lower");
		this.ringOuter = root.getChild("ring_outer");
	}

	public static ModelPart buildRoot() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeDeformation none = CubeDeformation.NONE;
		// 底座：宽石台 + 金边 + 紫晶台
		root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-12.0F, 20.0F, -12.0F, 24, 4, 24, none)
				.addBox(-10.0F, 18.0F, -10.0F, 20, 2, 20, none)
				.addBox(-7.0F, 16.0F, -7.0F, 14, 2, 14, none), PartPose.ZERO);
		// 中央能量柱（紫晶）
		root.addOrReplaceChild("pillar", CubeListBuilder.create().texOffs(0, 32)
				.addBox(-3.0F, 3.0F, -3.0F, 6, 13, 6, none)
				.addBox(-4.0F, 14.0F, -4.0F, 8, 2, 8, none), PartPose.ZERO);
		// 顶部悬浮水晶：以自身中心为枢轴旋转
		root.addOrReplaceChild("crystal", CubeListBuilder.create().texOffs(0, 56)
				.addBox(-4.0F, -4.0F, -4.0F, 8, 8, 8, none)
				.addBox(-2.0F, -6.0F, -2.0F, 4, 2, 4, none)
				.addBox(-2.0F, 4.0F, -2.0F, 4, 2, 4, none), PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.785F));
		// 内圈金环（绕柱旋转）
		root.addOrReplaceChild("ring_upper", CubeListBuilder.create().texOffs(64, 0)
				.addBox(-8.0F, -1.0F, -8.0F, 16, 2, 2, none)
				.addBox(-8.0F, -1.0F, 6.0F, 16, 2, 2, none)
				.addBox(-8.0F, -1.0F, -6.0F, 2, 2, 12, none)
				.addBox(6.0F, -1.0F, -6.0F, 2, 2, 12, none), PartPose.offset(0.0F, 5.0F, 0.0F));
		root.addOrReplaceChild("ring_lower", CubeListBuilder.create().texOffs(64, 8)
				.addBox(-9.0F, -1.0F, -9.0F, 18, 2, 2, none)
				.addBox(-9.0F, -1.0F, 7.0F, 18, 2, 2, none)
				.addBox(-9.0F, -1.0F, -7.0F, 2, 2, 14, none)
				.addBox(7.0F, -1.0F, -7.0F, 2, 2, 14, none), PartPose.offset(0.0F, 11.0F, 0.0F));
		root.addOrReplaceChild("ring_outer", CubeListBuilder.create().texOffs(64, 16)
				.addBox(-14.0F, -1.0F, -14.0F, 28, 1, 2, none)
				.addBox(-14.0F, -1.0F, 12.0F, 28, 1, 2, none)
				.addBox(-14.0F, -1.0F, -12.0F, 2, 1, 24, none)
				.addBox(12.0F, -1.0F, -12.0F, 2, 1, 24, none), PartPose.offset(0.0F, 17.0F, 0.0F));
		return LayerDefinition.create(mesh, 128, 128).bakeRoot();
	}

	@Override
	public void setupAnim(GuildCoreRenderState state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		this.crystal.yRot = age * 0.09F;
		this.crystal.zRot = 0.785F + Mth.sin(age * 0.07F) * 0.35F;
		this.crystal.y = -1.0F + Mth.sin(age * 0.12F) * 1.0F;
		this.ringUpper.yRot = age * 0.11F;
		this.ringLower.yRot = -age * 0.08F;
		this.ringOuter.yRot = age * 0.05F;
	}
}
