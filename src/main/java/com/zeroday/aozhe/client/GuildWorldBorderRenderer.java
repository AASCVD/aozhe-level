package com.zeroday.aozhe.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 从原版 WorldBorderRenderer 复制并改造的多公会边界渲染器：
 * 使用原版 FORCEFIELD_LOCATION(forcefield.png)、RenderPipelines.WORLD_BORDER、
 * POSITION_TEX 顶点格式、原版 UV 平铺/滚动偏移与动态变换，支持同时绘制多个矩形公会边界。
 */
public final class GuildWorldBorderRenderer {
	public static final Identifier FORCEFIELD_LOCATION = WorldBorderRenderer.FORCEFIELD_LOCATION;
	private static final double RENDERING_OFFSET = 0.01;
	private static final int GUILD_BORDER_TINT = 0x66A6FF;
	private static final Object DRAW_CONTEXT = new Object();
	private static final List<BorderBuffer> BUFFERS = new ArrayList<>();
	private static final RenderSystem.AutoStorageIndexBuffer INDICES = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);

	private GuildWorldBorderRenderer() {
	}

	private static final class BorderBuffer {
		private final GpuBuffer buffer = RenderSystem.getDevice().createBuffer(
				() -> "Guild world border vertex buffer", 40,
				16L * (long) DefaultVertexFormat.POSITION_TEX.getVertexSize());

		private void rebuild(double borderMinX, double borderMaxX, double borderMinZ, double borderMaxZ,
				double renderDistance, double cameraX, double cameraZ, float halfHeightY, float v1, float v0) {
			try (ByteBufferBuilder byteBufferBuilder = ByteBufferBuilder.exactlySized(
					DefaultVertexFormat.POSITION_TEX.getVertexSize() * 4 * 4)) {
				double minZ = Math.max((double) Mth.floor(cameraZ - renderDistance), borderMinZ);
				double maxZ = Math.min((double) Mth.ceil(cameraZ + renderDistance), borderMaxZ);
				float u0z = (float) (Mth.floor(minZ) & 1) * 0.5F;
				float u1z = (float) (maxZ - minZ) / 2.0F;
				double minX = Math.max((double) Mth.floor(cameraX - renderDistance), borderMinX);
				double maxX = Math.min((double) Mth.ceil(cameraX + renderDistance), borderMaxX);
				float u0x = (float) (Mth.floor(minX) & 1) * 0.5F;
				float u1x = (float) (maxX - minX) / 2.0F;
				BufferBuilder builder = new BufferBuilder(byteBufferBuilder, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX);
				// 北侧(固定z=maxZ)
				builder.addVertex(0.0F, -halfHeightY, (float) (borderMaxZ - minZ)).setUv(u0x, v1);
				builder.addVertex((float) (maxX - minX), -halfHeightY, (float) (borderMaxZ - minZ)).setUv(u1x + u0x, v1);
				builder.addVertex((float) (maxX - minX), halfHeightY, (float) (borderMaxZ - minZ)).setUv(u1x + u0x, v0);
				builder.addVertex(0.0F, halfHeightY, (float) (borderMaxZ - minZ)).setUv(u0x, v0);
				// 西侧(固定x=0, z=0..maxZ-minZ)
				builder.addVertex(0.0F, -halfHeightY, 0.0F).setUv(u0z, v1);
				builder.addVertex(0.0F, -halfHeightY, (float) (maxZ - minZ)).setUv(u1z + u0z, v1);
				builder.addVertex(0.0F, halfHeightY, (float) (maxZ - minZ)).setUv(u1z + u0z, v0);
				builder.addVertex(0.0F, halfHeightY, 0.0F).setUv(u0z, v0);
				// 南侧(固定z=0)
				builder.addVertex((float) (maxX - minX), -halfHeightY, 0.0F).setUv(u0x, v1);
				builder.addVertex(0.0F, -halfHeightY, 0.0F).setUv(u1x + u0x, v1);
				builder.addVertex(0.0F, halfHeightY, 0.0F).setUv(u1x + u0x, v0);
				builder.addVertex((float) (maxX - minX), halfHeightY, 0.0F).setUv(u0x, v0);
				// 东侧(固定x=maxX-minX)
				builder.addVertex((float) (borderMaxX - minX), -halfHeightY, (float) (maxZ - minZ)).setUv(u0z, v1);
				builder.addVertex((float) (borderMaxX - minX), -halfHeightY, 0.0F).setUv(u1z + u0z, v1);
				builder.addVertex((float) (borderMaxX - minX), halfHeightY, 0.0F).setUv(u1z + u0z, v0);
				builder.addVertex((float) (borderMaxX - minX), halfHeightY, (float) (maxZ - minZ)).setUv(u0z, v0);
				try (MeshData meshData = builder.buildOrThrow()) {
					RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.buffer.slice(), meshData.vertexBuffer());
				}
			}
		}

		private void close() {
			this.buffer.close();
		}
	}

	private record PreparedBorder(BorderBuffer buffer, double borderMinX, double borderMaxX,
			double borderMinZ, double borderMaxZ, double minX, double minZ, float alpha) {
	}

	private static final List<PreparedBorder> PREPARED = new ArrayList<>();

	/** 原版 WorldBorderRenderer.prepare HEAD 调用：在 RenderPass 打开之前重建全部可见公会边界顶点缓冲。 */
	public static void prepareGuildBorders(Vec3 cameraPos, double renderDistance) {
		PREPARED.clear();
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null || cameraPos == null || renderDistance <= 0.0) {
			return;
		}
		List<double[]> borders = new ArrayList<>();
		for (Entity entity : minecraft.level.entitiesForRendering()) {
			if (!(entity instanceof SpellVfxEntity vfx) || vfx.isRemoved()
					|| vfx.getType() != SpellVfxEntities.GUILD_SHIELD_VFX) {
				continue;
			}
			int half = vfx.syncedVfxStyle();
			if (half <= 0) {
				continue;
			}
			double minX = vfx.getX() - half;
			double maxX = vfx.getX() + half;
			double minZ = vfx.getZ() - half;
			double maxZ = vfx.getZ() + half;
			if (isBorderInvisible(cameraPos, minX, maxX, minZ, maxZ, renderDistance)) {
				continue;
			}
			borders.add(new double[]{minX, maxX, minZ, maxZ});
		}
		if (borders.isEmpty()) {
			return;
		}
		while (BUFFERS.size() < borders.size()) {
			BUFFERS.add(new BorderBuffer());
		}
		float halfHeightY = 256.0F;
		float v0 = -(float) Mth.frac(cameraPos.y * 0.5);
		float v1 = v0 + halfHeightY;
		for (int i = 0; i < borders.size(); i++) {
			double[] box = borders.get(i);
			double borderMinX = box[0] + RENDERING_OFFSET;
			double borderMaxX = box[1] - RENDERING_OFFSET;
			double borderMinZ = box[2] + RENDERING_OFFSET;
			double borderMaxZ = box[3] - RENDERING_OFFSET;
			if (borderMaxX <= borderMinX || borderMaxZ <= borderMinZ) {
				continue;
			}
			double minZ = Math.max((double) Mth.floor(cameraPos.z - renderDistance), borderMinZ);
			double maxZ = Math.min((double) Mth.ceil(cameraPos.z + renderDistance), borderMaxZ);
			double minX = Math.max((double) Mth.floor(cameraPos.x - renderDistance), borderMinX);
			double maxX = Math.min((double) Mth.ceil(cameraPos.x + renderDistance), borderMaxX);
			if (maxZ < minZ || maxX < minX) {
				continue;
			}
			double distance = distanceToBorder(cameraPos.x, cameraPos.z, borderMinX, borderMaxX, borderMinZ, borderMaxZ);
			double alpha = 1.0 - distance / renderDistance;
			alpha = Math.pow(Math.max(0.0, alpha), 4.0);
			alpha = Mth.clamp(alpha, 0.0, 1.0);
			if (alpha <= 0.0001) {
				continue;
			}
			BorderBuffer bb = BUFFERS.get(i);
			bb.rebuild(borderMinX, borderMaxX, borderMinZ, borderMaxZ, renderDistance,
					cameraPos.x, cameraPos.z, halfHeightY, v1, v0);
			PREPARED.add(new PreparedBorder(bb, borderMinX, borderMaxX, borderMinZ, borderMaxZ,
					minX, minZ, (float) alpha));
		}
	}

	/** 原版 WorldBorderRenderer.render HEAD 调用：只绑定已准备好的缓冲并提交绘制，绝不写GPU缓冲。 */
	public static void renderGuildBorders(RenderPass renderPass, Vec3 cameraPos, double renderDistance) {
		if (PREPARED.isEmpty() || cameraPos == null) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		TextureManager textureManager = minecraft.getTextureManager();
		AbstractTexture texture = textureManager.getTexture(FORCEFIELD_LOCATION);
		if (texture == null) {
			return;
		}
		int r = ARGB.red(GUILD_BORDER_TINT);
		int g = ARGB.green(GUILD_BORDER_TINT);
		int b = ARGB.blue(GUILD_BORDER_TINT);
		float red = r / 255.0F;
		float green = g / 255.0F;
		float blue = b / 255.0F;
		float scroll = (Util.getMillis() % 3000L) / 3000.0F;
		RenderPipeline pipeline = RenderPipelines.WORLD_BORDER;
		renderPass.pushDebugGroup(() -> "Guild World Borders");
		INDICES.requestIndexCount(24);
		GpuBuffer indexBuffer = INDICES.getBuffer();
		for (PreparedBorder border : PREPARED) {
			DynamicGpuData uniforms = RenderSystem.getDynamicUniforms();
			GpuBufferSlice dynamicTransforms = uniforms.writeTransform(RenderSystem.getModelViewMatrixCopy(),
					new Vector4f(red, green, blue, border.alpha()),
					new Vector3f((float) (border.minX() - cameraPos.x), (float) (-cameraPos.y),
							(float) (border.minZ() - cameraPos.z)),
					new Matrix4f().translation(scroll, scroll, 0.0F));
			renderPass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
			RenderSystem.bindDefaultUniforms(renderPass);
			renderPass.setUniform("DynamicTransforms", dynamicTransforms);
			renderPass.setIndexBuffer(indexBuffer, INDICES.type());
			renderPass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
			renderPass.setVertexBuffer(0, border.buffer().buffer.slice());
			List<RenderPass.Draw<Object>> draws = new ArrayList<>(4);
			for (int side = 0; side < 4; side++) {
				draws.add(new RenderPass.Draw<>(0, border.buffer().buffer, indexBuffer, INDICES.type(), 6 * side, 6, 0));
			}
			renderPass.drawMultipleIndexed(draws, null, null, Collections.emptyList(), DRAW_CONTEXT);
		}
		renderPass.popDebugGroup();
	}

	private static boolean isBorderInvisible(Vec3 camera, double minX, double maxX, double minZ, double maxZ, double renderDistance) {
		double x = camera.x;
		double z = camera.z;
		boolean deepInside = x < maxX - renderDistance && x > minX + renderDistance
				&& z < maxZ - renderDistance && z > minZ + renderDistance;
		boolean tooFar = x < minX - renderDistance || x > maxX + renderDistance
				|| z < minZ - renderDistance || z > maxZ + renderDistance;
		return deepInside || tooFar;
	}

	private static double distanceToBorder(double x, double z, double minX, double maxX, double minZ, double maxZ) {
		double left = Math.abs(x - minX);
		double right = Math.abs(maxX - x);
		double nearZ = Math.abs(z - minZ);
		double farZ = Math.abs(maxZ - z);
		return Math.min(Math.min(left, right), Math.min(nearZ, farZ));
	}
}
