package com.zeroday.aozhe.client;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.animal.cow.CowModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.CowRenderState;

/**
 * 巨牛模型：直接沿用原版 CowModel 的牛体/头/口鼻/双角/四肢几何与步态动画（保证是玩家熟悉的牛形），
 * 在肩部额外叠加一层宽厚的驼峰方块，并使用深色野牛配色贴图 + 整体放大渲染。
 */
public final class GiantBullModel extends QuadrupedModel<CowRenderState> {
	public GiantBullModel() {
		super(buildRoot());
	}

	private static ModelPart buildRoot() {
		MeshDefinition mesh = CowModel.createBaseCowModel();
		// 野牛肩峰：位于前躯上方，宽10×高6×长12（复用深色牛身贴图区域）
		mesh.getRoot().addOrReplaceChild("bison_hump",
				CubeListBuilder.create().texOffs(18, 4).addBox(-5.0F, -3.0F, -8.0F, 10, 6, 12),
				PartPose.offset(0.0F, 0.5F, -2.0F));
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}
}
