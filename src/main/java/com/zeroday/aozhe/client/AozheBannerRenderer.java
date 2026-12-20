package com.zeroday.aozhe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zeroday.aozhe.entity.AozheTauntBannerEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 嘲讽旗自绘渲染：木质旗杆、飘动红旗 + 金边与菱形徽记、底部金色旗座、地面嘲讽光环与顶部血条。
 * 使用 debugQuads 无雾顶点色管线（与法术特效一致）。
 */
public final class AozheBannerRenderer extends EntityRenderer<AozheTauntBannerEntity, AozheBannerRenderer.BannerRenderState> {
	private static final float[] WOOD_DARK = {0.24F, 0.16F, 0.10F};
	private static final float[] WOOD = {0.58F, 0.40F, 0.24F};
	private static final float[] WOOD_LIGHT = {0.78F, 0.58F, 0.36F};
	private static final float[] GOLD = {1.0F, 0.86F, 0.44F};
	private static final float[] GOLD_LIGHT = {1.0F, 0.95F, 0.72F};
	private static final float[] RED_DARK = {0.42F, 0.06F, 0.09F};
	private static final float[] RED = {0.80F, 0.12F, 0.17F};
	private static final float[] RED_LIGHT = {0.98F, 0.25F, 0.28F};
	private static final float[] WHITE = {1.0F, 1.0F, 1.0F};
	private static final float[] DARK = {0.06F, 0.05F, 0.06F};
	private static final float[] HEALTH_GREEN = {0.35F, 0.90F, 0.45F};
	private static final float[] HEALTH_GOLD = {1.0F, 0.82F, 0.35F};
	private static final float[] HEALTH_RED = {0.95F, 0.26F, 0.24F};

	public static final class BannerRenderState extends EntityRenderState {
		public float healthRatio = 1.0F;
		public float ageInTicks;
		public int seedId;
	}

