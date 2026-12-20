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
 * 冰魔 3D 体素模型（重制版）：类人冰甲魔物，所有旋转部件均以自身中心为枢轴避免错位。
 * 结构：头（双弯角+冰冠）、冰晶胸甲、肩甲与冰刺、冰爪、护膝、披风、右手持极冰法杖（杆+金箍+雪花冰晶头）。
 * 贴图 128×128（textures/entity/ice_demon.png），各部件 UV 与贴图绘制脚本一致。
 */
public final class IceDemonModel extends EntityModel<IceDemonRenderState> {
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart rightArm;
	private final ModelPart leftArm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;
	private final ModelPart cape;

	public IceDemonModel() {
		super(buildRoot());
		ModelPart root = this.root;
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.rightArm = root.getChild("right_arm");
		this.leftArm = root.getChild("left_arm");
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
		this.cape = root.getChild("cape");
	}

	public static ModelPart buildRoot() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeDeformation none = CubeDeformation.NONE;

		// ===== 头部 8×8×8 =====
		PartDefinition head = root.addOrReplaceChild("head",
				CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, none),
				PartPose.ZERO);
		// 双弯角：单部件双段连续方块，以头侧为枢轴向上外弯曲，杜绝漂浮错位
		head.addOrReplaceChild("horn_right",
				CubeListBuilder.create().texOffs(0, 44)
						.addBox(-1.5F, -7.0F, -1.5F, 3, 8, 3, none)
						.addBox(-1.0F, -11.0F, -1.0F, 2, 4, 2, none),
				PartPose.offsetAndRotation(-4.0F, -6.6F, 0.0F, 0.0F, 0.0F, 0.48F));
		head.addOrReplaceChild("horn_left",
				CubeListBuilder.create().texOffs(0, 44).mirror()
						.addBox(-1.5F, -7.0F, -1.5F, 3, 8, 3, none)
						.addBox(-1.0F, -11.0F, -1.0F, 2, 4, 2, none),
				PartPose.offsetAndRotation(4.0F, -6.6F, 0.0F, 0.0F, 0.0F, -0.48F));
		// 冰冠尖刺（以各自底部为枢轴）
		head.addOrReplaceChild("crown_mid",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.0F, -5.0F, -1.0F, 2, 5, 2, none),
				PartPose.offset(0.0F, -7.9F, 0.0F));
		head.addOrReplaceChild("crown_right",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.0F, -4.0F, -1.0F, 2, 4, 2, none),
				PartPose.offsetAndRotation(-2.8F, -7.7F, 0.0F, 0.0F, 0.0F, 0.24F));
		head.addOrReplaceChild("crown_left",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.0F, -4.0F, -1.0F, 2, 4, 2, none),
				PartPose.offsetAndRotation(2.8F, -7.7F, 0.0F, 0.0F, 0.0F, -0.24F));
		head.addOrReplaceChild("crown_front",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.5F, -3.5F, -0.8F, 3, 4, 1.6F, none),
				PartPose.offsetAndRotation(0.0F, -7.8F, -3.4F, -0.25F, 0.0F, 0.0F));
		// 冰晶颚甲/面颊护甲（贴于脸侧）
		head.addOrReplaceChild("cheek_right",
				CubeListBuilder.create().texOffs(40, 48).addBox(-0.8F, -2.5F, -2.0F, 1.6F, 5, 4, none),
				PartPose.offset(-4.1F, -1.8F, 0.0F));
		head.addOrReplaceChild("cheek_left",
				CubeListBuilder.create().texOffs(40, 48).addBox(-0.8F, -2.5F, -2.0F, 1.6F, 5, 4, none),
				PartPose.offset(4.1F, -1.8F, 0.0F));

		// ===== 躯干 8×12×4 =====
		PartDefinition body = root.addOrReplaceChild("body",
				CubeListBuilder.create().texOffs(40, 0).addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, none),
				PartPose.ZERO);
		// 胸甲片（贴在前胸）
		body.addOrReplaceChild("chest_plate",
				CubeListBuilder.create().texOffs(40, 48).addBox(-3.0F, -3.0F, -0.5F, 6, 6, 1, none),
				PartPose.offset(0.0F, 4.0F, -2.4F));
		// 胸口冰晶菱形（以自身中心为枢轴旋转 45°）
		body.addOrReplaceChild("chest_crystal",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.8F, -1.8F, -0.7F, 3.6F, 3.6F, 1.4F, none),
				PartPose.offsetAndRotation(0.0F, 5.4F, -3.0F, 0.0F, 0.0F, 0.785F));
		// 腰带与腰扣
		body.addOrReplaceChild("belt",
				CubeListBuilder.create().texOffs(40, 48).addBox(-4.3F, -0.9F, -2.3F, 8.6F, 1.8F, 4.6F, none),
				PartPose.offset(0.0F, 10.5F, 0.0F));
		body.addOrReplaceChild("belt_gem",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.3F, -1.3F, -0.6F, 2.6F, 2.6F, 1.2F, none),
				PartPose.offsetAndRotation(0.0F, 10.5F, -2.7F, 0.0F, 0.0F, 0.785F));
		// 背部脊刺
		body.addOrReplaceChild("back_spike_a",
				CubeListBuilder.create().texOffs(0, 44).addBox(-1.0F, -3.0F, -1.0F, 2, 4, 2, none),
				PartPose.offsetAndRotation(0.0F, 4.0F, 2.5F, -0.7F, 0.0F, 0.0F));
		body.addOrReplaceChild("back_spike_b",
				CubeListBuilder.create().texOffs(0, 44).addBox(-0.9F, -2.5F, -0.9F, 1.8F, 3.5F, 1.8F, none),
				PartPose.offsetAndRotation(0.0F, 8.0F, 2.5F, -0.85F, 0.0F, 0.0F));

		// ===== 披风 =====
		root.addOrReplaceChild("cape",
				CubeListBuilder.create().texOffs(40, 22).addBox(-6.0F, 0.0F, 0.0F, 12, 18, 1, none),
				PartPose.offsetAndRotation(0.0F, 1.0F, 2.2F, 0.10F, 0.0F, 0.0F));

		// ===== 右臂（持杖侧） =====
		PartDefinition rightArm = root.addOrReplaceChild("right_arm",
				CubeListBuilder.create().texOffs(72, 0).addBox(-2.0F, -1.0F, -2.0F, 4, 12, 4, none),
				PartPose.offset(-6.0F, 2.0F, 0.0F));
		rightArm.addOrReplaceChild("right_pauldron",
				CubeListBuilder.create().texOffs(40, 48).addBox(-4.2F, -2.4F, -3.0F, 6.6F, 4.2F, 6.0F, none),
				PartPose.ZERO);
		rightArm.addOrReplaceChild("right_spike_a",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.2F, -5.0F, -1.2F, 2.4F, 5, 2.4F, none),
				PartPose.offsetAndRotation(-2.8F, -1.8F, 0.0F, 0.0F, 0.0F, 0.58F));
		rightArm.addOrReplaceChild("right_spike_b",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.0F, -3.8F, -1.0F, 2, 3.8F, 2, none),
				PartPose.offsetAndRotation(-0.2F, -2.2F, 0.0F, 0.0F, 0.0F, 0.15F));
		rightArm.addOrReplaceChild("right_bracer",
				CubeListBuilder.create().texOffs(72, 0).addBox(-2.4F, -2.6F, -0.6F, 4.8F, 5.2F, 1.2F, none),
				PartPose.offset(0.0F, 6.5F, -2.2F));
		rightArm.addOrReplaceChild("right_claws",
				CubeListBuilder.create().texOffs(32, 64)
						.addBox(-1.9F, 0.0F, -1.3F, 1.1F, 2.8F, 1.1F, none)
						.addBox(-0.55F, 0.2F, -1.7F, 1.1F, 2.8F, 1.1F, none)
						.addBox(0.8F, 0.0F, -1.0F, 1.1F, 2.8F, 1.1F, none),
				PartPose.offset(0.0F, 10.6F, 0.0F));

		// ===== 左臂 =====
		PartDefinition leftArm = root.addOrReplaceChild("left_arm",
				CubeListBuilder.create().texOffs(72, 20).addBox(-2.0F, -1.0F, -2.0F, 4, 12, 4, none),
				PartPose.offset(6.0F, 2.0F, 0.0F));
		leftArm.addOrReplaceChild("left_pauldron",
				CubeListBuilder.create().texOffs(40, 48).mirror().addBox(-2.4F, -2.4F, -3.0F, 6.6F, 4.2F, 6.0F, none),
				PartPose.ZERO);
		leftArm.addOrReplaceChild("left_spike_a",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.2F, -5.0F, -1.2F, 2.4F, 5, 2.4F, none),
				PartPose.offsetAndRotation(2.8F, -1.8F, 0.0F, 0.0F, 0.0F, -0.58F));
		leftArm.addOrReplaceChild("left_spike_b",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.0F, -3.8F, -1.0F, 2, 3.8F, 2, none),
				PartPose.offsetAndRotation(0.2F, -2.2F, 0.0F, 0.0F, 0.0F, -0.15F));
		leftArm.addOrReplaceChild("left_bracer",
				CubeListBuilder.create().texOffs(72, 20).addBox(-2.4F, -2.6F, -0.6F, 4.8F, 5.2F, 1.2F, none),
				PartPose.offset(0.0F, 6.5F, -2.2F));
		leftArm.addOrReplaceChild("left_claws",
				CubeListBuilder.create().texOffs(32, 64)
						.addBox(-1.9F, 0.0F, -1.3F, 1.1F, 2.8F, 1.1F, none)
						.addBox(-0.55F, 0.2F, -1.7F, 1.1F, 2.8F, 1.1F, none)
						.addBox(0.8F, 0.0F, -1.0F, 1.1F, 2.8F, 1.1F, none),
				PartPose.offset(0.0F, 10.6F, 0.0F));

		// ===== 双腿 =====
		PartDefinition rightLeg = root.addOrReplaceChild("right_leg",
				CubeListBuilder.create().texOffs(0, 22).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, none),
				PartPose.offset(-2.1F, 12.0F, 0.0F));
		rightLeg.addOrReplaceChild("right_knee",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.6F, -2.0F, -3.0F, 3.2F, 4, 1.2F, none),
				PartPose.offset(0.0F, 3.2F, 0.0F));
		PartDefinition leftLeg = root.addOrReplaceChild("left_leg",
				CubeListBuilder.create().texOffs(20, 22).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, none),
				PartPose.offset(2.1F, 12.0F, 0.0F));
		leftLeg.addOrReplaceChild("left_knee",
				CubeListBuilder.create().texOffs(16, 44).addBox(-1.6F, -2.0F, -3.0F, 3.2F, 4, 1.2F, none),
				PartPose.offset(0.0F, 3.2F, 0.0F));

		return LayerDefinition.create(mesh, 128, 128).bakeRoot();
	}

	@Override
	public void setupAnim(IceDemonRenderState state) {
		super.setupAnim(state);
		float limbSwing = state.walkAnimationPos;
		float limbAmount = state.walkAnimationSpeed;
		float age = state.ageInTicks;
		float cast = state.castAnim > 0.0F ? 1.0F - state.castAnim / 14.0F : 0.0F;
		float raise = state.castAnim > 0.0F ? Mth.sin(Math.max(0.0F, Math.min(1.0F, cast)) * (float) Math.PI) : 0.0F;
		// 头部跟随视线
		this.head.yRot = state.yRot * ((float) Math.PI / 180.0F) * 0.65F;
		this.head.xRot = state.xRot * ((float) Math.PI / 180.0F) * 0.55F + Mth.sin(age * 0.07F) * 0.025F - 0.18F * raise;
		// 行走摆腿 / 左臂摆动；右臂固定持杖姿态并轻微呼吸浮动
		float swing = Mth.cos(limbSwing * 0.6662F) * 0.95F * limbAmount;
		this.rightLeg.xRot = swing;
		this.leftLeg.xRot = -swing;
		this.leftArm.xRot = swing * 0.75F - 0.18F - Mth.sin(age * 0.08F) * 0.05F - 0.55F * raise;
		this.leftArm.zRot = 0.08F - Mth.sin(age * 0.07F) * 0.03F + 0.12F * raise;
		this.rightArm.xRot = -swing * 0.75F - 0.12F + Mth.sin(age * 0.09F) * 0.04F - 1.45F * raise;
		this.rightArm.zRot = -0.08F + Mth.sin(age * 0.06F) * 0.02F + 0.12F * raise;
		// 躯干轻微起伏 / 披风飘动 / 法杖施法浮动
		this.body.yRot = Mth.sin(age * 0.04F) * 0.025F;
		this.body.xRot = Mth.sin(age * 0.06F) * 0.012F - 0.05F * raise;
		this.cape.xRot = 0.14F + limbAmount * 0.16F + Mth.sin(age * 0.10F) * 0.06F;
		this.cape.zRot = Mth.sin(age * 0.08F) * 0.04F;
	}
}
