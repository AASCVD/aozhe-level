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

/**
 * 自然精灵 3D 体素球体：六层对称球壳切片构成直径 12 像素的立体绿球，外加环绕的三枚光点；
 * 贴图 64×64（textures/entity/nature_spirit.png）。全部部件以球心为枢轴做呼吸浮动与环绕动画。
 */
public final class NatureSpiritModel extends EntityModel<NatureSpiritRenderState> {
	private final ModelPart ball;
	private final ModelPart orbit;
	private final ModelPart sprout;
	private final ModelPart leafLeft;
	private final ModelPart leafRight;

	public NatureSpiritModel() {
		super(buildRoot());
		ModelPart root = this.root;
		this.ball = root.getChild("ball");
		this.orbit = root.getChild("orbit");
		this.sprout = root.getChild("sprout");
		this.leafLeft = this.sprout.getChild("leaf_left");
		this.leafRight = this.sprout.getChild("leaf_right");
	}

	public static ModelPart buildRoot() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeDeformation none = CubeDeformation.NONE;
		// 球心位于 y=12（体素单位）；6 层水平切片近似等径球体
		PartDefinition ball = root.addOrReplaceChild("ball", CubeListBuilder.create(), PartPose.offset(0.0F, 12.0F, 0.0F));
		ball.addOrReplaceChild("slice_top", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -6.0F, -4.0F, 8, 2, 8, none), PartPose.ZERO);
		ball.addOrReplaceChild("slice_upper", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -4.0F, -5.0F, 10, 2, 10, none), PartPose.ZERO);
		ball.addOrReplaceChild("slice_mid_top", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -2.0F, -6.0F, 12, 2, 12, none), PartPose.ZERO);
		ball.addOrReplaceChild("slice_mid_bottom", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, 0.0F, -6.0F, 12, 2, 12, none), PartPose.ZERO);
		ball.addOrReplaceChild("slice_lower", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, 2.0F, -5.0F, 10, 2, 10, none), PartPose.ZERO);
		ball.addOrReplaceChild("slice_bottom", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, 4.0F, -4.0F, 8, 2, 8, none), PartPose.ZERO);
		// 正面两点暖光“眼睛”：让球体有精灵的生命感（贴图 56..60,36..40 为暖光区）
		ball.addOrReplaceChild("eye_left", CubeListBuilder.create().texOffs(56, 36).addBox(0.0F, 0.0F, 0.0F, 1.8F, 1.8F, 0.5F, none), PartPose.offset(-3.2F, 0.2F, -6.15F));
		ball.addOrReplaceChild("eye_right", CubeListBuilder.create().texOffs(56, 36).addBox(0.0F, 0.0F, 0.0F, 1.8F, 1.8F, 0.5F, none), PartPose.offset(1.4F, 0.2F, -6.15F));
		// 顶部嫩芽：茎 + 左右两片叶子（贴图 48..63,16..31 为叶绿渐变区）
		PartDefinition sprout = root.addOrReplaceChild("sprout", CubeListBuilder.create(), PartPose.offset(0.0F, 6.0F, 0.0F));
		sprout.addOrReplaceChild("stem", CubeListBuilder.create().texOffs(54, 26).addBox(-0.6F, -2.0F, -0.6F, 1.2F, 2.2F, 1.2F, none), PartPose.ZERO);
		sprout.addOrReplaceChild("leaf_left", CubeListBuilder.create().texOffs(48, 16).addBox(-4.6F, -1.2F, -0.8F, 4.6F, 1.2F, 1.6F, none),
				PartPose.offsetAndRotation(-0.1F, -1.8F, 0.0F, 0.0F, 0.0F, 0.42F));
		sprout.addOrReplaceChild("leaf_right", CubeListBuilder.create().texOffs(48, 16).mirror().addBox(0.0F, -1.2F, -0.8F, 4.6F, 1.2F, 1.6F, none),
				PartPose.offsetAndRotation(0.1F, -1.8F, 0.0F, 0.0F, 0.0F, -0.42F));
		// 三枚环绕漂浮的绿芒光点
		PartDefinition orbit = root.addOrReplaceChild("orbit", CubeListBuilder.create(), PartPose.offset(0.0F, 12.0F, 0.0F));
		orbit.addOrReplaceChild("spark_a", CubeListBuilder.create().texOffs(48, 0).addBox(-1.25F, -1.25F, -1.25F, 2.5F, 2.5F, 2.5F, none), PartPose.offset(8.0F, -3.5F, 0.0F));
		orbit.addOrReplaceChild("spark_b", CubeListBuilder.create().texOffs(48, 0).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, none), PartPose.offset(-4.0F, 4.5F, 7.0F));
		orbit.addOrReplaceChild("spark_c", CubeListBuilder.create().texOffs(48, 0).addBox(-0.8F, -0.8F, -0.8F, 1.6F, 1.6F, 1.6F, none), PartPose.offset(-5.5F, -5.0F, -5.5F));
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	@Override
	public void setupAnim(NatureSpiritRenderState state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		float bob = Mth.sin(age * 0.10F) * 0.9F;
		this.ball.y = 12.0F + bob;
		this.ball.yRot = Mth.sin(age * 0.035F) * 0.22F;
		this.ball.xRot = Mth.sin(age * 0.05F) * 0.08F;
		float pulse = 1.0F + Mth.sin(age * 0.18F) * 0.035F;
		this.ball.xScale = pulse;
		this.ball.yScale = pulse;
		this.ball.zScale = pulse;
		this.orbit.y = 12.0F + bob * 0.65F;
		this.orbit.yRot = age * 0.085F;
		this.orbit.xRot = 0.22F + Mth.sin(age * 0.04F) * 0.12F;
		this.sprout.y = 6.0F + bob * 0.95F;
		this.sprout.zRot = Mth.sin(age * 0.055F) * 0.10F;
		this.leafLeft.zRot = 0.42F + Mth.sin(age * 0.11F) * 0.14F;
		this.leafRight.zRot = -0.42F - Mth.sin(age * 0.11F + 0.6F) * 0.14F;
	}
}