	public AozheBannerRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.35F;
		this.shadowStrength = 0.65F;
	}

	@Override
	public BannerRenderState createRenderState() {
		return new BannerRenderState();
	}

	@Override
	protected AABB getBoundingBoxForCulling(AozheTauntBannerEntity entity, float partialTick) {
		return entity.getBoundingBox().inflate(3.0);
	}

	@Override
	public void extractRenderState(AozheTauntBannerEntity entity, BannerRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		float max = entity.getMaxHealth();
		state.healthRatio = max > 0.0F ? Math.max(0.0F, Math.min(1.0F, entity.getHealth() / max)) : 1.0F;
		state.ageInTicks = entity.tickCount + partialTick;
		state.seedId = entity.getId();
	}

	@Override
	public void submit(BannerRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
			Quaternionf orientation = camera.orientation;
			Vector3f right = orientation.transform(new Vector3f(1.0F, 0.0F, 0.0F), new Vector3f());
			Vector3f up = orientation.transform(new Vector3f(0.0F, 1.0F, 0.0F), new Vector3f());
			double age = state.ageInTicks / 20.0;
			float pulse = 0.78F + 0.22F * (float) Math.sin(age * 3.6 + state.seedId);
			// 地面嘲讽光环（世界水平面）
			groundRing(vc, pose, 0.0, 0.04, 0.0, 1.05 + 0.08 * Math.sin(age * 2.6), 0.075, RED, 0.72F * pulse, 30);
			groundRing(vc, pose, 0.0, 0.05, 0.0, 0.72, 0.045, GOLD, 0.66F * pulse, 26);
			double pulseR = 1.4 + ((age * 1.6) % 1.0) * 2.2;
			float pulseA = (float) Math.max(0.0, 1.0 - (((age * 1.6) % 1.0)));
			groundRing(vc, pose, 0.0, 0.06, 0.0, pulseR, 0.035, RED_LIGHT, 0.42F * pulseA, 32);
			// 旗座：石/金底座
			quad(vc, pose, right, up, 0.0, 0.12, 0.0, 0.34, 0.09, WOOD_DARK, 1.0F);
			quad(vc, pose, right, up, 0.0, 0.18, 0.0, 0.27, 0.06, GOLD, 0.95F);
			quad(vc, pose, right, up, 0.0, 0.23, 0.0, 0.18, 0.035, GOLD_LIGHT, 0.95F);
			diamond(vc, pose, right, up, 0.0, 0.42, 0.0, 0.14, GOLD, 0.95F);
			diamond(vc, pose, right, up, 0.0, 0.42, 0.0, 0.075, RED_LIGHT, 0.95F);
			// 旗杆（木色主体 + 高光 + 金箍）
			quad(vc, pose, right, up, 0.0, 1.62, 0.0, 0.075, 1.38, WOOD_DARK, 1.0F);
			quad(vc, pose, right, up, 0.022, 1.62, 0.0, 0.045, 1.36, WOOD, 1.0F);
			quad(vc, pose, right, up, 0.045, 1.75, 0.0, 0.018, 1.1, WOOD_LIGHT, 0.95F);
			quad(vc, pose, right, up, 0.0, 1.05, 0.0, 0.095, 0.055, GOLD, 0.95F);
			quad(vc, pose, right, up, 0.0, 2.55, 0.0, 0.095, 0.055, GOLD, 0.95F);
			// 旗顶枪尖/金珠
			diamond(vc, pose, right, up, 0.0, 3.03, 0.0, 0.16, GOLD, 0.98F);
			diamond(vc, pose, right, up, 0.0, 3.03, 0.0, 0.085, GOLD_LIGHT, 0.98F);
			diamond(vc, pose, right, up, 0.0, 3.24, 0.0, 0.065, WHITE, 0.95F);
			// 红旗：三幅布面模拟飘动褶皱
			double wave = Math.sin(age * 3.0 + state.seedId) * 0.055;
			double wave2 = Math.sin(age * 3.0 + 1.2 + state.seedId) * 0.035;
			double fx = 0.47;
			double fy = 2.02;
			// 深色底边/轮廓
			quad(vc, pose, right, up, fx + wave, fy, 0.0, 0.43, 0.68, RED_DARK, 1.0F);
			// 旗面三幅渐亮褶皱
			quad(vc, pose, right, up, fx - 0.25 + wave2, fy + 0.01, 0.0, 0.16, 0.63, RED, 0.98F);
			quad(vc, pose, right, up, fx + 0.02 + wave, fy, 0.0, 0.13, 0.64, RED_LIGHT, 0.98F);
			quad(vc, pose, right, up, fx + 0.26 + wave2, fy - 0.01, 0.0, 0.13, 0.63, RED, 0.98F);
			// 上下金边
			quad(vc, pose, right, up, fx + wave, fy + 0.65, 0.0, 0.40, 0.035, GOLD, 0.95F);
			quad(vc, pose, right, up, fx + wave, fy - 0.65, 0.0, 0.40, 0.035, GOLD, 0.95F);
			quad(vc, pose, right, up, fx - 0.41 + wave, fy, 0.0, 0.025, 0.63, GOLD, 0.85F);
			// 旗面中央金色菱形徽记 + 暗红内纹
			diamond(vc, pose, right, up, fx + wave, fy + 0.02, 0.02, 0.30, GOLD, 0.98F);
			diamond(vc, pose, right, up, fx + wave, fy + 0.02, 0.03, 0.21, RED_DARK, 0.95F);
			diamond(vc, pose, right, up, fx + wave, fy + 0.02, 0.04, 0.11, GOLD_LIGHT, 0.98F);
			// 旗角飘带
			quad(vc, pose, right, up, fx + 0.46 + wave * 2.0, fy - 0.42, 0.0, 0.055, 0.20, RED_DARK, 0.90F);
			quad(vc, pose, right, up, fx + 0.40 + wave * 2.0, fy - 0.24, 0.0, 0.035, 0.16, GOLD, 0.75F);
			// 环绕嘲讽火花
			for (int i = 0; i < 10; i++) {
				double ang = age * 1.8 + i * (Math.PI * 2.0 / 10.0);
				double r = 0.72 + 0.08 * Math.sin(age * 4.0 + i * 1.7);
				double x = Math.cos(ang) * r;
				double z = Math.sin(ang) * r;
				double y = 0.55 + 1.9 * (0.5 + 0.5 * Math.sin(age * 2.8 + i * 1.3));
				// 以相机平面近似 billboard 菱形
				diamondAtWorld(vc, pose, right, up, x, y, z, 0.075, i % 2 == 0 ? RED_LIGHT : GOLD, 0.85F * pulse);
				if (i % 3 == 0) {
					orb(vc, pose, right, up, x, y, z, 0.17, RED, 0.28F * pulse);
				}
			}
			// 顶部血条（只在受损或一直显示）
			double barY = 3.62;
			quad(vc, pose, right, up, 0.0, barY, 0.0, 0.52, 0.085, DARK, 0.85F);
			quad(vc, pose, right, up, 0.0, barY, 0.01, 0.50, 0.065, GOLD, 0.55F);
			quad(vc, pose, right, up, 0.0, barY, 0.02, 0.46, 0.045, DARK, 0.95F);
			float ratio = Math.max(0.0F, Math.min(1.0F, state.healthRatio));
			float[] hc = ratio > 0.5F ? HEALTH_GREEN : (ratio > 0.25F ? HEALTH_GOLD : HEALTH_RED);
			if (ratio > 0.0F) {
				double half = 0.46 * ratio;
				double offset = -0.46 + half;
				quadOffset(vc, pose, right, up, offset, barY, 0.03, half, 0.042, hc, 0.98F);
			}
		});
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, double x, double y, double z, float[] c, float a) {
		vc.addVertex(pose, (float) x, (float) y, (float) z).setColor(c[0], c[1], c[2], Math.max(0.0F, Math.min(1.0F, a)));
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double halfW, double halfH, float[] c, float a) {
		quadOffset(vc, pose, right, up, cx, cy, cz, halfW, halfH, c, a);
	}

	/** 以 right 方向为偏移的相机平面矩形：中心 = right*cx + up*cy + forward*cz（此处 cz 用作微小明暗层深度偏移，沿视线可以忽略）。 */
	private static void quadOffset(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double halfW, double halfH, float[] c, float a) {
		double x0 = right.x * (cx - halfW) + up.x * (cy - halfH);
		double y0 = right.y * (cx - halfW) + up.y * (cy - halfH);
		double z0 = right.z * (cx - halfW) + up.z * (cy - halfH);
		double x1 = right.x * (cx + halfW) + up.x * (cy - halfH);
		double y1 = right.y * (cx + halfW) + up.y * (cy - halfH);
		double z1 = right.z * (cx + halfW) + up.z * (cy - halfH);
		double x2 = right.x * (cx + halfW) + up.x * (cy + halfH);
		double y2 = right.y * (cx + halfW) + up.y * (cy + halfH);
		double z2 = right.z * (cx + halfW) + up.z * (cy + halfH);
		double x3 = right.x * (cx - halfW) + up.x * (cy + halfH);
		double y3 = right.y * (cx - halfW) + up.y * (cy + halfH);
		double z3 = right.z * (cx - halfW) + up.z * (cy + halfH);
		vertex(vc, pose, x0, y0, z0, c, a);
		vertex(vc, pose, x1, y1, z1, c, a);
		vertex(vc, pose, x2, y2, z2, c, a);
		vertex(vc, pose, x3, y3, z3, c, a);
	}

	private static void diamond(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double size, float[] c, float a) {
		double xT = right.x * cx + up.x * (cy + size), yT = right.y * cx + up.y * (cy + size), zT = right.z * cx + up.z * (cy + size);
		double xR = right.x * (cx + size) + up.x * cy, yR = right.y * (cx + size) + up.y * cy, zR = right.z * (cx + size) + up.z * cy;
		double xB = right.x * cx + up.x * (cy - size), yB = right.y * cx + up.y * (cy - size), zB = right.z * cx + up.z * (cy - size);
		double xL = right.x * (cx - size) + up.x * cy, yL = right.y * (cx - size) + up.y * cy, zL = right.z * (cx - size) + up.z * cy;
		vertex(vc, pose, xT, yT, zT, c, a);
		vertex(vc, pose, xR, yR, zR, c, a);
		vertex(vc, pose, xB, yB, zB, c, a);
		vertex(vc, pose, xL, yL, zL, c, a);
	}

	private static void diamondAtWorld(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double wx, double wy, double wz, double size, float[] c, float a) {
		// 世界坐标点投影为相机平面局部偏移（近似：只使用 right/up 投影）
		double cx = wx * right.x + wy * right.y + wz * right.z;
		double cy = wx * up.x + wy * up.y + wz * up.z;
		diamond(vc, pose, right, up, cx, cy, 0.0, size, c, a);
	}

	private static void orb(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double wx, double wy, double wz, double radius, float[] c, float a) {
		double cx = wx * right.x + wy * right.y + wz * right.z;
		double cy = wx * up.x + wy * up.y + wz * up.z;
		// 八边形近似
		double[] px = new double[8];
		double[] py = new double[8];
		for (int i = 0; i < 8; i++) {
			double ang = i * Math.PI / 4.0;
			px[i] = cx + Math.cos(ang) * radius;
			py[i] = cy + Math.sin(ang) * radius;
		}
		for (int i = 0; i < 8; i++) {
			int j = (i + 1) % 8;
			double ax = right.x * cx + up.x * cy, ay = right.y * cx + up.y * cy, az = right.z * cx + up.z * cy;
			double bx = right.x * px[i] + up.x * py[i], by = right.y * px[i] + up.y * py[i], bz = right.z * px[i] + up.z * py[i];
			double dx = right.x * px[j] + up.x * py[j], dy = right.y * px[j] + up.y * py[j], dz = right.z * px[j] + up.z * py[j];
			vertex(vc, pose, ax, ay, az, c, a);
			vertex(vc, pose, bx, by, bz, c, a);
			vertex(vc, pose, dx, dy, dz, c, a);
			vertex(vc, pose, ax, ay, az, c, a);
		}
	}

	/** 世界水平面地面环（XZ 平面）。 */
	private static void groundRing(VertexConsumer vc, PoseStack.Pose pose, double cx, double cy, double cz,
			double radius, double thickness, float[] c, float a, int segments) {
		for (int i = 0; i < segments; i++) {
			double a0 = i * (Math.PI * 2.0 / segments);
			double a1 = (i + 1) * (Math.PI * 2.0 / segments);
			double x0 = cx + Math.cos(a0) * radius, z0 = cz + Math.sin(a0) * radius;
			double x1 = cx + Math.cos(a1) * radius, z1 = cz + Math.sin(a1) * radius;
			double in0x = cx + Math.cos(a0) * (radius - thickness), in0z = cz + Math.sin(a0) * (radius - thickness);
			double in1x = cx + Math.cos(a1) * (radius - thickness), in1z = cz + Math.sin(a1) * (radius - thickness);
			vertex(vc, pose, x0, cy, z0, c, a);
			vertex(vc, pose, x1, cy, z1, c, a);
			vertex(vc, pose, in1x, cy, in1z, c, a);
			vertex(vc, pose, in0x, cy, in0z, c, a);
		}
	}
}
