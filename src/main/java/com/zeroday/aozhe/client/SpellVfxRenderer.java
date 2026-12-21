package com.zeroday.aozhe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.entity.SpellVfxRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 世界空间自绘法术特效渲染器：通过 submitCustomGeometry + RenderTypes.lightning()（顶点色发光管线，非原版粒子）
 * 直接提交四边形网格。所有几何都在实体局部坐标中构造，顶点数量固定且很小（单个特效约 100~250 个四边形）。
 */
public final class SpellVfxRenderer extends EntityRenderer<SpellVfxEntity, SpellVfxRenderState> {
	private static final float[] GREEN = {0.42F, 1.0F, 0.72F};
	private static final float[] TEAL = {0.18F, 0.85F, 0.60F};
	private static final float[] CYAN = {0.48F, 0.91F, 1.0F};
	private static final float[] BLUE = {0.24F, 0.62F, 1.0F};
	private static final float[] GOLD = {1.0F, 0.89F, 0.52F};
	private static final float[] PINK = {1.0F, 0.60F, 0.76F};
	private static final float[] WHITE = {1.0F, 1.0F, 1.0F};

	public SpellVfxRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
		this.shadowStrength = 0.0F;
	}

	@Override
	public SpellVfxRenderState createRenderState() {
		return new SpellVfxRenderState();
	}

	/** 附着在宿主身上的持续特效（圣骑士盾/荆棘皮/疾风步/冰霜吟唱/雷链/镜盾/寒霜护甲）。 */
	private static boolean isOwnerAttachedKind(int kind) {
		return kind == 5 || kind == 8 || kind == 9 || kind == 14 || kind == 16 || kind == 20 || kind == 24;
	}

	@Override
	public boolean shouldRender(SpellVfxEntity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
		// 特效实体几何尺寸远大于 0.1 的碰撞箱，禁用原版视锥剔除并扩大剔除箱，避免飞行一段距离后整段特效被剔除
		return true;
	}

	@Override
	protected AABB getBoundingBoxForCulling(SpellVfxEntity entity, float partialTick) {
		return entity.getBoundingBox().inflate(6.0);
	}

	@Override
	public void extractRenderState(SpellVfxEntity entity, SpellVfxRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.kind = SpellVfxEntities.kindOf(entity.getType());
		// 附着特效逐帧读取宿主插值位置，避免网络位置包逐 tick 跳变造成跟随卡顿/抖动
		if (isOwnerAttachedKind(state.kind)) {
			int ownerId = entity.syncedOwnerEntityId();
			if (ownerId >= 0) {
				Entity owner = entity.level().getEntity(ownerId);
				if (owner != null) {
					state.x = owner.xo + (owner.getX() - owner.xo) * partialTick;
					state.y = owner.yo + (owner.getY() - owner.yo) * partialTick;
					state.z = owner.zo + (owner.getZ() - owner.zo) * partialTick;
				}
			}
		}
		state.chant = SpellVfxEntities.isChant(entity.getType());
		state.progress = Math.max(0.0F, Math.min(1.0F, entity.clientProgress));
		Vec3 look = entity.getLookAngle();
		state.dirX = (float) look.x;
		state.dirY = (float) look.y;
		state.dirZ = (float) look.z;
		state.entityAge = entity.tickCount + partialTick;
		state.seedId = entity.getId();
		Vec3 linkEnd = entity.syncedLinkEnd();
		state.linkEndX = (float) linkEnd.x;
		state.linkEndY = (float) linkEnd.y;
		state.linkEndZ = (float) linkEnd.z;
		state.vfxStyle = entity.syncedVfxStyle();
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gameRenderer != null && minecraft.gameRenderer.mainCamera() != null) {
			Vec3 cameraPos = minecraft.gameRenderer.mainCamera().position();
			double dx = state.x - cameraPos.x;
			double dy = state.y - cameraPos.y;
			double dz = state.z - cameraPos.z;
			state.camDistSq = dx * dx + dy * dy + dz * dz;
		} else {
			state.camDistSq = 4096.0;
		}
	}

	@Override
	public void submit(SpellVfxRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.kind == 0) {
			return;
		}
		// 注意：RenderTypes.lightning() 的管线包含雾效，剑刃飞远会被雾吞掉；debugQuads 为无雾 POSITION_COLOR 管线
		collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vertexConsumer) -> {
			Quaternionf orientation = camera.orientation;
			Vector3f right = orientation.transform(new Vector3f(1.0F, 0.0F, 0.0F), new Vector3f());
			Vector3f up = orientation.transform(new Vector3f(0.0F, 1.0F, 0.0F), new Vector3f());
			if (state.chant) {
				renderChant(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 1) {
				renderHeal(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 2) {
				renderBlade(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 3) {
				renderHit(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 4) {
				renderThunder(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 5) {
				renderShield(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 6) {
				renderIceField(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 7) {
				renderVineField(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 8) {
				renderThorns(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 9) {
				renderWindStep(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 10) {
				renderFireOil(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 13) {
				renderShockArrow(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 14) {
				renderFrostChill(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 15) {
				renderThunderSpear(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 16) {
				renderThunderChain(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 17) {
				renderThunderChainStrike(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 18) {
				renderFrostBurst(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 19) {
				renderStoneWallBurst(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 20) {
				renderMirrorShield(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 21) {
				renderMirrorBurst(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 22) {
				renderRevealedTrap(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 23) {
				renderInsightEye(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 24) {
				renderFrostArmor(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 25) {
				renderFrostArmorTrigger(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 26) {
				renderShadowStep(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 27) {
				renderBannerBurst(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 28) {
				renderFallingIce(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 29) {
				renderGuildShield(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 30) {
				renderHolyBeam(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 31) {
				renderHolyBlessing(vertexConsumer, pose, state, right, up);
			} else if (state.kind == 32) {
				renderNatureOrb(vertexConsumer, pose, state, right, up);
			}
		});
	}

	// ============================== 几何原语 ==============================

	/** 公会领地保护罩边界：沿正方形领地边界绘制半透明能量幕墙、亮青色网格、金色顶栏与四角光柱、顶部悬浮符文，随时间脉冲。 */
	/** 自然绿球：vfxStyle 0=飞行光球（脉动+光晕+环），1=命中爆炸（扩散绿环+光球+地面绿环）。 */
	private static void renderNatureOrb(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float age = state.entityAge;
		if (state.vfxStyle == 1) {
			float t = Math.max(0.0F, Math.min(1.0F, age / 18.0F));
			float alpha = (1.0F - t) * 0.92F;
			billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, 1.0 + t * 1.8, GREEN, alpha);
			billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.7 + t * 2.6, 0.18 + t * 0.16, GREEN, alpha * 0.85F, 24);
			billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.35 + t * 1.7, 0.10 + t * 0.08, WHITE, alpha * 0.75F, 20);
			groundRing(vc, pose, 0.0, -1.0, 0.0, 0.6 + t * 2.2, 0.14 + t * 0.10, GREEN, alpha * 0.65F, 24);
		} else {
			float pulse = 1.0F + 0.12F * (float) Math.sin(age * 0.75F);
			billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, 0.48 * pulse, GREEN, 0.95F);
			billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, 0.24 * pulse, WHITE, 0.55F);
			billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.72 * pulse, 0.09, TEAL, 0.7F, 18);
			for (int i = 0; i < 3; i++) {
				double angle = age * 0.22 + i * (Math.PI * 2.0 / 3.0);
				double sx = Math.cos(angle) * 0.62;
				double sy = Math.sin(angle * 1.3) * 0.42;
				billboardOrb(vc, pose, right, up, sx, sy, 0.0, 0.11, GREEN, 0.8F);
			}
		}
	}

	private static void renderGuildShield(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state,
			Vector3f right, Vector3f up) {
		int half = state.vfxStyle;
		if (half <= 0) {
			return;
		}
		double h = half;
		double height = 18.0;
		double age = state.entityAge / 20.0;
		float pulse = 0.72F + 0.28F * (float) Math.sin(age * 2.4 + state.seedId * 0.3);
		float[] cyan = {0.30F, 0.86F, 1.0F};
		float[] ice = {0.72F, 0.96F, 1.0F};
		float[] gold = {1.0F, 0.84F, 0.36F};
		float[] purple = {0.62F, 0.42F, 1.0F};
		// 四面半透明能量幕墙（竖直渐变分带）
		double[] bandY = {0.0, 3.0, 6.0, 9.0, 12.0, 15.0, height};
		float[] bandA = {0.08F, 0.065F, 0.05F, 0.045F, 0.05F, 0.075F};
		for (int side = 0; side < 4; side++) {
			boolean alongX = side < 2;
			double fixed = (side == 0 || side == 2) ? -h : h;
			for (int b = 0; b < bandY.length - 1; b++) {
				float a = bandA[b] * pulse;
				if (alongX) {
					wallQuad(vc, pose, -h, bandY[b], fixed, -h, bandY[b + 1], fixed, 0.008, cyan, a);
					wallQuad(vc, pose, -h, bandY[b], fixed + (fixed > 0 ? -0.04 : 0.04), h, bandY[b + 1], fixed + (fixed > 0 ? -0.04 : 0.04), 0.006, purple, a * 0.8F);
				} else {
					wallQuadZ(vc, pose, fixed, bandY[b], -h, fixed, bandY[b + 1], h, 0.008, cyan, a);
					wallQuadZ(vc, pose, fixed + (fixed > 0 ? -0.04 : 0.04), bandY[b], -h, fixed + (fixed > 0 ? -0.04 : 0.04), bandY[b + 1], h, 0.006, purple, a * 0.8F);
				}
			}
		}
		// 发光网格：竖向能量柱（每 2 格）+ 横向能量环（每 3 格）
		double step = 2.0;
		for (int side = 0; side < 4; side++) {
			boolean alongX = side < 2;
			double fixed = (side == 0 || side == 2) ? -h : h;
			for (double t = -h; t <= h + 0.001; t += step) {
				if (alongX) {
					wallQuad(vc, pose, t, 0.0, fixed, t, height, fixed, 0.060, cyan, 0.55F * pulse);
					wallQuad(vc, pose, t, 0.0, fixed, t, height, fixed, 0.020, ice, 0.62F * pulse);
				} else {
					wallQuadZ(vc, pose, fixed, 0.0, t, fixed, height, t, 0.060, cyan, 0.55F * pulse);
					wallQuadZ(vc, pose, fixed, 0.0, t, fixed, height, t, 0.020, ice, 0.62F * pulse);
				}
			}
			for (double y = 0.0; y <= height + 0.001; y += 3.0) {
				if (y == 0.0) {
					if (alongX) wallQuad(vc, pose, -h, 0.08, fixed, -h, 0.08, fixed, 0.13, ice, 0.68F * pulse);
					else wallQuadZ(vc, pose, fixed, 0.08, -h, fixed, 0.08, h, 0.13, ice, 0.68F * pulse);
					continue;
				}
				boolean top = Math.abs(y - height) < 0.01;
				float[] c = top ? gold : cyan;
				float a = top ? 0.72F : 0.40F * pulse;
				double thick = top ? 0.095 : 0.040;
				if (alongX) wallQuad(vc, pose, -h, y, fixed, h, y, fixed, thick, c, a);
				else wallQuadZ(vc, pose, fixed, y, -h, fixed, y, h, thick, c, a);
			}
		}
		// 四角金色光柱 + 青色外辉光
		double[][] corners = {{-h, -h}, {-h, h}, {h, -h}, {h, h}};
		for (double[] corner : corners) {
			wallQuad(vc, pose, corner[0], 0.0, corner[1], corner[0], height, corner[1], 0.34, cyan, 0.13F * pulse);
			wallQuadZ(vc, pose, corner[0], 0.0, corner[1], corner[0], height, corner[1], 0.34, cyan, 0.13F * pulse);
			wallQuad(vc, pose, corner[0], 0.0, corner[1], corner[0], height, corner[1], 0.135, gold, 0.70F * pulse);
			wallQuadZ(vc, pose, corner[0], 0.0, corner[1], corner[0], height, corner[1], 0.135, gold, 0.70F * pulse);
		}
		// 顶部悬浮菱形符文（每 4 格一颗，金/青交替浮动）
		int runes = Math.max(4, half / 2);
		for (int i = 0; i <= runes; i++) {
			double t = -h + (2.0 * h) * i / runes;
			double bob = Math.sin(age * 2.2 + i * 1.1) * 0.35;
			double y = height + 0.8 + bob;
			float a = 0.62F * (0.65F + 0.35F * pulse);
			for (double[] edge : new double[][] {{t, -h}, {t, h}, {-h, t}, {h, t}}) {
				billboardDiamond(vc, pose, right, up, edge[0], y, edge[1], 0.14, i % 2 == 0 ? gold : cyan, a);
				billboardDiamond(vc, pose, right, up, edge[0], y, edge[1], 0.07, ice, a);
			}
		}
		// 地面四边冰蓝亮线
		wallQuad(vc, pose, -h, 0.10, -h, h, 0.10, -h, 0.10, ice, 0.62F * pulse);
		wallQuad(vc, pose, -h, 0.10, h, h, 0.10, h, 0.10, ice, 0.62F * pulse);
		wallQuadZ(vc, pose, -h, 0.10, -h, -h, 0.10, h, 0.10, ice, 0.62F * pulse);
		wallQuadZ(vc, pose, h, 0.10, -h, h, 0.10, h, 0.10, ice, 0.62F * pulse);
	}

	/** 圣光炮粗激光：相机朝向多层平滑能量束（7 层径向衰减光带）+ 流动脉冲 + 金/青螺旋电弧 + 流动能量环 + 飞散光粒 + 炮口法阵与末端冲击光球。 */
	private static void renderHolyBeam(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state,
			Vector3f right, Vector3f up) {
		int style = state.vfxStyle;
		int range = style / 2;
		if (range <= 0) {
			return;
		}
		boolean channel = (style & 1) == 1;
		double dx = state.dirX, dy = state.dirY, dz = state.dirZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1.0E-5) {
			return;
		}
		dx /= len; dy /= len; dz /= len;
		// 光轴垂直基：sideA = dir × 相机朝向，保证光带始终正对镜头且平滑无棱面
		double cfx = right.y * up.z - right.z * up.y;
		double cfy = right.z * up.x - right.x * up.z;
		double cfz = right.x * up.y - right.y * up.x;
		double cfl = Math.sqrt(cfx * cfx + cfy * cfy + cfz * cfz);
		if (cfl > 1.0E-6) {
			cfx /= cfl; cfy /= cfl; cfz /= cfl;
		} else {
			cfx = 0.0; cfy = 0.0; cfz = 1.0;
		}
		double ax = dy * cfz - dz * cfy;
		double ay = dz * cfx - dx * cfz;
		double az = dx * cfy - dy * cfx;
		double al = Math.sqrt(ax * ax + ay * ay + az * az);
		if (al < 1.0E-4) {
			ax = dy * up.z - dz * up.y;
			ay = dz * up.x - dx * up.z;
			az = dx * up.y - dy * up.x;
			al = Math.sqrt(ax * ax + ay * ay + az * az);
		}
		if (al < 1.0E-4) {
			ax = 1.0; ay = 0.0; az = 0.0;
		} else {
			ax /= al; ay /= al; az /= al;
		}
		double bx = dy * az - dz * ay;
		double by = dz * ax - dx * az;
		if (Math.abs(bx) + Math.abs(by) < 1.0E-4) {
			bx = dz * ax - dx * az;
			by = dx * ay - dy * ax;
		}
		double bz = dx * ay - dy * ax;
		double bl = Math.sqrt(bx * bx + by * by + bz * bz);
		if (bl < 1.0E-4) {
			bx = 0.0; by = 0.0; bz = 1.0;
		} else {
			bx /= bl; by /= bl; bz /= bl;
		}
		float[] goldDeep = {1.0F, 0.58F, 0.18F};
		float[] gold = {1.0F, 0.76F, 0.32F};
		float[] goldL = {1.0F, 0.90F, 0.56F};
		float[] warm = {1.0F, 0.97F, 0.82F};
		float[] white = {1.0F, 1.0F, 1.0F};
		float[] cyan = {0.42F, 0.86F, 1.0F};
		// 第一人称施法者镜头距离炮口约 1.2 格：缩细光束、从镜头前方开始绘制并隐藏炮口光球，避免糊满视野。
		boolean firstPersonView = state.camDistSq < 4.0;
		double base = (channel ? 1.42 : 1.02) * (0.97 + 0.03 * Math.sin(state.entityAge * 0.65 + state.seedId))
				* (firstPersonView ? 0.55 : 1.0);
		double length = range;
		double beamStart = firstPersonView ? Math.min(length * 0.25, 1.6) : 0.0;
		double visibleLength = Math.max(0.25, length - beamStart);
		double age = state.entityAge / 20.0;
		// 1) 七层径向衰减光带（相机朝向），沿长度分段并叠加流动能量脉冲
		double[] widths = {3.60, 2.55, 1.70, 1.12, 0.72, 0.40, 0.19};
		float[][] cols = {goldDeep, gold, goldL, warm, warm, white, white};
		float[] baseAlpha = {0.040F, 0.070F, 0.125F, 0.24F, 0.46F, 0.78F, 0.98F};
		int segs = Math.max(10, (int) Math.ceil(length / 12.0));
		for (int layer = 0; layer < widths.length; layer++) {
			double lw = base * widths[layer];
			float la = baseAlpha[layer];
			for (int i = 0; i < segs; i++) {
				double t0 = beamStart + visibleLength * i / segs;
				double t1 = beamStart + visibleLength * (i + 1) / segs;
				double f0 = t0 / length, f1 = t1 / length;
				float fade0 = (float) (1.0 - 0.40 * f0);
				float fade1 = (float) (1.0 - 0.40 * f1);
				double wave0 = 0.80 + 0.20 * Math.sin(t0 * 0.21 - age * (9.0 + layer * 1.1) + layer * 0.85 + state.seedId);
				double wave1 = 0.80 + 0.20 * Math.sin(t1 * 0.21 - age * (9.0 + layer * 1.1) + layer * 0.85 + state.seedId);
				double swell0 = 1.0 + 0.055 * Math.sin(t0 * 0.31 - age * 7.0 + layer * 0.4);
				double swell1 = 1.0 + 0.055 * Math.sin(t1 * 0.31 - age * 7.0 + layer * 0.4);
				float a0 = (float) (la * fade0 * wave0);
				float a1 = (float) (la * fade1 * wave1);
				beamRibbonSeg(vc, pose, ax, ay, az, dx, dy, dz, t0, t1, lw * swell0, lw * swell1, cols[layer], a0, a1);
			}
		}
		// 2) 中央白热细芯（双轴交叉增强立体感）
		beamRibbonSeg(vc, pose, ax, ay, az, dx, dy, dz, beamStart, length, base * 0.085, base * 0.06, white, 0.98F, 0.72F);
		beamRibbonSeg(vc, pose, bx, by, bz, dx, dy, dz, beamStart, length, base * 0.13, base * 0.08, warm, 0.55F, 0.35F);
		// 3) 螺旋电弧：引导双螺旋（金/青）+ 外层柔光；立即释放单金螺旋
		double helixR = base * 1.45;
		double turns = Math.max(6.0, length / 24.0);
		int strands = channel ? 2 : 1;
		for (int strand = 0; strand < strands; strand++) {
			float[] hc = strand == 0 ? goldL : cyan;
			double phase = age * 4.8 + strand * Math.PI;
			int hSegs = Math.max(32, (int) (length / 3.2));
			double px = 0, py = 0, pz = 0;
			for (int i = 0; i <= hSegs; i++) {
				double f = (double) i / hSegs;
				double t = beamStart + visibleLength * f;
				double ang = f * turns * Math.PI * 2.0 + phase;
				double c = Math.cos(ang) * helixR;
				double sn = Math.sin(ang) * helixR;
				double qx = dx * t + ax * c + bx * sn;
				double qy = dy * t + ay * c + by * sn;
				double qz = dz * t + az * c + bz * sn;
				if (i > 0) {
					float fade = (float) (1.0 - 0.35 * f);
					double jitter = 0.5 + 0.5 * Math.sin(i * 2.3 + age * 17.0);
					beamBolt(vc, pose, px, py, pz, qx, qy, qz, dx, dy, dz,
							base * (0.26 + 0.08 * jitter), hc, 0.16F * fade);
					beamBolt(vc, pose, px, py, pz, qx, qy, qz, dx, dy, dz,
							base * (0.11 + 0.04 * jitter), hc, 0.78F * fade);
				}
				px = qx; py = qy; pz = qz;
			}
		}
		// 4) 沿光束流动的双层能量环（金环 + 青环，一快一慢）
		double spacing = 22.0;
		double offsetFast = (age * 38.0) % spacing;
		for (double t = offsetFast; t < length; t += spacing) {
			if (t < beamStart) {
				continue;
			}
			double f = t / length;
			float ra = (float) ((0.50 + 0.30 * Math.sin(t * 0.18 + age * 5.0)) * (1.0 - 0.3 * f));
			beamRing(vc, pose, dx, dy, dz, ax, ay, az, bx, by, bz, t, base * 1.58, base * 0.26, 14, goldL, ra);
			beamRing(vc, pose, dx, dy, dz, ax, ay, az, bx, by, bz, t, base * 1.24, base * 0.12, 12, warm, ra * 0.85F);
		}
		double offsetSlow = ((age * 14.0) + spacing * 0.5) % (spacing * 1.6);
		for (double t = offsetSlow; t < length; t += spacing * 1.6) {
			if (t < beamStart) {
				continue;
			}
			double f = t / length;
			float ra = (float) ((0.42 + 0.22 * Math.sin(t * 0.13 - age * 4.0)) * (1.0 - 0.35 * f));
			beamRing(vc, pose, dx, dy, dz, ax, ay, az, bx, by, bz, t, base * 1.40, base * 0.16, 12, cyan, ra);
		}
		// 5) 飞散光粒（沿光束螺旋前进）
		int sparks = channel ? 44 : 30;
		for (int i = 0; i < sparks; i++) {
			double t = ((i * 19.0 + age * (channel ? 46.0 : 36.0) + state.seedId * 3.0) % Math.max(1.0, length));
			if (t < beamStart) {
				continue;
			}
			double ang = i * 2.39996 + age * (channel ? 5.5 : 3.8);
			double r = base * (0.95 + 0.55 * Math.sin(i * 1.7 + age * 4.2));
			double px = dx * t + ax * Math.cos(ang) * r + bx * Math.sin(ang) * r;
			double py = dy * t + ay * Math.cos(ang) * r + by * Math.sin(ang) * r;
			double pz = dz * t + az * Math.cos(ang) * r + bz * Math.sin(ang) * r;
			float sa = (float) (0.45 + 0.45 * Math.sin(i * 3.1 + age * 9.0));
			float[] sc = i % 3 == 0 ? cyan : (i % 3 == 1 ? goldL : white);
			double projX = px * right.x + py * right.y + pz * right.z;
			double projY = px * up.x + py * up.y + pz * up.z;
			billboardDiamond(vc, pose, right, up, projX, projY, 0.0, base * (0.055 + 0.05 * (i % 4) / 3.0), sc, Math.max(0.0F, sa));
		}
		// 6) 炮口：旋转魔法环 + 多层光球 + 星芒（第一人称镜头贴脸时隐藏，避免挡视野）
		if (!firstPersonView) {
			double orbPulse = 0.90 + 0.10 * Math.sin(age * 16.0 + state.seedId);
			billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, base * 2.25 * orbPulse, base * 0.48, gold, 0.42F, 22);
			billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, base * 1.55 * orbPulse, base * 0.30, cyan, 0.30F, 18);
			billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, base * 2.5 * orbPulse, gold, 0.20F);
			billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, base * 1.55 * orbPulse, goldL, 0.52F);
			billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, base * 0.72 * orbPulse, white, 0.95F);
			for (int i = 0; i < 8; i++) {
				double ang = i * Math.PI / 4.0 + age * 1.4;
				double r = base * (2.35 + 0.25 * Math.sin(age * 8.0 + i));
				double sx = ax * Math.cos(ang) + bx * Math.sin(ang);
				double sy = ay * Math.cos(ang) + by * Math.sin(ang);
				double sz = az * Math.cos(ang) + bz * Math.sin(ang);
				billboardDiamond(vc, pose, right, up, sx * r, sy * r, sz * r, base * (0.30 + (i % 2) * 0.12),
						i % 2 == 0 ? goldL : cyan, 0.68F);
			}
		}
		// 7) 光束末端冲击光球（被公会保护罩截断时落在护罩边界）
		double ex = dx * length, ey = dy * length, ez = dz * length;
		double endPulse = 0.88 + 0.12 * Math.sin(age * 14.0 + state.seedId);
		billboardRing(vc, pose, right, up, ex, ey, ez, base * 2.1 * endPulse, base * 0.40, goldL, 0.36F, 20);
		billboardOrb(vc, pose, right, up, ex, ey, ez, base * 2.6 * endPulse, gold, 0.22F);
		billboardOrb(vc, pose, right, up, ex, ey, ez, base * 1.45 * endPulse, goldL, 0.54F);
		billboardOrb(vc, pose, right, up, ex, ey, ez, base * 0.65 * endPulse, white, 0.92F);
		for (int i = 0; i < 6; i++) {
			double ang = i * Math.PI / 3.0 + age * 2.2;
			double r = base * (1.9 + 0.3 * Math.sin(age * 10.0 + i));
			double sx = ax * Math.cos(ang) + bx * Math.sin(ang);
			double sy = ay * Math.cos(ang) + by * Math.sin(ang);
			double sz = az * Math.cos(ang) + bz * Math.sin(ang);
			billboardDiamond(vc, pose, right, up, ex + sx * r, ey + sy * r, ez + sz * r, base * 0.32,
					i % 2 == 0 ? goldL : white, 0.70F);
		}
	}

	private static void beamRibbonSeg(VertexConsumer vc, PoseStack.Pose pose,
			double sx, double sy, double sz, double dx, double dy, double dz,
			double t0, double t1, double w0, double w1, float[] c, float a0, float a1) {
		double o0x = dx * t0, o0y = dy * t0, o0z = dz * t0;
		double o1x = dx * t1, o1y = dy * t1, o1z = dz * t1;
		vertex(vc, pose, o0x - sx * w0, o0y - sy * w0, o0z - sz * w0, c, a0);
		vertex(vc, pose, o0x + sx * w0, o0y + sy * w0, o0z + sz * w0, c, a0);
		vertex(vc, pose, o1x + sx * w1, o1y + sy * w1, o1z + sz * w1, c, a1);
		vertex(vc, pose, o1x - sx * w1, o1y - sy * w1, o1z - sz * w1, c, a1);
	}

	private static void beamRing(VertexConsumer vc, PoseStack.Pose pose,
			double dx, double dy, double dz, double ax, double ay, double az, double bx, double by, double bz,
			double t, double radius, double thickness, int sides, float[] c, float a) {
		double t0 = t - thickness * 0.5;
		double t1 = t + thickness * 0.5;
		for (int i = 0; i < sides; i++) {
			double a0 = i * (Math.PI * 2.0 / sides);
			double a1 = (i + 1) * (Math.PI * 2.0 / sides);
			double r0x = ax * Math.cos(a0) + bx * Math.sin(a0);
			double r0y = ay * Math.cos(a0) + by * Math.sin(a0);
			double r0z = az * Math.cos(a0) + bz * Math.sin(a0);
			double r1x = ax * Math.cos(a1) + bx * Math.sin(a1);
			double r1y = ay * Math.cos(a1) + by * Math.sin(a1);
			double r1z = az * Math.cos(a1) + bz * Math.sin(a1);
			double inR = radius * 0.74;
			double o0x = dx * t0 + r0x * radius, o0y = dy * t0 + r0y * radius, o0z = dz * t0 + r0z * radius;
			double o1x = dx * t1 + r1x * radius, o1y = dy * t1 + r1y * radius, o1z = dz * t1 + r1z * radius;
			double i1x = dx * t1 + r1x * inR, i1y = dy * t1 + r1y * inR, i1z = dz * t1 + r1z * inR;
			double i0x = dx * t0 + r0x * inR, i0y = dy * t0 + r0y * inR, i0z = dz * t0 + r0z * inR;
			vertex(vc, pose, o0x, o0y, o0z, c, a);
			vertex(vc, pose, o1x, o1y, o1z, c, a);
			vertex(vc, pose, i1x, i1y, i1z, c, a);
			vertex(vc, pose, i0x, i0y, i0z, c, a);
		}
	}

	private static void beamBolt(VertexConsumer vc, PoseStack.Pose pose,
			double x0, double y0, double z0, double x1, double y1, double z1,
			double dx, double dy, double dz, double width, float[] c, float a) {
		double sx = x1 - x0, sy = y1 - y0, sz = z1 - z0;
		double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (sl < 1.0E-5) {
			return;
		}
		sx /= sl; sy /= sl; sz /= sl;
		double p1x = sy * dz - sz * dy;
		double p1y = sz * dx - sx * dz;
		double p1z = sx * dy - sy * dx;
		double p1l = Math.sqrt(p1x * p1x + p1y * p1y + p1z * p1z);
		if (p1l < 1.0E-4) {
			return;
		}
		p1x /= p1l; p1y /= p1l; p1z /= p1l;
		double p2x = sy * p1z - sz * p1y;
		double p2y = sz * p1x - sx * p1z;
		double p2z = sx * p1y - sy * p1x;
		double p2l = Math.sqrt(p2x * p2x + p2y * p2y + p2z * p2z);
		if (p2l < 1.0E-4) {
			return;
		}
		p2x /= p2l; p2y /= p2l; p2z /= p2l;
		for (int k = 0; k < 2; k++) {
			double ox = (k == 0 ? p1x : p2x) * width;
			double oy = (k == 0 ? p1y : p2y) * width;
			double oz = (k == 0 ? p1z : p2z) * width;
			vertex(vc, pose, x0 - ox, y0 - oy, z0 - oz, c, a);
			vertex(vc, pose, x0 + ox, y0 + oy, z0 + oz, c, a);
			vertex(vc, pose, x1 + ox, y1 + oy, z1 + oz, c, a);
			vertex(vc, pose, x1 - ox, y1 - oy, z1 - oz, c, a);
		}
	}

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

	/** 圣光福照治疗球：金色治疗光球、双层旋转法阵光环、地面 10 格治疗范围圈、光柱与环绕治疗光点。 */
	private static void renderHolyBlessing(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state,
			Vector3f right, Vector3f up) {
		float age = state.entityAge;
		double remain = Math.max(0.0, 200.0 - age);
		float fade = (float) Math.min(1.0, remain / 22.0) * (float) Math.min(1.0, age / 8.0);
		if (fade <= 0.004F) {
			return;
		}
		double t = age / 20.0;
		double bob = Math.sin(t * 2.4 + state.seedId) * 0.16;
		double oy = 1.35 + bob;
		float pulse = 0.78F + 0.22F * (float) Math.sin(t * 4.2 + state.seedId);
		float[] gold = {1.0F, 0.82F, 0.36F};
		float[] goldL = {1.0F, 0.94F, 0.66F};
		float[] white = {1.0F, 1.0F, 0.94F};
		float[] green = {0.55F, 1.0F, 0.68F};
		float[] cyan = {0.55F, 0.92F, 1.0F};
		// 地面治疗范围圈（10 格）与近身法阵
		groundRing(vc, pose, 0.0, 0.035, 0.0, 10.0, 0.10, green, 0.28F * pulse * fade, 64);
		groundRing(vc, pose, 0.0, 0.04, 0.0, 9.85, 0.045, goldL, 0.30F * pulse * fade, 64);
		groundRing(vc, pose, 0.0, 0.05, 0.0, 2.35, 0.13, gold, 0.72F * pulse * fade, 36);
		groundRing(vc, pose, 0.0, 0.055, 0.0, 1.65, 0.07, goldL, 0.80F * pulse * fade, 32);
		groundRing(vc, pose, 0.0, 0.06, 0.0, 1.05, 0.045, green, 0.72F * pulse * fade, 28);
		// 扩散治疗波
		for (int k = 0; k < 2; k++) {
			double wave = ((t * 0.42 + k * 0.5) % 1.0);
			groundRing(vc, pose, 0.0, 0.065 + k * 0.004, 0.0, 1.2 + wave * 8.6,
					0.05, k == 0 ? green : goldL, (float) (0.34 * (1.0 - wave)) * fade, 48);
		}
		// 竖直柔光柱（分层矩形薄片）
		for (int i = 0; i < 5; i++) {
			double w = 0.55 - i * 0.085;
			double h = 4.0 + i * 0.35;
			quadOffset(vc, pose, right, up, 0.0, oy + h * 0.5 - 1.0, 0.0, w, h * 0.5,
					i < 2 ? green : (i < 4 ? goldL : white), (0.045F + i * 0.018F) * pulse * fade);
		}
		// 悬浮治疗球（多层相机朝向光球 + 旋转菱形晶核）
		double orbR = 0.68 * (0.94 + 0.06 * pulse);
		billboardOrb(vc, pose, right, up, 0.0, oy, 0.0, orbR * 2.4, green, 0.20F * fade * pulse);
		billboardOrb(vc, pose, right, up, 0.0, oy, 0.0, orbR * 1.65, gold, 0.48F * fade * pulse);
		billboardOrb(vc, pose, right, up, 0.0, oy, 0.0, orbR * 1.10, goldL, 0.78F * fade * pulse);
		billboardOrb(vc, pose, right, up, 0.0, oy, 0.0, orbR * 0.58, white, 0.96F * fade);
		billboardDiamond(vc, pose, right, up, 0.0, oy, 0.02, orbR * 0.95, goldL, 0.80F * fade);
		billboardDiamond(vc, pose, right, up, 0.0, oy, 0.03, orbR * 0.42, white, 0.95F * fade);
		// 环球光带（相机朝向旋转光环）
		for (int ring = 0; ring < 3; ring++) {
			double rad = orbR * (1.65 + ring * 0.35) * (1.0 + 0.05 * Math.sin(t * 3.0 + ring));
			double ry = oy + Math.sin(t * (1.2 + ring * 0.4) + ring * 1.9 + state.seedId) * 0.38;
			float[] rc = ring == 0 ? goldL : (ring == 1 ? green : cyan);
			billboardRing(vc, pose, right, up, 0.0, ry, 0.0, rad, 0.055, rc, (0.62F - ring * 0.08F) * pulse * fade, 30);
		}
		// 环绕治疗菱形光点
		for (int i = 0; i < 14; i++) {
			double ang = i * (Math.PI * 2.0 / 14.0) + t * 1.25;
			double r = 1.15 + (i % 3) * 0.42 + 0.16 * Math.sin(t * 2.0 + i);
			double yy = oy + Math.sin(t * 2.1 + i * 1.7) * 1.05;
			double px = Math.cos(ang) * r * 0.8;
			double pz = Math.sin(ang) * r * 0.8;
			double wx = px * right.x + yy * up.x;
			double wy = px * right.y + yy * up.y;
			billboardDiamond(vc, pose, right, up, wx, wy, pz * 0.2, (i % 2 == 0 ? 0.13 : 0.09), i % 3 == 0 ? white : (i % 3 == 1 ? green : goldL), (0.72F + 0.2F * (float) Math.sin(t * 5.0 + i)) * fade);
		}
		// 上升治疗粒子
		for (int i = 0; i < 16; i++) {
			double rise = ((t * 0.8 + i * 0.173) % 1.0);
			double ang = i * 2.39996 + t * 0.8;
			double r = 0.45 + (i % 4) * 0.38;
			double yy = 0.15 + rise * 3.6;
			double px = Math.cos(ang) * r;
			double pz = Math.sin(ang) * r;
			double wx = px * right.x + yy * up.x;
			double wy = px * right.y + yy * up.y;
			billboardDiamond(vc, pose, right, up, wx, wy, pz * 0.15, 0.075, i % 2 == 0 ? green : goldL, (0.55F * (1.0F - (float) rise)) * fade);
		}
	}

	/** 沿 X 方向的竖直薄面片（从 x0 到 x1，固定 z 与 y0..y1）。 */
	private static void wallQuad(VertexConsumer vc, PoseStack.Pose pose, double x0, double y0, double z,
			double x1, double y1, double z1, double thickness, float[] c, float a) {
		vertex(vc, pose, x0, y0, z - thickness, c, a);
		vertex(vc, pose, x1, y0, z - thickness, c, a);
		vertex(vc, pose, x1, y1, z - thickness, c, a);
		vertex(vc, pose, x0, y1, z - thickness, c, a);
		vertex(vc, pose, x0, y0, z + thickness, c, a);
		vertex(vc, pose, x0, y1, z + thickness, c, a);
		vertex(vc, pose, x1, y1, z + thickness, c, a);
		vertex(vc, pose, x1, y0, z + thickness, c, a);
	}

	/** 沿 Z 方向的竖直薄面片（固定 x 与 y0..y1，从 z0 到 z1）。 */
	private static void wallQuadZ(VertexConsumer vc, PoseStack.Pose pose, double x, double y0, double z0,
			double x1, double y1, double z1, double thickness, float[] c, float a) {
		vertex(vc, pose, x - thickness, y0, z0, c, a);
		vertex(vc, pose, x - thickness, y1, z0, c, a);
		vertex(vc, pose, x - thickness, y1, z1, c, a);
		vertex(vc, pose, x - thickness, y0, z1, c, a);
		vertex(vc, pose, x + thickness, y0, z0, c, a);
		vertex(vc, pose, x + thickness, y0, z1, c, a);
		vertex(vc, pose, x + thickness, y1, z1, c, a);
		vertex(vc, pose, x + thickness, y1, z0, c, a);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, double x, double y, double z, float[] c, float a) {
		if (a <= 0.004F) {
			a = 0.0F;
		}
		vc.addVertex(pose, (float) x, (float) y, (float) z).setColor(c[0], c[1], c[2], a);
	}

	private static void vertexColor(VertexConsumer vc, PoseStack.Pose pose, double x, double y, double z, float[] c, float a) {
		float clamped = Math.max(0.0F, Math.min(1.0F, a));
		vc.addVertex(pose, (float) x, (float) y, (float) z).setColor(c[0], c[1], c[2], clamped);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose pose, double[] p, float[] c, float alpha) {
		vertexColor(vc, pose, p[0], p[1], p[2], c, alpha);
		vertexColor(vc, pose, p[3], p[4], p[5], c, alpha);
		vertexColor(vc, pose, p[6], p[7], p[8], c, alpha);
		vertexColor(vc, pose, p[9], p[10], p[11], c, alpha);
	}

	private static void quadGradient(VertexConsumer vc, PoseStack.Pose pose, double[] p, float[] c1, float a1, float[] c2, float a2) {
		vertexColor(vc, pose, p[0], p[1], p[2], c1, a1);
		vertexColor(vc, pose, p[3], p[4], p[5], c1, a1);
		vertexColor(vc, pose, p[6], p[7], p[8], c2, a2);
		vertexColor(vc, pose, p[9], p[10], p[11], c2, a2);
	}

	private static void billboardDiamond(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double size, float[] c, float alpha) {
		double[] p = {
				cx + right.x * size, cy + right.y * size, cz + right.z * size,
				cx + up.x * size, cy + up.y * size, cz + up.z * size,
				cx - right.x * size, cy - right.y * size, cz - right.z * size,
				cx - up.x * size, cy - up.y * size, cz - up.z * size
		};
		quad(vc, pose, p, c, alpha);
	}

	private static void billboardOrb(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double size, float[] color, float alpha) {
		billboardDiamond(vc, pose, right, up, cx, cy, cz, size * 1.9, color, alpha * 0.16F);
		billboardDiamond(vc, pose, right, up, cx, cy, cz, size * 1.15, color, alpha * 0.45F);
		billboardDiamond(vc, pose, right, up, cx, cy, cz, size * 0.55, WHITE, alpha * 0.90F);
	}

	private static void billboardRing(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double radius, double thickness, float[] color, float alpha, int segments) {
		double inner = Math.max(0.001, radius - thickness * 0.5);
		double outer = radius + thickness * 0.5;
		for (int i = 0; i < segments; i++) {
			double a0 = i * (Math.PI * 2.0 / segments);
			double a1 = (i + 1) * (Math.PI * 2.0 / segments);
			double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
			double[] p = {
					cx + (right.x * c0 + up.x * s0) * inner, cy + (right.y * c0 + up.y * s0) * inner, cz + (right.z * c0 + up.z * s0) * inner,
					cx + (right.x * c0 + up.x * s0) * outer, cy + (right.y * c0 + up.y * s0) * outer, cz + (right.z * c0 + up.z * s0) * outer,
					cx + (right.x * c1 + up.x * s1) * outer, cy + (right.y * c1 + up.y * s1) * outer, cz + (right.z * c1 + up.z * s1) * outer,
					cx + (right.x * c1 + up.x * s1) * inner, cy + (right.y * c1 + up.y * s1) * inner, cz + (right.z * c1 + up.z * s1) * inner
			};
			quad(vc, pose, p, color, alpha);
		}
	}

	private static void groundRing(VertexConsumer vc, PoseStack.Pose pose, double cx, double cy, double cz,
			double radius, double thickness, float[] color, float alpha, int segments) {
		double inner = Math.max(0.001, radius - thickness * 0.5);
		double outer = radius + thickness * 0.5;
		for (int i = 0; i < segments; i++) {
			double a0 = i * (Math.PI * 2.0 / segments);
			double a1 = (i + 1) * (Math.PI * 2.0 / segments);
			double[] p = {
					cx + Math.cos(a0) * inner, cy, cz + Math.sin(a0) * inner,
					cx + Math.cos(a0) * outer, cy, cz + Math.sin(a0) * outer,
					cx + Math.cos(a1) * outer, cy, cz + Math.sin(a1) * outer,
					cx + Math.cos(a1) * inner, cy, cz + Math.sin(a1) * inner
			};
			quad(vc, pose, p, color, alpha);
		}
	}

	private static void groundArc(VertexConsumer vc, PoseStack.Pose pose, double cx, double cy, double cz,
			double radius, double thickness, double startAngle, double endAngle, float[] color, float alpha, int segments) {
		if (Math.abs(endAngle - startAngle) < 0.001) {
			return;
		}
		double inner = Math.max(0.001, radius - thickness * 0.5);
		double outer = radius + thickness * 0.5;
		for (int i = 0; i < segments; i++) {
			double a0 = startAngle + (endAngle - startAngle) * i / segments;
			double a1 = startAngle + (endAngle - startAngle) * (i + 1) / segments;
			double[] p = {
					cx + Math.cos(a0) * inner, cy, cz + Math.sin(a0) * inner,
					cx + Math.cos(a0) * outer, cy, cz + Math.sin(a0) * outer,
					cx + Math.cos(a1) * outer, cy, cz + Math.sin(a1) * outer,
					cx + Math.cos(a1) * inner, cy, cz + Math.sin(a1) * inner
			};
			quad(vc, pose, p, color, alpha);
		}
	}

	private static void beam(VertexConsumer vc, PoseStack.Pose pose, Vector3f right,
			double x, double y0, double z, double height, double halfWidth, float[] color, float aBottom, float aTop) {
		double x1 = x + right.x * halfWidth, z1 = z + right.z * halfWidth;
		double x2 = x - right.x * halfWidth, z2 = z - right.z * halfWidth;
		quadGradient(vc, pose, new double[]{x1, y0, z1, x2, y0, z2, x2, y0 + height, z2, x1, y0 + height, z1},
				color, aBottom, color, aTop);
	}

	private static float clamp01(double value) {
		return (float) Math.max(0.0, Math.min(1.0, value));
	}

	private static double hash01(long seed, long index) {
		long h = seed ^ (index * 0x9E3779B97F4A7C15L);
		h ^= h >>> 30;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 27;
		h *= 0x94D049BB133111EBL;
		h ^= h >>> 31;
		return (h >>> 11) * 0x1.0P-53;
	}

	// ============================== 复春 ==============================

	private static void renderHeal(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double t = state.entityAge / 20.0;
		double lifetime = 2.6;
		if (t < 0.0 || t > lifetime) {
			return;
		}
		float global = clamp01(t / 0.12) * clamp01((lifetime - t) / 0.55);

		// 地面三重扩散环（绿核心 + 青外环 + 金内环）
		for (int k = 0; k < 3; k++) {
			double rt = (t - k * 0.26) / 1.75;
			if (rt < 0.0 || rt > 1.0) {
				continue;
			}
			double ease = 1.0 - Math.pow(1.0 - rt, 2.2);
			double radius = 0.35 + ease * 2.05;
			float alpha = (float) ((1.0 - rt) * (1.0 - rt)) * (k == 0 ? 1.0F : 0.65F) * global;
			float[] ringColor = k == 1 ? CYAN : GREEN;
			groundRing(vc, pose, 0.0, 0.05, 0.0, radius, 0.18, ringColor, alpha * 0.22F, 30);
			groundRing(vc, pose, 0.0, 0.055, 0.0, radius, 0.06, WHITE, alpha * 0.55F, 34);
			groundRing(vc, pose, 0.0, 0.06, 0.0, radius, 0.045, ringColor, alpha, 34);
			if (k == 0) {
				groundRing(vc, pose, 0.0, 0.06, 0.0, radius * 0.74, 0.025, GOLD, alpha * 0.6F, 24);
			}
		}

		// 8 道环绕上升光柱（外层辉光 + 白芯）
		float pillarFade = clamp01(1.0 - t / 2.25) * global;
		if (pillarFade > 0.02F) {
			for (int i = 0; i < 8; i++) {
				double angle = i * (Math.PI * 2.0 / 8.0) + 0.35 + t * 0.4;
				double radius = 0.62 + 0.05 * Math.sin(i * 1.7 + t * 2.5);
				double wx = Math.cos(angle) * radius;
				double wz = Math.sin(angle) * radius;
				double height = 1.55 + 0.35 * Math.sin(i * 2.1 + t * 3.2);
				float shimmer = (float) (0.72 + 0.28 * Math.sin(t * 9.0 + i * 1.3));
				float[] col = i % 3 == 0 ? GOLD : GREEN;
				beam(vc, pose, right, wx, 0.06, wz, height, 0.07, col, pillarFade * shimmer * 0.30F, 0.0F);
				beam(vc, pose, right, wx, 0.06, wz, height, 0.032, WHITE, pillarFade * shimmer * 0.55F, 0.0F);
			}
		}

		// 胸前扩散环（面向相机的光环）
		double bt = t / 0.58;
		if (bt >= 0.0 && bt <= 1.0) {
			double radius = 0.22 + bt * 1.55;
			float alpha = (float) ((1.0 - bt) * (1.0 - bt)) * global;
			billboardRing(vc, pose, right, up, 0.0, 1.0, 0.0, radius, 0.085, CYAN, alpha * 0.85F, 30);
			billboardRing(vc, pose, right, up, 0.0, 1.0, 0.0, radius * 0.72, 0.045, GOLD, alpha * 0.55F, 22);
		}

		// 自绘治愈十字（胸前，前 0.7 秒）
		if (t < 0.7) {
			double st = t / 0.7;
			double size = 0.48 * (0.65 + 0.35 * Math.sin(Math.PI * Math.min(1.0, t / 0.28)));
			float alpha = (float) (1.0 - st) * global;
			double barHalf = 0.085;
			// 横向与纵向：外层绿光 + 白色核心
			drawBillboardBar(vc, pose, right, up, 0.0, 1.42, 0.0, size, 0.16, GREEN, alpha * 0.26F);
			drawBillboardBar(vc, pose, right, up, 0.0, 1.42, 0.0, size, 0.16, GREEN, alpha * 0.26F, true);
			drawBillboardBar(vc, pose, right, up, 0.0, 1.42, 0.0, size, barHalf, WHITE, alpha * 0.9F);
			drawBillboardBar(vc, pose, right, up, 0.0, 1.42, 0.0, size, barHalf, WHITE, alpha * 0.9F, true);
			billboardDiamond(vc, pose, right, up, 0.0, 1.42, 0.0, 0.12, WHITE, alpha * 0.55F);
		}

		// 26 个上升治疗光点（部分为心形像素十字/粉绿光球）
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 17L;
		for (int i = 0; i < 26; i++) {
			double r1 = hash01(seed, i * 3 + 1);
			double r2 = hash01(seed, i * 3 + 2);
			double r3 = hash01(seed, i * 3 + 3);
			double angle = r1 * Math.PI * 2.0 + t * (1.1 + r2 * 1.5);
			double radius = 0.25 + r2 * 1.0 * (0.75 + 0.25 * Math.sin(t * 2.4 + r3 * 6.0));
			double life = (t * 0.85 + r3) % 1.0;
			double wy = 0.08 + life * 1.95;
			float alpha = (float) Math.sin(Math.PI * life) * global;
			if (alpha <= 0.03F) {
				continue;
			}
			double wx = Math.cos(angle) * radius;
			double wz = Math.sin(angle) * radius;
			if (i % 6 == 0) {
				float[] heartColor = i % 12 == 0 ? PINK : GREEN;
				drawHeartBillboard(vc, pose, right, up, wx, wy, wz, 0.075, heartColor, alpha);
			} else {
				float[] col = i % 5 == 0 ? GOLD : (i % 3 == 0 ? CYAN : GREEN);
				billboardOrb(vc, pose, right, up, wx, wy, wz, 0.045, col, alpha);
			}
		}
	}

	private static void drawBillboardBar(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double halfLen, double halfWidth, float[] color, float alpha) {
		drawBillboardBar(vc, pose, right, up, cx, cy, cz, halfLen, halfWidth, color, alpha, false);
	}

	private static void drawBillboardBar(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double halfLen, double halfWidth, float[] color, float alpha, boolean vertical) {
		Vector3f along = vertical ? up : right;
		Vector3f across = vertical ? right : up;
		double[] p = {
				cx - along.x * halfLen - across.x * halfWidth, cy - along.y * halfLen - across.y * halfWidth, cz - along.z * halfLen - across.z * halfWidth,
				cx - along.x * halfLen + across.x * halfWidth, cy - along.y * halfLen + across.y * halfWidth, cz - along.z * halfLen + across.z * halfWidth,
				cx + along.x * halfLen + across.x * halfWidth, cy + along.y * halfLen + across.y * halfWidth, cz + along.z * halfLen + across.z * halfWidth,
				cx + along.x * halfLen - across.x * halfWidth, cy + along.y * halfLen - across.y * halfWidth, cz + along.z * halfLen - across.z * halfWidth
		};
		quad(vc, pose, p, color, alpha);
	}

	private static void drawHeartBillboard(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double cx, double cy, double cz, double size, float[] color, float alpha) {
		// 两瓣 + 下尖：菱形光晕 + 两个旋转方块组合成心形
		billboardDiamond(vc, pose, right, up, cx, cy + size * 0.15, cz, size * 1.8, color, alpha * 0.18F);
		double[] left = {
				cx - right.x * size * 0.55 - up.x * size * 0.15, cy - right.y * size * 0.55 - up.y * size * 0.15, cz - right.z * size * 0.55 - up.z * size * 0.15,
				cx - right.x * size * 0.05 - up.x * size * 0.55, cy - right.y * size * 0.05 - up.y * size * 0.55, cz - right.z * size * 0.05 - up.z * size * 0.55,
				cx + right.x * size * 0.55 - up.x * size * 0.15, cy + right.y * size * 0.55 - up.y * size * 0.15, cz + right.z * size * 0.55 - up.z * size * 0.15,
				cx + right.x * size * 0.05 + up.x * size * 0.55, cy + right.y * size * 0.05 + up.y * size * 0.55, cz + right.z * size * 0.05 + up.z * size * 0.55
		};
		quad(vc, pose, left, color, alpha * 0.95F);
		billboardDiamond(vc, pose, right, up, cx, cy + size * 0.2, cz, size * 0.55, WHITE, alpha * 0.75F);
	}

	// ============================== 剑刃 ==============================

	private static void renderBlade(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		if (ageSec < 0.0 || ageSec > 4.02) {
			return;
		}
		double dx = state.dirX, dy = state.dirY, dz = state.dirZ;
		double norm = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (norm < 1.0E-6) {
			return;
		}
		dx /= norm; dy /= norm; dz /= norm;
		double sx = -dz, sz = dx;
		double sl = Math.sqrt(sx * sx + sz * sz);
		if (sl < 1.0E-4) { sx = 1.0; sz = 0.0; } else { sx /= sl; sz /= sl; }
		// entity position is authoritative & synced; all geometry below is in entity local space so it follows the blade
		double camDist = Math.sqrt(Math.max(0.0, state.camDistSq));
		float vis = clamp01((camDist - 0.25) / 1.5);
		if (vis <= 0.03F) {
			return;
		}
		// short compact trail attached behind entity
		for (int k = 0; k < 4; k++) {
			double dist0 = 0.35 + k * 0.58;
			double w0 = 0.15 - k * 0.03;
			double w1 = Math.max(0.02, 0.15 - (k + 1) * 0.03);
			float alpha = 0.50F * (1.0F - k / 5.0F) * vis;
			double ox = -dx * dist0;
			double oy = -dy * dist0;
			double oz = -dz * dist0;
			double[] p = {
					ox + right.x * w0, oy + right.y * w0, oz + right.z * w0,
					ox - right.x * w0, oy - right.y * w0, oz - right.z * w0,
					ox - dx * 0.58 - right.x * w1, oy - dy * 0.58 - right.y * w1, oz - dz * 0.58 - right.z * w1,
					ox - dx * 0.58 + right.x * w1, oy - dy * 0.58 + right.y * w1, oz - dz * 0.58 + right.z * w1
			};
			quadGradient(vc, pose, p, BLUE, alpha * 0.35F, CYAN, alpha);
		}
		// compact crescent centered on entity collision center
		double tipX = dx * 0.85, tipY = dy * 0.85, tipZ = dz * 0.85;
		double backX = -dx * 0.50, backY = -dy * 0.50, backZ = -dz * 0.50;
		double wingLx = -dx * 0.50 + sx * 0.52, wingLy = -dy * 0.50, wingLz = -dz * 0.50 + sz * 0.52;
		double wingRx = -dx * 0.50 - sx * 0.52, wingRy = -dy * 0.50, wingRz = -dz * 0.50 - sz * 0.52;
		double midX = dx * 0.20, midY = dy * 0.20, midZ = dz * 0.20;
		float outerA = 0.32F * vis;
		quad(vc, pose, new double[]{tipX, tipY, tipZ, wingLx, wingLy, wingLz, backX, backY, backZ, midX, midY, midZ}, CYAN, outerA);
		quad(vc, pose, new double[]{tipX, tipY, tipZ, midX, midY, midZ, backX, backY, backZ, wingRx, wingRy, wingRz}, CYAN, outerA);
		double iTipX = dx * 0.74, iTipY = dy * 0.74, iTipZ = dz * 0.74;
		double iBackX = -dx * 0.26, iBackY = -dy * 0.26, iBackZ = -dz * 0.26;
		double iwLx = -dx * 0.30 + sx * 0.22, iwLy = -dy * 0.30, iwLz = -dz * 0.30 + sz * 0.22;
		double iwRx = -dx * 0.30 - sx * 0.22, iwRy = -dy * 0.30, iwRz = -dz * 0.30 - sz * 0.22;
		double iMidX = dx * 0.16, iMidY = dy * 0.16, iMidZ = dz * 0.16;
		quad(vc, pose, new double[]{iTipX, iTipY, iTipZ, iwLx, iwLy, iwLz, iBackX, iBackY, iBackZ, iMidX, iMidY, iMidZ}, WHITE, 0.86F * vis);
		quad(vc, pose, new double[]{iTipX, iTipY, iTipZ, iMidX, iMidY, iMidZ, iBackX, iBackY, iBackZ, iwRx, iwRy, iwRz}, WHITE, 0.86F * vis);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, 0.16, CYAN, 0.22F * vis);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, 0.085, WHITE, 0.88F * vis);
		// few sparks trailing behind entity
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 31L;
		for (int i = 0; i < 8; i++) {
			double r1 = hash01(seed, i * 4 + 1), r2 = hash01(seed, i * 4 + 2), r3 = hash01(seed, i * 4 + 3);
			double back = 0.3 + r1 * 2.3;
			double ang = ageSec * (4.0 + r2 * 5.0) + r1 * 6.28;
			double off = 0.08 + 0.24 * r2;
			double wx = -dx * back + sx * Math.cos(ang) * off;
			double wy = -dy * back + Math.sin(ang) * off * 0.5;
			double wz = -dz * back + sz * Math.cos(ang) * off;
			float alpha = clamp01((1.0 - r3 * 0.8) * Math.min(1.0, ageSec * 5.0)) * vis;
			float[] col = i % 3 == 0 ? GOLD : CYAN;
			billboardDiamond(vc, pose, right, up, wx, wy, wz, 0.035 + 0.018 * r3, col, alpha);
			billboardDiamond(vc, pose, right, up, wx, wy, wz, 0.018 + 0.008 * r3, WHITE, alpha * 0.8F);
		}
	}

	private static void renderHit(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double t = Math.min(1.0, state.entityAge / 20.0 / 0.55);
		if (t >= 1.0) {
			return;
		}
		float fade = (float) ((1.0 - t) * (1.0 - t));
		double flash = 0.45 + t * 1.9;
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, flash * 1.6, BLUE, fade * 0.20F);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, flash * 0.8, CYAN, fade * 0.45F);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, flash * 0.34, WHITE, fade * 0.9F);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, Math.max(0.05, 0.25 + t * 2.1), 0.10, CYAN, fade * 0.92F, 28);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, Math.max(0.05, 0.14 + t * 1.35), 0.05, GOLD, fade * 0.75F, 20);

		long seed = state.seedId * 0x9E3779B97F4A7C15L + 53L;
		for (int i = 0; i < 16; i++) {
			double angle = i * (Math.PI * 2.0 / 16.0) + hash01(seed, i) * 0.4;
			double r0 = 0.16 + t * 0.85;
			double r1 = (0.42 + t * 2.4) * (0.7 + 0.45 * hash01(seed, i + 40));
			double dx = right.x * Math.cos(angle) + up.x * Math.sin(angle);
			double dy = right.y * Math.cos(angle) + up.y * Math.sin(angle);
			double dz = right.z * Math.cos(angle) + up.z * Math.sin(angle);
			double px = -right.x * Math.sin(angle) + up.x * Math.cos(angle);
			double py = -right.y * Math.sin(angle) + up.y * Math.cos(angle);
			double pz = -right.z * Math.sin(angle) + up.z * Math.cos(angle);
			double w0 = 0.075 * (1.0 - t * 0.5);
			double w1 = 0.02 * (1.0 - t * 0.5);
			float[] col = i % 4 == 0 ? GOLD : (i % 2 == 0 ? CYAN : WHITE);
			double[] p = {
					dx * r0 + px * w0, dy * r0 + py * w0, dz * r0 + pz * w0,
					dx * r0 - px * w0, dy * r0 - py * w0, dz * r0 - pz * w0,
					dx * r1 - px * w1, dy * r1 - py * w1, dz * r1 - pz * w1,
					dx * r1 + px * w1, dy * r1 + py * w1, dz * r1 + pz * w1
			};
			quad(vc, pose, p, col, fade * 0.9F);
			billboardOrb(vc, pose, right, up, dx * r1, dy * r1, dz * r1, 0.055, col, fade * 0.85F);
		}
	}

	// ============================== 爆雷落雷 ==============================

	private static void renderThunder(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		double life = 0.8;
		if (ageSec < 0.0 || ageSec > life) {
			return;
		}
		double t = ageSec / life;
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 97L;
		float flicker = (float) (0.72 + 0.28 * Math.sin(ageSec * 95.0 + state.seedId));
		float fade = (float) ((1.0 - t) * (1.0 - t));
		float alpha = Math.max(0.0F, Math.min(1.0F, fade * flicker * 1.25F));

		// 天空光柱（从 18 格高空落到地面）
		beam(vc, pose, right, 0.0, 0.0, 0.0, 18.0, 0.20 + 0.10 * (1.0 - t), BLUE, 0.12F * alpha, 0.18F * alpha);
		beam(vc, pose, right, 0.0, 0.0, 0.0, 18.0, 0.07, CYAN, 0.30F * alpha, 0.38F * alpha);

		// 主闪电：9 段折线，从天空 y=18 劈到落点 (0,0,0)
		int segments = 9;
		double[] px = new double[segments + 1];
		double[] py = new double[segments + 1];
		double[] pz = new double[segments + 1];
		for (int i = 0; i <= segments; i++) {
			double f = i / (double) segments;
			py[i] = 18.0 * (1.0 - f);
			if (i == segments) {
				px[i] = 0.0;
				pz[i] = 0.0;
				py[i] = 0.0;
			} else {
				double wobble = 0.25 + 0.85 * Math.sin(Math.PI * f);
				px[i] = (hash01(seed, i * 3 + 1) - 0.5) * 1.5 * wobble;
				pz[i] = (hash01(seed, i * 3 + 2) - 0.5) * 1.5 * wobble;
			}
		}
		for (int i = 0; i < segments; i++) {
			boltSegment(vc, pose, right, px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1], 0.20, BLUE, alpha * 0.45F);
			boltSegment(vc, pose, right, px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1], 0.085, CYAN, alpha * 0.90F);
			boltSegment(vc, pose, right, px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1], 0.035, WHITE, alpha);
		}
		// 分叉电弧
		for (int b = 0; b < 4; b++) {
			int idx = 2 + (int) (hash01(seed, 200 + b) * 4.0);
			double angle = hash01(seed, 210 + b) * Math.PI * 2.0;
			double length = 1.1 + hash01(seed, 220 + b) * 1.7;
			double ex = px[idx] + Math.cos(angle) * length;
			double ez = pz[idx] + Math.sin(angle) * length;
			double ey = py[idx] - 0.5 - hash01(seed, 230 + b) * 1.3;
			boltSegment(vc, pose, right, px[idx], py[idx], pz[idx], ex, ey, ez, 0.085, CYAN, alpha * 0.75F);
			boltSegment(vc, pose, right, px[idx], py[idx], pz[idx], ex, ey, ez, 0.035, WHITE, alpha * 0.85F);
		}

		// 落点炸裂：地面扩散环 + 中心闪光
		double grow = 0.5 + t * 2.8;
		groundRing(vc, pose, 0.0, 0.06, 0.0, grow, 0.14, CYAN, alpha * 0.85F, 30);
		groundRing(vc, pose, 0.0, 0.065, 0.0, grow * 0.55, 0.07, GOLD, alpha * 0.95F, 24);
		billboardOrb(vc, pose, right, up, 0.0, 0.6, 0.0, 0.42 + 0.55 * (1.0 - t), CYAN, alpha * 0.95F);
	}

	private static void boltSegment(VertexConsumer vc, PoseStack.Pose pose, Vector3f right,
			double ax, double ay, double az, double bx, double by, double bz, double width, float[] color, float alpha) {
		double w = width * 0.5;
		double[] p = {
				ax + right.x * w, ay + right.y * w, az + right.z * w,
				ax - right.x * w, ay - right.y * w, az - right.z * w,
				bx - right.x * w, by - right.y * w, bz - right.z * w,
				bx + right.x * w, by + right.y * w, bz + right.z * w
		};
		quad(vc, pose, p, color, alpha);
	}

	// ============================== 圣骑士盾 ==============================

	private static void renderShield(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		float pulse = 0.78F + 0.22F * (float) Math.sin(ageSec * 4.0 + state.seedId);
		// 两层环绕光环（腰部/肩部高度）
		groundRing(vc, pose, 0.0, 0.55, 0.0, 1.15, 0.10, GOLD, 0.42F * pulse, 36);
		groundRing(vc, pose, 0.0, 0.58, 0.0, 1.08, 0.045, CYAN, 0.75F * pulse, 32);
		groundRing(vc, pose, 0.0, 1.35, 0.0, 1.05, 0.07, GOLD, 0.32F * pulse, 32);
		groundRing(vc, pose, 0.0, 1.38, 0.0, 0.98, 0.035, WHITE, 0.55F * pulse, 28);
		// 3 面环绕护盾徽记（随玩家旋转）
		for (int i = 0; i < 3; i++) {
			double angle = ageSec * 1.6 + i * (Math.PI * 2.0 / 3.0);
			double ox = Math.cos(angle) * 1.12;
			double oz = Math.sin(angle) * 1.12;
			double oy = 1.02 + 0.22 * Math.sin(ageSec * 2.2 + i * 2.1);
			billboardDiamond(vc, pose, right, up, ox, oy, oz, 0.24, GOLD, 0.35F * pulse);
			billboardDiamond(vc, pose, right, up, ox, oy, oz, 0.14, CYAN, 0.60F * pulse);
			billboardDiamond(vc, pose, right, up, ox, oy, oz, 0.065, WHITE, 0.90F * pulse);
			// 连接光柱
			beam(vc, pose, right, ox, 0.55, oz, 0.85, 0.04, GOLD, 0.28F * pulse, 0.05F * pulse);
		}
	}

	// ============================== 冰锤寒冰场 ==============================

	private static void renderIceField(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		double life = 20.0;
		if (ageSec < 0.0 || ageSec > life) {
			return;
		}
		float fadeIn = clamp01(ageSec / 0.6);
		float fadeOut = clamp01((life - ageSec) / 1.2);
		float a = fadeIn * fadeOut;
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 211L;
		float pulse = 0.80F + 0.20F * (float) Math.sin(ageSec * 3.0 + state.seedId);

		// 冰面外环与内环
		groundRing(vc, pose, 0.0, 0.055, 0.0, 10.0, 0.30, BLUE, 0.22F * a, 64);
		groundRing(vc, pose, 0.0, 0.065, 0.0, 9.85, 0.12, CYAN, 0.58F * a * pulse, 64);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 6.2, 0.08, CYAN, 0.36F * a, 48);
		groundRing(vc, pose, 0.0, 0.075, 0.0, 2.6, 0.12, WHITE, 0.32F * a * pulse, 36);
		// 旋转霜纹弧线
		for (int i = 0; i < 6; i++) {
			double s0 = ageSec * 0.35 + i * (Math.PI * 2.0 / 6.0);
			groundArc(vc, pose, 0.0, 0.08, 0.0, 8.2, 0.18, s0, s0 + 0.62, CYAN, 0.42F * a, 10);
			groundArc(vc, pose, 0.0, 0.082, 0.0, 4.4, 0.14, -s0, -s0 + 0.55, WHITE, 0.32F * a, 8);
		}
		// 中心寒冰光柱
		beam(vc, pose, right, 0.0, 0.0, 0.0, 8.0, 0.38, BLUE, 0.16F * a, 0.02F * a);
		beam(vc, pose, right, 0.0, 0.0, 0.0, 6.0, 0.12, CYAN, 0.28F * a, 0.02F * a);
		billboardOrb(vc, pose, right, up, 0.0, 0.65, 0.0, 0.55 * pulse, CYAN, 0.65F * a);
		// 漂浮冰晶
		for (int i = 0; i < 40; i++) {
			double r = Math.sqrt(hash01(seed, i * 5 + 1)) * 9.4;
			double ang = hash01(seed, i * 5 + 2) * Math.PI * 2.0 + ageSec * 0.08;
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = 0.15 + 0.75 * (0.5 + 0.5 * Math.sin(ageSec * (1.1 + hash01(seed, i * 5 + 3)) + hash01(seed, i * 5 + 4) * 6.28));
			double size = 0.07 + 0.12 * hash01(seed, i * 5 + 5);
			float[] col = i % 4 == 0 ? WHITE : (i % 2 == 0 ? CYAN : BLUE);
			billboardDiamond(vc, pose, right, up, x, y, z, size, col, 0.62F * a);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.45, WHITE, 0.80F * a);
		}
		// 巨大冰锤砸落 + 撞击冲击波/碎冰
		renderIceHammer(vc, pose, right, up, ageSec, state.seedId);
	}

	private static final float[] ICE_DARK = {0.035F, 0.13F, 0.30F};
	private static final float[] ICE_BLUE = {0.15F, 0.44F, 0.78F};
	private static final float[] ICE_CYAN = {0.40F, 0.80F, 0.97F};
	private static final float[] ICE_WHITE = {0.88F, 0.98F, 1.00F};
	private static final float[] ICE_WOOD = {0.34F, 0.20F, 0.09F};
	private static final float[] ICE_WOOD_LIGHT = {0.56F, 0.36F, 0.16F};
	private static final float[] ICE_GOLD_DARK = {0.58F, 0.42F, 0.13F};

	/** 在由相机 right/up 张成的平面内，用自定义基向量 o + u*U + v*V 画一个四边形。 */
	private static void planeQuad(VertexConsumer vc, PoseStack.Pose pose, double[] o, double[] u, double[] v,
			double u0, double u1, double v0, double v1, float[] c, float alpha) {
		double[] p = {
				o[0] + u[0] * u0 + v[0] * v0, o[1] + u[1] * u0 + v[1] * v0, o[2] + u[2] * u0 + v[2] * v0,
				o[0] + u[0] * u1 + v[0] * v0, o[1] + u[1] * u1 + v[1] * v0, o[2] + u[2] * u1 + v[2] * v0,
				o[0] + u[0] * u1 + v[0] * v1, o[1] + u[1] * u1 + v[1] * v1, o[2] + u[2] * u1 + v[2] * v1,
				o[0] + u[0] * u0 + v[0] * v1, o[1] + u[1] * u0 + v[1] * v1, o[2] + u[2] * u0 + v[2] * v1
		};
		quad(vc, pose, p, c, alpha);
	}

	private static void planeTri(VertexConsumer vc, PoseStack.Pose pose, double[] o, double[] u, double[] v,
			double u0, double v0, double u1, double v1, double u2, double v2, float[] c, float alpha) {
		vertexColor(vc, pose, o[0] + u[0] * u0 + v[0] * v0, o[1] + u[1] * u0 + v[1] * v0, o[2] + u[2] * u0 + v[2] * v0, c, alpha);
		vertexColor(vc, pose, o[0] + u[0] * u1 + v[0] * v1, o[1] + u[1] * u1 + v[1] * v1, o[2] + u[2] * u1 + v[2] * v1, c, alpha);
		vertexColor(vc, pose, o[0] + u[0] * u2 + v[0] * v2, o[1] + u[1] * u2 + v[1] * v2, o[2] + u[2] * u2 + v[2] * v2, c, alpha);
		vertexColor(vc, pose, o[0] + u[0] * u2 + v[0] * v2, o[1] + u[1] * u2 + v[1] * v2, o[2] + u[2] * u2 + v[2] * v2, c, alpha);
	}

	private static void planeDiamond(VertexConsumer vc, PoseStack.Pose pose, double[] o, double[] u, double[] v,
			double cu, double cv, double ru, double rv, float[] c, float alpha) {
		double[] p = {
				o[0] + u[0] * (cu - ru) + v[0] * cv, o[1] + u[1] * (cu - ru) + v[1] * cv, o[2] + u[2] * (cu - ru) + v[2] * cv,
				o[0] + u[0] * cu + v[0] * (cv + rv), o[1] + u[1] * cu + v[1] * (cv + rv), o[2] + u[2] * cu + v[2] * (cv + rv),
				o[0] + u[0] * (cu + ru) + v[0] * cv, o[1] + u[1] * (cu + ru) + v[1] * cv, o[2] + u[2] * (cu + ru) + v[2] * cv,
				o[0] + u[0] * cu + v[0] * (cv - rv), o[1] + u[1] * cu + v[1] * (cv - rv), o[2] + u[2] * cu + v[2] * (cv - rv)
		};
		quad(vc, pose, p, c, alpha);
	}

	private static void renderIceHammer(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up, double ageSec, int seedId) {
		double dropTime = 0.42;
		double holdEnd = 0.95;
		double vanish = 1.9;
		if (ageSec > vanish) {
			return;
		}
		double fallT = Math.min(1.0, Math.max(0.0, ageSec / dropTime));
		double fall = 1.0 - fallT * fallT * fallT; // 1=高空 → 0=砸地
		float fade = ageSec <= holdEnd ? 1.0F : clamp01((vanish - ageSec) / (vanish - holdEnd));
		// 砸落后凝固 0.25 秒再碎裂淡出
		double anchorY = 1.15 + fall * 11.5;
		double tilt = -0.26;
		double ct = Math.cos(tilt), st = Math.sin(tilt);
		// 手柄轴向 V：从锤头向上方略偏右；U：锤头宽度方向
		double[] V = {up.x * ct + right.x * st, up.y * ct + right.y * st, up.z * ct + right.z * st};
		double[] U = {right.x * ct - up.x * st, right.y * ct - up.y * st, right.z * ct - up.z * st};
		double[] O = {0.0, anchorY, 0.0};
		double[] headCenter = {O[0] + V[0] * 0.1, O[1] + V[1] * 0.1, O[2] + V[2] * 0.1};

		// 下落拖尾与锁定光环
		if (ageSec < dropTime + 0.1) {
			float ta = fade * (float) (0.35 + fall * 0.55);
			beam(vc, pose, right, 0.0, 0.2, 0.0, Math.max(0.5, anchorY - 0.4), 0.42, CYAN, 0.22F * ta, 0.02F * ta);
			beam(vc, pose, right, 0.0, 0.2, 0.0, Math.max(0.5, anchorY - 0.4), 0.16, WHITE, 0.34F * ta, 0.02F * ta);
			groundRing(vc, pose, 0.0, 0.09, 0.0, 3.4, 0.16, CYAN, 0.45F * ta, 36);
			groundRing(vc, pose, 0.0, 0.095, 0.0, 2.2, 0.10, WHITE, 0.32F * ta, 28);
		}
		if (fade > 0.004F) {
			// 锤头背后寒芒
			billboardOrb(vc, pose, right, up, headCenter[0], headCenter[1], headCenter[2], 1.9, CYAN, 0.55F * fade);
			billboardOrb(vc, pose, right, up, headCenter[0], headCenter[1], headCenter[2], 1.15, WHITE, 0.35F * fade);

			// ---- 手柄（从锤头向上延伸）----
			planeQuad(vc, pose, O, U, V, -0.30, 0.30, 0.72, 4.72, ICE_DARK, fade);
			planeQuad(vc, pose, O, U, V, -0.21, 0.21, 0.85, 4.66, ICE_WOOD, fade);
			planeQuad(vc, pose, O, U, V, -0.21, -0.04, 0.90, 4.60, ICE_WOOD_LIGHT, 0.85F * fade);
			// 手柄缠金箍
			for (double gv : new double[]{1.15, 4.02, 4.48}) {
				planeQuad(vc, pose, O, U, V, -0.29, 0.29, gv, gv + 0.26, ICE_GOLD_DARK, fade);
				planeQuad(vc, pose, O, U, V, -0.24, 0.24, gv + 0.03, gv + 0.16, GOLD, fade);
				planeQuad(vc, pose, O, U, V, -0.20, -0.06, gv + 0.08, gv + 0.14, WHITE, 0.55F * fade);
			}
			// 柄尾金饰
			planeQuad(vc, pose, O, U, V, -0.46, 0.46, 4.66, 5.12, ICE_DARK, fade);
			planeQuad(vc, pose, O, U, V, -0.38, 0.38, 4.72, 5.04, GOLD, fade);
			planeQuad(vc, pose, O, U, V, -0.38, -0.10, 4.76, 5.00, WHITE, 0.6F * fade);

			// ---- 锤头：左右冰晶尖端 ----
			// 左尖
			planeTri(vc, pose, O, U, V, -3.25, 0.05, -2.05, 0.98, -2.05, -0.92, ICE_DARK, fade);
			planeTri(vc, pose, O, U, V, -2.98, 0.05, -2.15, 0.68, -2.15, -0.65, ICE_BLUE, fade);
			planeTri(vc, pose, O, U, V, -2.86, 0.08, -2.22, 0.48, -2.22, 0.10, ICE_CYAN, 0.9F * fade);
			planeTri(vc, pose, O, U, V, -2.70, 0.10, -2.25, 0.30, -2.25, 0.14, ICE_WHITE, 0.85F * fade);
			// 右尖
			planeTri(vc, pose, O, U, V, 3.25, 0.05, 2.05, -0.92, 2.05, 0.98, ICE_DARK, fade);
			planeTri(vc, pose, O, U, V, 2.98, 0.05, 2.15, -0.65, 2.15, 0.68, ICE_BLUE, fade);
			planeTri(vc, pose, O, U, V, 2.86, 0.08, 2.22, 0.10, 2.22, 0.48, ICE_CYAN, 0.9F * fade);
			planeTri(vc, pose, O, U, V, 2.70, 0.10, 2.25, 0.14, 2.25, 0.30, ICE_WHITE, 0.85F * fade);
			// 主锤头外轮廓
			planeQuad(vc, pose, O, U, V, -2.22, 2.22, -1.06, 1.06, ICE_DARK, fade);
			// 主体冰晶渐变层次
			planeQuad(vc, pose, O, U, V, -2.04, 2.04, -0.92, 0.92, ICE_BLUE, fade);
			planeQuad(vc, pose, O, U, V, -2.04, 2.04, 0.20, 0.92, ICE_CYAN, 0.92F * fade);
			planeQuad(vc, pose, O, U, V, -2.04, 2.04, -0.92, -0.42, ICE_DARK, 0.45F * fade);
			// 左上受光倒角
			planeQuad(vc, pose, O, U, V, -1.98, -1.20, 0.36, 0.86, ICE_WHITE, 0.72F * fade);
			planeQuad(vc, pose, O, U, V, -1.18, 0.60, 0.70, 0.86, ICE_WHITE, 0.48F * fade);
			// 右侧斜切面
			planeTri(vc, pose, O, U, V, 0.72, -0.88, 2.02, 0.88, 2.02, -0.88, ICE_CYAN, 0.55F * fade);
			planeTri(vc, pose, O, U, V, 0.72, -0.88, 2.02, 0.30, 2.02, -0.88, ICE_BLUE, 0.65F * fade);
			// 锤头中央金色包箍（与手柄衔接）
			planeQuad(vc, pose, O, U, V, -0.46, 0.46, -1.02, 0.86, ICE_DARK, fade);
			planeQuad(vc, pose, O, U, V, -0.36, 0.36, -0.96, 0.80, GOLD, fade);
			planeQuad(vc, pose, O, U, V, -0.36, -0.12, -0.90, 0.74, WHITE, 0.55F * fade);
			// 中央寒霜菱形徽记
			planeDiamond(vc, pose, O, U, V, 0.0, 0.10, 0.58, 0.56, ICE_DARK, 0.95F * fade);
			planeDiamond(vc, pose, O, U, V, 0.0, 0.10, 0.45, 0.43, ICE_WHITE, fade);
			planeDiamond(vc, pose, O, U, V, 0.0, 0.10, 0.22, 0.21, ICE_CYAN, fade);
			// 菱形符文竖线/横线
			planeQuad(vc, pose, O, U, V, -0.035, 0.035, -0.14, 0.42, ICE_WHITE, 0.95F * fade);
			planeQuad(vc, pose, O, U, V, -0.30, 0.30, 0.065, 0.135, ICE_WHITE, 0.85F * fade);
			// 锤头表面裂纹与高光
			planeQuad(vc, pose, O, U, V, -1.72, -1.64, -0.55, 0.40, ICE_DARK, 0.55F * fade);
			planeQuad(vc, pose, O, U, V, 1.36, 1.44, -0.60, 0.25, ICE_DARK, 0.50F * fade);
			planeQuad(vc, pose, O, U, V, -1.90, -1.78, 0.45, 0.82, WHITE, 0.80F * fade);

			// 冰锤持续散发寒气（下落时也可见）
			for (int i = 0; i < 10; i++) {
				double ang = i * 0.628 + ageSec * 1.8;
				double rr = 2.7 + 0.35 * Math.sin(ageSec * 4.0 + i);
				double x = Math.cos(ang) * rr;
				double z = Math.sin(ang) * rr;
				double y = headCenter[1] + 0.55 * Math.sin(ageSec * 3.2 + i * 1.3);
				billboardDiamond(vc, pose, right, up, x, y, z, 0.10 + 0.05 * (i % 3), i % 2 == 0 ? ICE_WHITE : ICE_CYAN, 0.75F * fade);
			}
		}

		// ---- 砸地冲击波与碎冰 ----
		double sinceImpact = ageSec - dropTime;
		if (sinceImpact >= 0.0 && sinceImpact <= 1.35) {
			double p = Math.min(1.0, sinceImpact / 1.35);
			double ease = 1.0 - Math.pow(1.0 - p, 2.2);
			float ia = (float) Math.pow(1.0 - p, 1.5);
			double radius = 0.8 + 9.0 * ease;
			groundRing(vc, pose, 0.0, 0.105, 0.0, radius, 0.26 + 0.22 * (1.0 - p), ICE_WHITE, 0.88F * ia, 56);
			groundRing(vc, pose, 0.0, 0.115, 0.0, Math.max(0.25, radius * 0.80), 0.14, CYAN, 0.66F * ia, 48);
			groundRing(vc, pose, 0.0, 0.125, 0.0, Math.max(0.15, radius * 0.55), 0.08, ICE_WHITE, 0.42F * ia, 40);
			// 从落点向外迸射的冰刺
			for (int i = 0; i < 28; i++) {
				double ang = i * (Math.PI * 2.0 / 28.0) + hash01(seedId * 97L, i) * 0.18;
				double r = 1.2 + (radius - 1.2) * (0.35 + 0.65 * hash01(seedId * 97L, i + 50));
				if (r > 9.8) {
					continue;
				}
				double x = Math.cos(ang) * r;
				double z = Math.sin(ang) * r;
				double h = (0.7 + 1.7 * hash01(seedId * 97L, i + 100)) * (0.45 + 0.55 * ia);
				float sa = Math.min(1.0F, ia * 1.25F);
				beam(vc, pose, right, x, 0.06, z, h, 0.09 + 0.05 * hash01(seedId * 97L, i + 150), i % 3 == 0 ? ICE_WHITE : ICE_CYAN, 0.75F * sa, 0.02F * sa);
				billboardDiamond(vc, pose, right, up, x, 0.06 + h, z, 0.13, ICE_WHITE, 0.85F * sa);
			}
			// 飞溅冰晶粒子（抛物线运动）
			for (int i = 0; i < 36; i++) {
				double ang = hash01(seedId * 131L, i) * Math.PI * 2.0;
				double speed = 2.2 + 5.5 * hash01(seedId * 131L, i + 50);
				double dist = speed * sinceImpact;
				double y = 0.25 + (3.2 + 3.5 * hash01(seedId * 131L, i + 100)) * sinceImpact - 5.4 * sinceImpact * sinceImpact;
				if (y < 0.05 || Math.hypot(Math.cos(ang) * dist, Math.sin(ang) * dist) > 10.0) {
					continue;
				}
				double size = 0.10 + 0.13 * hash01(seedId * 131L, i + 150);
				billboardDiamond(vc, pose, right, up, Math.cos(ang) * dist, y, Math.sin(ang) * dist, size, i % 2 == 0 ? ICE_WHITE : CYAN, 0.85F * ia);
				billboardDiamond(vc, pose, right, up, Math.cos(ang) * dist, y, Math.sin(ang) * dist, size * 0.5, WHITE, 0.95F * ia);
			}
		}
	}

	// ============================== 缠藤领域 ==============================

	private static final float[] VINE_DARK = {0.045F, 0.22F, 0.085F};
	private static final float[] VINE_BODY = {0.12F, 0.48F, 0.17F};
	private static final float[] VINE_LEAF_DARK = {0.08F, 0.36F, 0.13F};
	private static final float[] VINE_LEAF = {0.27F, 0.78F, 0.28F};
	private static final float[] VINE_LIME = {0.63F, 1.00F, 0.42F};
	private static final float[] VINE_THORN = {0.88F, 0.80F, 0.36F};
	private static final float[] VINE_PINK = {1.00F, 0.52F, 0.72F};
	private static final float[] VINE_PINK_DARK = {0.55F, 0.16F, 0.34F};

	private static void renderVineField(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		double life = 8.0;
		if (ageSec < 0.0 || ageSec > life) {
			return;
		}
		float fadeIn = clamp01(ageSec / 0.40);
		float fadeOut = clamp01((life - ageSec) / 0.9);
		float fade = fadeIn * fadeOut;
		if (fade <= 0.004F) {
			return;
		}
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 307L;
		// 相机朝向局部量：right × up ≈ 指向相机
		double fx = right.y * up.z - right.z * up.y;
		double fy = right.z * up.x - right.x * up.z;
		double fz = right.x * up.y - right.y * up.x;
		double fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
		if (fl < 1.0E-6) {
			fx = 0.0; fy = 0.0; fz = 1.0;
		} else {
			fx /= fl; fy /= fl; fz /= fl;
		}
		float pulse = 0.88F + 0.12F * (float) Math.sin(ageSec * 2.4 + state.seedId);

		// ---- 地面：范围边界柔光（不抢主体，只标示 4 格范围）----
		groundRing(vc, pose, 0.0, 0.045, 0.0, 4.0, 0.16, VINE_DARK, 0.34F * fade, 52);
		groundRing(vc, pose, 0.0, 0.050, 0.0, 3.94, 0.055, VINE_BODY, 0.46F * fade, 48);
		groundRing(vc, pose, 0.0, 0.055, 0.0, 3.88, 0.022, VINE_LIME, 0.32F * fade * pulse, 44);
		// 贴地蔓延的粗根：从中心向四周爬行，带弯曲和分叉
		for (int r = 0; r < 6; r++) {
			double baseAng = r * (Math.PI * 2.0 / 6.0) + 0.22 + hash01(seed, r * 17 + 1) * 0.25;
			int n = 16;
			double[][] pts = new double[n][3];
			double[] widths = new double[n];
			for (int k = 0; k < n; k++) {
				double t = k / (double) (n - 1);
				double rad = 0.18 + t * (3.45 + 0.25 * hash01(seed, r * 17 + 2));
				double ang = baseAng + 0.40 * Math.sin(t * 4.2 + r * 1.7) * t;
				double y = 0.062 + 0.022 * Math.sin(t * 9.0 + r) + 0.01 * t;
				pts[k][0] = Math.cos(ang) * rad;
				pts[k][1] = y;
				pts[k][2] = Math.sin(ang) * rad;
				widths[k] = 0.085 * (0.55 + 0.55 * Math.sin(Math.PI * Math.min(1.0, 0.12 + t * 0.95))) * (1.0 - 0.55 * t);
			}
			groundRootRibbon(vc, pose, pts, widths, n, fade, VINE_DARK, VINE_BODY, r % 2 == 0 ? VINE_LIME : VINE_LEAF);
			// 侧根（分叉）
			int forkAt = 5 + (r * 3) % 4;
			double[] bx = {pts[forkAt][0], pts[forkAt][1], pts[forkAt][2]};
			double branchAng = Math.atan2(pts[forkAt][2], pts[forkAt][0]) + (r % 2 == 0 ? 0.62 : -0.62);
			double[][] bp = new double[8][3];
			double[] bw = new double[8];
			for (int k = 0; k < 8; k++) {
				double t = k / 7.0;
				double br = Math.hypot(bx[0], bx[2]) + t * 1.15;
				double ang = branchAng + 0.30 * Math.sin(t * 3.4 + r);
				double x = Math.cos(ang) * br;
				double z = Math.sin(ang) * br;
				if (Math.hypot(x, z) > 3.85) {
					double scale = 3.85 / Math.hypot(x, z);
					x *= scale; z *= scale;
				}
				bp[k][0] = bx[0] + (x - Math.cos(branchAng) * Math.hypot(bx[0], bx[2])) * t;
				bp[k][1] = 0.065;
				bp[k][2] = bx[2] + (z - Math.sin(branchAng) * Math.hypot(bx[0], bx[2])) * t;
				bw[k] = 0.055 * (1.0 - 0.72 * t);
			}
			groundRootRibbon(vc, pose, bp, bw, 8, fade * 0.9F, VINE_DARK, VINE_BODY, VINE_LEAF);
			// 贴地根上的叶片
			addLeaf(vc, pose, right, up, bp[3][0], 0.10, bp[3][2], hash01(seed, r * 23 + 1) * 6.28, 0.24, 0.12, fade, 0);
			addLeaf(vc, pose, right, up, bp[5][0], 0.10, bp[5][2], hash01(seed, r * 23 + 2) * 6.28, 0.20, 0.10, fade, 1);
		}

		// ---- 6 根从地面螺旋升起、向中心弯拱的粗壮主藤 ----
		int mainCount = 6;
		for (int i = 0; i < mainCount; i++) {
			double delay = i * 0.10;
			double grow = clamp01((ageSec - delay) / 1.35);
			if (grow <= 0.02) {
				continue;
			}
			// 生长曲线：先慢后快再收住
			double growEase = 1.0 - Math.pow(1.0 - grow, 2.0);
			int n = 18;
			double[][] pts = new double[n][3];
			double[] widths = new double[n];
			double rootAng = i * (Math.PI * 2.0 / mainCount) + 0.35 + 0.12 * hash01(seed, i * 31 + 1);
			double turn = (i % 2 == 0 ? 1.0 : -1.0) * (1.05 + 0.35 * hash01(seed, i * 31 + 2));
			double rootRadius = 3.42 + 0.22 * hash01(seed, i * 31 + 3);
			double maxHeight = 1.95 + 0.55 * hash01(seed, i * 31 + 4);
			double twist = 0.45 + 0.35 * hash01(seed, i * 31 + 5);
			int used = 0;
			for (int k = 0; k < n; k++) {
				double t = (k / (double) (n - 1)) * growEase;
				double ang = rootAng + turn * (t * 0.95 + twist * t * t) + 0.07 * Math.sin(t * 8.0 + i * 1.3 + ageSec * 0.6);
				double radius = rootRadius - 1.15 * t + 0.30 * Math.sin(t * 4.6 + i * 1.9);
				double height = maxHeight * Math.sin(t * Math.PI * 0.74) + 0.06 * t
						+ 0.05 * Math.sin(t * 7.0 + ageSec * 1.4 + i);
				pts[k][0] = Math.cos(ang) * radius;
				pts[k][1] = 0.06 + Math.max(0.02, height);
				pts[k][2] = Math.sin(ang) * radius;
				double taper = Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.min(1.0, 0.10 + t * 0.95))), 0.55);
				widths[k] = (0.115 + 0.045 * hash01(seed, i * 31 + 6)) * (0.55 + 0.55 * taper) * (t > 0.86 ? (1.0 - (t - 0.86) * 2.6) : 1.0);
				used = k + 1;
			}
			if (used < 2) {
				continue;
			}
			// 外层深色轮廓 + 主体绿 + 受光面亮绿，形成圆柱藤蔓感
			vineRibbon3D(vc, pose, fx, fy, fz, pts, widths, used, fade, VINE_DARK, VINE_BODY, VINE_LIME);
			// 沿主藤分布的叶片与尖刺
			for (int k = 3; k < used - 1; k += 2) {
				double[] p = pts[k];
				int side = ((k / 2) + i) % 2 == 0 ? 1 : -1;
				double ang = (side > 0 ? 0.9 : 2.25) + 0.55 * Math.sin(k * 1.7 + i + ageSec * 1.1);
				double len = 0.25 + 0.10 * hash01(seed, i * 41 + k);
				addLeaf(vc, pose, right, up, p[0], p[1], p[2], ang, len, len * 0.48, fade, k % 3 == 0 ? 1 : 0);
				if (k % 4 == 1) {
					double tx = p[0] + (k + 1 < used ? (pts[k + 1][0] - pts[k - 1][0]) : 0.0) * 0.6;
					double ty = p[1] + 0.02;
					double tz = p[2] + (k + 1 < used ? (pts[k + 1][2] - pts[k - 1][2]) : 0.0) * 0.6;
					addThorn(vc, pose, right, up, tx, ty, tz, 0.075, fade);
				}
			}
			// 藤尖叶片簇 + 花苞
			if (used >= 4) {
				double[] tip = pts[used - 1];
				double[] prev = pts[used - 3];
				double tipAng = Math.atan2(tip[1] - prev[1], tip[0] - prev[0]);
				addLeaf(vc, pose, right, up, tip[0], tip[1], tip[2], tipAng, 0.34, 0.17, fade, 1);
				addLeaf(vc, pose, right, up, tip[0], tip[1] + 0.02, tip[2], tipAng + 1.35, 0.29, 0.14, fade, 0);
				addLeaf(vc, pose, right, up, tip[0], tip[1] + 0.04, tip[2], tipAng - 1.15, 0.27, 0.13, fade, 0);
				if (i % 2 == 0) {
					addFlower(vc, pose, right, up, tip[0], tip[1] + 0.10, tip[2], 0.085, fade);
				}
			}
		}

		// ---- 中央缠绕主茎：两根粗藤螺旋交错上升，撑起整个领域 ----
		for (int s = 0; s < 2; s++) {
			double grow = clamp01((ageSec - 0.10) / 1.15);
			if (grow <= 0.02) {
				continue;
			}
			int n = 16;
			double[][] pts = new double[n][3];
			double[] widths = new double[n];
			int used = 0;
			for (int k = 0; k < n; k++) {
				double t = (k / (double) (n - 1)) * grow;
				double ang = s * Math.PI + t * 2.35 * Math.PI + ageSec * 0.12;
				double radius = 0.36 - 0.17 * t;
				pts[k][0] = Math.cos(ang) * radius;
				pts[k][1] = 0.06 + t * 1.95;
				pts[k][2] = Math.sin(ang) * radius;
				widths[k] = 0.090 * (1.0 - 0.35 * t);
				used = k + 1;
			}
			vineRibbon3D(vc, pose, fx, fy, fz, pts, widths, used, fade, VINE_DARK, VINE_BODY, VINE_LIME);
			for (int k = 2; k < used; k += 3) {
				double[] p = pts[k];
				addLeaf(vc, pose, right, up, p[0], p[1], p[2], (k * 1.3 + s * 2.1 + ageSec * 0.8), 0.26, 0.13, fade, (k + s) % 2);
			}
			if (used >= 2) {
				double[] tip = pts[used - 1];
				addFlower(vc, pose, right, up, tip[0], tip[1] + 0.05, tip[2], 0.11, fade);
				addLeaf(vc, pose, right, up, tip[0], tip[1], tip[2], 0.6 + s * 2.4, 0.30, 0.15, fade, 1);
			}
		}

		// ---- 漂浮的绿叶光点 / 花粉 ----
		for (int i = 0; i < 24; i++) {
			double r = 0.5 + hash01(seed, i * 5 + 1) * 3.1;
			double ang = hash01(seed, i * 5 + 2) * Math.PI * 2.0 + ageSec * 0.35;
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double phase = (hash01(seed, i * 5 + 3) + ageSec * (0.10 + hash01(seed, i * 5 + 4) * 0.12)) % 1.0;
			double y = 0.18 + phase * 1.6;
			float pa = (float) (fade * Math.sin(Math.PI * phase));
			billboardDiamond(vc, pose, right, up, x, y, z, 0.045 + 0.035 * hash01(seed, i * 5 + 5), i % 3 == 0 ? VINE_LIME : VINE_LEAF, 0.75F * pa);
			billboardDiamond(vc, pose, right, up, x, y, z, 0.025, VINE_LIME, 0.85F * pa);
		}
	}

	/** 3D 藤蔓带状体：深色外轮廓 + 主体 + 受光面，宽度沿路径变化，朝向相机。 */
	private static void vineRibbon3D(VertexConsumer vc, PoseStack.Pose pose, double fx, double fy, double fz,
			double[][] pts, double[] widths, int count, float alpha, float[] dark, float[] body, float[] hi) {
		double[][] sides = new double[count][3];
		for (int i = 0; i < count; i++) {
			int a = Math.max(0, i - 1);
			int b = Math.min(count - 1, i + 1);
			double tx = pts[b][0] - pts[a][0];
			double ty = pts[b][1] - pts[a][1];
			double tz = pts[b][2] - pts[a][2];
			double sx = ty * fz - tz * fy;
			double sy = tz * fx - tx * fz;
			double sz = tx * fy - ty * fx;
			double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
			if (sl < 1.0E-6) {
				sx = 1.0; sy = 0.0; sz = 0.0;
			} else {
				sx /= sl; sy /= sl; sz /= sl;
			}
			sides[i][0] = sx; sides[i][1] = sy; sides[i][2] = sz;
		}
		double[] layerScale = {1.0, 0.60, 0.24};
		float[] layerAlpha = {0.92F, 1.0F, 0.92F};
		float[][] colors = {dark, body, hi};
		for (int layer = 0; layer < 3; layer++) {
			double ls = layerScale[layer];
			double off = layer * 0.012;
			for (int i = 0; i < count - 1; i++) {
				double w0 = widths[i] * ls;
				double w1 = widths[i + 1] * ls;
				double[] p0 = pts[i];
				double[] p1 = pts[i + 1];
				double[] s0 = sides[i];
				double[] s1 = sides[i + 1];
				double[] quad = {
						p0[0] - s0[0] * w0 + fx * off, p0[1] - s0[1] * w0 + fy * off, p0[2] - s0[2] * w0 + fz * off,
						p0[0] + s0[0] * w0 + fx * off, p0[1] + s0[1] * w0 + fy * off, p0[2] + s0[2] * w0 + fz * off,
						p1[0] + s1[0] * w1 + fx * off, p1[1] + s1[1] * w1 + fy * off, p1[2] + s1[2] * w1 + fz * off,
						p1[0] - s1[0] * w1 + fx * off, p1[1] - s1[1] * w1 + fy * off, p1[2] - s1[2] * w1 + fz * off
				};
				quad(vc, pose, quad, colors[layer], alpha * layerAlpha[layer]);
			}
		}
	}

	/** 贴地根须带：水平铺在地面上的弯曲藤根（深色轮廓 + 主体 + 亮边）。 */
	private static void groundRootRibbon(VertexConsumer vc, PoseStack.Pose pose, double[][] pts, double[] widths, int count,
			float alpha, float[] dark, float[] body, float[] hi) {
		double[][] sides = new double[count][3];
		for (int i = 0; i < count; i++) {
			int a = Math.max(0, i - 1);
			int b = Math.min(count - 1, i + 1);
			double tx = pts[b][0] - pts[a][0];
			double tz = pts[b][2] - pts[a][2];
			double len = Math.hypot(tx, tz);
			if (len < 1.0E-6) {
				sides[i][0] = 0.0; sides[i][2] = 1.0;
			} else {
				sides[i][0] = tz / len; sides[i][2] = -tx / len;
			}
		}
		double[] layerScale = {1.0, 0.58, 0.20};
		float[] layerAlpha = {0.90F, 1.0F, 0.88F};
		float[][] colors = {dark, body, hi};
		for (int layer = 0; layer < 3; layer++) {
			double ls = layerScale[layer];
			double offY = layer * 0.006;
			for (int i = 0; i < count - 1; i++) {
				double w0 = widths[i] * ls;
				double w1 = widths[i + 1] * ls;
				double[] p0 = pts[i];
				double[] p1 = pts[i + 1];
				double[] s0 = sides[i];
				double[] s1 = sides[i + 1];
				double[] quad = {
						p0[0] - s0[0] * w0, p0[1] + offY, p0[2] - s0[2] * w0,
						p0[0] + s0[0] * w0, p0[1] + offY, p0[2] + s0[2] * w0,
						p1[0] + s1[0] * w1, p1[1] + offY, p1[2] + s1[2] * w1,
						p1[0] - s1[0] * w1, p1[1] + offY, p1[2] - s1[2] * w1
				};
				quad(vc, pose, quad, colors[layer], alpha * layerAlpha[layer]);
			}
		}
	}

	/** 屏幕朝向的叶片：外层深绿轮廓 + 叶肉 + 叶脉，tip 方向由 angle 决定。 */
	private static void addLeaf(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double x, double y, double z, double angle, double length, double width, float alpha, int bright) {
		float c = (float) Math.cos(angle);
		float s = (float) Math.sin(angle);
		float ex = right.x * c + up.x * s;
		float ey = right.y * c + up.y * s;
		float ez = right.z * c + up.z * s;
		float ux = -right.x * s + up.x * c;
		float uy = -right.y * s + up.y * c;
		float uz = -right.z * s + up.z * c;
		// 外层深色轮廓（略大）
		double l0 = length * 1.08;
		double w0 = width * 1.22;
		double[] outer = {
				x, y, z,
				x + ex * l0 * 0.44 + ux * w0, y + ey * l0 * 0.44 + uy * w0, z + ez * l0 * 0.44 + uz * w0,
				x + ex * l0, y + ey * l0, z + ez * l0,
				x + ex * l0 * 0.44 - ux * w0, y + ey * l0 * 0.44 - uy * w0, z + ez * l0 * 0.44 - uz * w0
		};
		quad(vc, pose, outer, bright == 0 ? VINE_LEAF_DARK : VINE_DARK, alpha * 0.95F);
		// 叶肉
		double[] inner = {
				x + ex * 0.01, y + ey * 0.01, z + ez * 0.01,
				x + ex * length * 0.44 + ux * width, y + ey * length * 0.44 + uy * width, z + ez * length * 0.44 + uz * width,
				x + ex * length * 0.97, y + ey * length * 0.97, z + ez * length * 0.97,
				x + ex * length * 0.44 - ux * width, y + ey * length * 0.44 - uy * width, z + ez * length * 0.44 - uz * width
		};
		quad(vc, pose, inner, bright == 1 ? VINE_LIME : VINE_LEAF, alpha);
		// 叶脉
		double vw = Math.max(0.008, width * 0.14);
		double[] vein = {
				x + ex * 0.02 - ux * vw, y + ey * 0.02 - uy * vw, z + ez * 0.02 - uz * vw,
				x + ex * 0.02 + ux * vw, y + ey * 0.02 + uy * vw, z + ez * 0.02 + uz * vw,
				x + ex * length * 0.88 + ux * vw * 0.3, y + ey * length * 0.88 + uy * vw * 0.3, z + ez * length * 0.88 + uz * vw * 0.3,
				x + ex * length * 0.88 - ux * vw * 0.3, y + ey * length * 0.88 - uy * vw * 0.3, z + ez * length * 0.88 - uz * vw * 0.3
		};
		quad(vc, pose, vein, bright == 1 ? WHITE : VINE_LIME, alpha * 0.55F);
	}

	/** 藤茎上的尖刺。 */
	private static void addThorn(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double x, double y, double z, double size, float alpha) {
		billboardDiamond(vc, pose, right, up, x, y, z, size, VINE_DARK, alpha * 0.95F);
		billboardDiamond(vc, pose, right, up, x, y, z, size * 0.70, VINE_THORN, alpha);
		billboardDiamond(vc, pose, right, up, x + right.x * size * 0.22 + up.x * size * 0.22,
				y + right.y * size * 0.22 + up.y * size * 0.22, z + right.z * size * 0.22 + up.z * size * 0.22,
				size * 0.34, WHITE, alpha * 0.8F);
	}

	/** 小粉色藤花（4 花瓣 + 金色花心）。 */
	private static void addFlower(VertexConsumer vc, PoseStack.Pose pose, Vector3f right, Vector3f up,
			double x, double y, double z, double size, float alpha) {
		for (int i = 0; i < 4; i++) {
			double a = i * Math.PI * 0.5 + 0.4;
			double ox = (right.x * Math.cos(a) + up.x * Math.sin(a)) * size * 0.72;
			double oy = (right.y * Math.cos(a) + up.y * Math.sin(a)) * size * 0.72;
			double oz = (right.z * Math.cos(a) + up.z * Math.sin(a)) * size * 0.72;
			billboardDiamond(vc, pose, right, up, x + ox, y + oy, z + oz, size * 0.85, VINE_PINK_DARK, alpha * 0.95F);
			billboardDiamond(vc, pose, right, up, x + ox, y + oy, z + oz, size * 0.58, VINE_PINK, alpha);
		}
		billboardOrb(vc, pose, right, up, x, y, z, size * 0.42, GOLD, alpha * 0.95F);
	}

	// ============================== 荆棘皮 ==============================

	private static void renderThorns(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 401L;
		float pulse = 0.78F + 0.22F * (float) Math.sin(ageSec * 5.0 + state.seedId);
		float[] vine = {0.16F, 0.42F, 0.14F};
		float[] leaf = {0.38F, 0.82F, 0.28F};
		float[] lime = {0.74F, 1.00F, 0.44F};
		float[] thorn = {0.62F, 0.86F, 0.30F};
		// 环绕藤蔓环
		groundRing(vc, pose, 0.0, 0.28, 0.0, 0.82, 0.08, vine, 0.55F * pulse, 28);
		groundRing(vc, pose, 0.0, 0.32, 0.0, 0.78, 0.035, leaf, 0.65F * pulse, 24);
		groundRing(vc, pose, 0.0, 1.32, 0.0, 0.72, 0.05, leaf, 0.42F * pulse, 24);
		for (int i = 0; i < 4; i++) {
			double s0 = ageSec * 1.1 + i * (Math.PI / 2.0);
			groundArc(vc, pose, 0.0, 0.36, 0.0, 0.86, 0.06, s0, s0 + 0.9, leaf, 0.62F * pulse, 8);
			groundArc(vc, pose, 0.0, 1.5, 0.0, 0.74, 0.045, -s0, -s0 + 0.8, vine, 0.52F * pulse, 7);
		}
		// 荆棘尖刺（环绕身体）
		for (int i = 0; i < 12; i++) {
			double ang = i * (Math.PI * 2.0 / 12.0) + ageSec * 0.55;
			double r = 0.82 + 0.08 * Math.sin(ageSec * 3.0 + i);
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = 0.35 + 0.92 * ((i * 0.37 + ageSec * 0.22) % 1.0);
			double size = 0.065 + 0.045 * hash01(seed, i);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 2.0, vine, 0.40F * pulse);
			billboardDiamond(vc, pose, right, up, x, y, z, size, thorn, 0.82F * pulse);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.42, lime, 0.92F * pulse);
		}
		billboardOrb(vc, pose, right, up, 0.0, 0.9, 0.0, 0.18 * pulse, leaf, 0.30F * pulse);
	}

	// ============================== 震荡箭 ==============================

	private static void renderShockArrow(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double dx = state.dirX, dy = state.dirY, dz = state.dirZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1.0E-6) {
			dx = 0.0; dy = 0.0; dz = 1.0;
		} else {
			dx /= len; dy /= len; dz /= len;
		}
		double ageSec = state.entityAge / 20.0;
		float pulse = 0.80F + 0.20F * (float) Math.sin(ageSec * 16.0 + state.seedId);
		// 拖尾：沿飞行反方向由亮到暗收束的能量箭杆
		for (int i = 0; i < 10; i++) {
			double t = i * 0.24;
			double taper = 1.0 - i / 11.0;
			double size = 0.15 * taper + 0.035;
			double px = -dx * t, py = -dy * t, pz = -dz * t;
			float[] col = i == 0 ? WHITE : (i < 4 ? CYAN : (i < 7 ? BLUE : ICE_DARK));
			billboardDiamond(vc, pose, right, up, px, py, pz, size, col, (float) (0.85 * taper + 0.15));
			if (i < 4) {
				billboardDiamond(vc, pose, right, up, px, py, pz, size * 0.45, WHITE, 0.90F);
			}
		}
		// 箭头：金白箭簇 + 寒芒
		billboardOrb(vc, pose, right, up, dx * 0.15, dy * 0.15, dz * 0.15, 0.24, CYAN, 0.70F * pulse);
		billboardDiamond(vc, pose, right, up, dx * 0.30, dy * 0.30, dz * 0.30, 0.26, GOLD, 0.95F);
		billboardDiamond(vc, pose, right, up, dx * 0.30, dy * 0.30, dz * 0.30, 0.15, WHITE, 0.98F);
		billboardDiamond(vc, pose, right, up, dx * 0.46, dy * 0.46, dz * 0.46, 0.09, WHITE, 0.90F);
		// 侧面箭羽
		for (int s = -1; s <= 1; s += 2) {
			double ox = right.x * 0.16 * s, oy = right.y * 0.16 * s, oz = right.z * 0.16 * s;
			billboardDiamond(vc, pose, right, up, -dx * 0.18 + ox, -dy * 0.18 + oy, -dz * 0.18 + oz, 0.10, GOLD, 0.80F);
		}
		// 震荡环（垂直于飞行方向感的多层脉冲环）
		double ringR = 0.42 + 0.06 * Math.sin(ageSec * 12.0 + state.seedId);
		billboardRing(vc, pose, right, up, dx * 0.05, dy * 0.05, dz * 0.05, ringR, 0.055, CYAN, 0.78F * pulse, 22);
		billboardRing(vc, pose, right, up, dx * 0.05, dy * 0.05, dz * 0.05, ringR * 1.45, 0.035, GOLD, 0.46F * pulse, 24);
		// 环绕电弧微粒
		for (int i = 0; i < 6; i++) {
			double ang = ageSec * 8.0 + i * (Math.PI * 2.0 / 6.0);
			double r = 0.36;
			double ox = (right.x * Math.cos(ang) + up.x * Math.sin(ang)) * r;
			double oy = (right.y * Math.cos(ang) + up.y * Math.sin(ang)) * r;
			double oz = (right.z * Math.cos(ang) + up.z * Math.sin(ang)) * r;
			billboardDiamond(vc, pose, right, up, ox - dx * 0.1, oy - dy * 0.1, oz - dz * 0.1, 0.055, i % 2 == 0 ? WHITE : CYAN, 0.75F * pulse);
		}
	}

	// ============================== 冰霜效果（吟唱减速 debuff） ==============================

	private static void renderFrostChill(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		float pulse = 0.78F + 0.22F * (float) Math.sin(ageSec * 6.0 + state.seedId);
		float a = clamp01(1.0 - Math.max(0.0, ageSec - 4.2) / 0.8);
		// 脚下寒霜环
		groundRing(vc, pose, 0.0, 0.08, 0.0, 0.78, 0.07, CYAN, 0.55F * a * pulse, 24);
		groundRing(vc, pose, 0.0, 0.09, 0.0, 0.58, 0.035, WHITE, 0.45F * a, 20);
		// 六枚环绕雪花冰晶
		for (int i = 0; i < 6; i++) {
			double ang = i * (Math.PI * 2.0 / 6.0) + ageSec * 2.2;
			double x = Math.cos(ang) * 0.68;
			double z = Math.sin(ang) * 0.68;
			double y = 0.35 + 0.85 * (0.5 + 0.5 * Math.sin(ageSec * 3.5 + i * 1.4));
			billboardDiamond(vc, pose, right, up, x, y, z, 0.075, CYAN, 0.78F * a * pulse);
			billboardDiamond(vc, pose, right, up, x, y, z, 0.040, WHITE, 0.90F * a);
		}
		// 头顶冰晶标记
		billboardDiamond(vc, pose, right, up, 0.0, 2.15 + 0.06 * Math.sin(ageSec * 4.0), 0.0, 0.115, CYAN, 0.72F * a * pulse);
		billboardDiamond(vc, pose, right, up, 0.0, 2.15 + 0.06 * Math.sin(ageSec * 4.0), 0.0, 0.062, WHITE, 0.92F * a);
		billboardOrb(vc, pose, right, up, 0.0, 1.05, 0.0, 0.16 * pulse, CYAN, 0.35F * a);
	}

	// ============================== 雷矛 / 雷链 ==============================

	private static void renderThunderSpear(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double dx = state.dirX, dy = state.dirY, dz = state.dirZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1.0E-6) {
			dx = 0.0; dy = 0.0; dz = 1.0;
		} else {
			dx /= len; dy /= len; dz /= len;
		}
		double ageSec = state.entityAge / 20.0;
		float pulse = 0.80F + 0.20F * (float) Math.sin(ageSec * 22.0 + state.seedId);
		// 雷矛长杆：沿飞行方向的能量核心 + 拖尾
		for (int i = 0; i < 12; i++) {
			double t = -0.25 + i * 0.20;
			double taper = 1.0 - Math.abs(t - 0.45) * 0.65;
			double size = Math.max(0.035, 0.13 * taper);
			float[] col = i < 3 ? ICE_DARK : (i < 8 ? CYAN : GOLD);
			billboardDiamond(vc, pose, right, up, dx * t, dy * t, dz * t, size, col, 0.85F);
			if (i >= 3 && i < 9) {
				billboardDiamond(vc, pose, right, up, dx * t, dy * t, dz * t, size * 0.45, WHITE, 0.92F);
			}
			if (i < 5) {
				billboardOrb(vc, pose, right, up, dx * t, dy * t, dz * t, size * 1.6, BLUE, 0.32F * pulse);
			}
		}
		// 矛头：金白三角箭簇
		billboardDiamond(vc, pose, right, up, dx * 2.45, dy * 2.45, dz * 2.45, 0.30, GOLD, 0.98F);
		billboardDiamond(vc, pose, right, up, dx * 2.45, dy * 2.45, dz * 2.45, 0.17, WHITE, 0.98F);
		billboardDiamond(vc, pose, right, up, dx * 2.72, dy * 2.72, dz * 2.72, 0.10, WHITE, 0.95F);
		billboardOrb(vc, pose, right, up, dx * 2.2, dy * 2.2, dz * 2.2, 0.30, CYAN, 0.60F * pulse);
		// 环绕电弧
		for (int i = 0; i < 8; i++) {
			double ang = ageSec * 11.0 + i * (Math.PI * 2.0 / 8.0);
			double r = 0.30 + 0.10 * Math.sin(ageSec * 9.0 + i);
			double t = -0.4 + i * 0.28;
			double ox = (right.x * Math.cos(ang) + up.x * Math.sin(ang)) * r;
			double oy = (right.y * Math.cos(ang) + up.y * Math.sin(ang)) * r;
			double oz = (right.z * Math.cos(ang) + up.z * Math.sin(ang)) * r;
			billboardDiamond(vc, pose, right, up, dx * t + ox, dy * t + oy, dz * t + oz, 0.065, i % 2 == 0 ? WHITE : CYAN, 0.90F * pulse);
		}
	}

	private static void renderThunderChain(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		float pulse = 0.78F + 0.22F * (float) Math.sin(ageSec * 26.0 + state.seedId);
		// 环绕目标的锯齿电弧（上下两圈）
		for (int ring = 0; ring < 2; ring++) {
			double y = ring == 0 ? 0.35 : 1.35;
			double radius = ring == 0 ? 0.72 : 0.58;
			double phase = ageSec * (ring == 0 ? 9.0 : -11.0);
			int segs = 12;
			for (int i = 0; i < segs; i++) {
				double a0 = phase + i * (Math.PI * 2.0 / segs);
				double a1 = phase + (i + 1) * (Math.PI * 2.0 / segs);
				double jitter = ((i + state.seedId) % 3 - 1) * 0.10;
				double x0 = Math.cos(a0) * radius, z0 = Math.sin(a0) * radius;
				double x1 = Math.cos(a1) * radius, z1 = Math.sin(a1) * radius;
				double ym = y + jitter;
				billboardDiamond(vc, pose, right, up, (x0 + x1) * 0.5, (y + ym) * 0.5, (z0 + z1) * 0.5, 0.085, CYAN, 0.82F * pulse);
				billboardDiamond(vc, pose, right, up, (x0 + x1) * 0.5, (y + ym) * 0.5, (z0 + z1) * 0.5, 0.045, WHITE, 0.94F);
				billboardDiamond(vc, pose, right, up, x0, y, z0, 0.06, GOLD, 0.66F * pulse);
			}
		}
		// 竖直电弧
		for (int i = 0; i < 5; i++) {
			double ang = ageSec * 6.0 + i * 1.256;
			double r = 0.55 + 0.10 * Math.sin(ageSec * 13.0 + i * 2.0);
			double x = Math.cos(ang) * r, z = Math.sin(ang) * r;
			double y = 0.45 + 0.20 * i + 0.06 * Math.sin(ageSec * 17.0 + i);
			billboardDiamond(vc, pose, right, up, x, y, z, 0.07, i % 2 == 0 ? WHITE : CYAN, 0.88F * pulse);
			billboardOrb(vc, pose, right, up, x * 0.8, y + 0.15, z * 0.8, 0.14, BLUE, 0.30F * pulse);
		}
		// 头顶雷云核心
		billboardOrb(vc, pose, right, up, 0.0, 2.0, 0.0, 0.20 * pulse, GOLD, 0.55F);
		billboardDiamond(vc, pose, right, up, 0.0, 2.0, 0.0, 0.10, WHITE, 0.95F);
	}

	// ============================== 雷链脉冲电弧 / 落雷 ==============================

	private static void renderThunderChainStrike(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ex = state.linkEndX, ey = state.linkEndY, ez = state.linkEndZ;
		double len = Math.sqrt(ex * ex + ey * ey + ez * ez);
		if (len < 1.0E-5) {
			return;
		}
		int age = (int) state.entityAge;
		float life = 1.0F - Math.min(1.0F, age / 8.0F);
		float alpha = 0.35F + 0.65F * life;
		int seed = state.seedId;
		boolean sky = state.vfxStyle == 2;
		// 主电弧：24 段锯齿折线，外层电光 + 中层青蓝 + 白色核心
		int segments = 24;
		double prevX = 0.0, prevY = 0.0, prevZ = 0.0;
		for (int i = 0; i <= segments; i++) {
			double t = i / (double) segments;
			double px = ex * t, py = ey * t, pz = ez * t;
			double envelope = Math.sin(Math.PI * t);
			double flicker = 0.75 + 0.25 * Math.sin(age * 2.7 + i * 1.9 + seed * 0.37);
			double amp = (sky ? 0.34 : 0.30) * envelope * flicker;
			double jitterA = Math.sin(i * 2.31 + seed * 1.13 + age * 1.4);
			double jitterB = Math.cos(i * 1.77 + seed * 0.71 + age * 1.9);
			double jx = (right.x * jitterA + up.x * jitterB) * amp;
			double jy = (right.y * jitterA + up.y * jitterB) * amp;
			double jz = (right.z * jitterA + up.z * jitterB) * amp;
			double cx = px + jx, cy = py + jy, cz = pz + jz;
			if (i > 0) {
				// 段中点补充小菱形，让电弧连续而非点状
				double mx = (prevX + cx) * 0.5, my = (prevY + cy) * 0.5, mz = (prevZ + cz) * 0.5;
				billboardDiamond(vc, pose, right, up, mx, my, mz, 0.075, sky ? GOLD : CYAN, 0.62F * alpha);
				billboardDiamond(vc, pose, right, up, mx, my, mz, 0.036, WHITE, 0.90F * alpha);
			}
			double glow = (sky ? 0.18 : 0.155) * (0.65 + 0.35 * envelope);
			billboardOrb(vc, pose, right, up, cx, cy, cz, glow * 2.3, sky ? GOLD : BLUE, 0.42F * alpha);
			billboardDiamond(vc, pose, right, up, cx, cy, cz, glow, sky ? GOLD : CYAN, 0.92F * alpha);
			billboardDiamond(vc, pose, right, up, cx, cy, cz, glow * 0.48, WHITE, 0.98F * alpha);
			prevX = cx; prevY = cy; prevZ = cz;
		}
		// 分叉电弧：从主弧中段岔出，增加雷击层次
		for (int b = 0; b < 3; b++) {
			double bt = 0.28 + b * 0.22;
			double bx = ex * bt, by = ey * bt, bz = ez * bt;
			double ang = (seed * 0.91 + b * 2.2 + age * 0.9);
			double sign = (b % 2 == 0) ? 1.0 : -1.0;
			double dirX = right.x * Math.cos(ang) * sign + up.x * Math.sin(ang) * sign;
			double dirY = right.y * Math.cos(ang) * sign + up.y * Math.sin(ang) * sign;
			double dirZ = right.z * Math.cos(ang) * sign + up.z * Math.sin(ang) * sign;
			double branchLen = 0.85 + 0.35 * b;
			for (int j = 1; j <= 5; j++) {
				double u = j / 5.0;
				double zig = 0.10 * Math.sin(j * 2.9 + seed + age * 1.7);
				double ox = dirX * branchLen * u + right.x * zig;
				double oy = dirY * branchLen * u + up.y * zig;
				double oz = dirZ * branchLen * u + right.z * zig;
				float fade = (float) (1.0 - u * 0.75) * alpha;
				billboardDiamond(vc, pose, right, up, bx + ox, by + oy, bz + oz, 0.062, CYAN, 0.80F * fade);
				billboardDiamond(vc, pose, right, up, bx + ox, by + oy, bz + oz, 0.030, WHITE, 0.90F * fade);
			}
		}
		// 落点爆裂：强光核心 + 双层扩散环 + 放射电火花
		double prog = Math.min(1.0, age / 8.0);
		billboardOrb(vc, pose, right, up, ex, ey, ez, 0.52 * (1.0 - prog * 0.55), GOLD, 0.55F * alpha);
		billboardOrb(vc, pose, right, up, ex, ey, ez, 0.30 * (1.0 - prog * 0.45), CYAN, 0.65F * alpha);
		billboardDiamond(vc, pose, right, up, ex, ey, ez, 0.25, WHITE, 0.98F * alpha);
		billboardRing(vc, pose, right, up, ex, ey, ez, 0.45 + 1.5 * prog, 0.075, CYAN, (float) (0.85 * (1.0 - prog * 0.85)), 24);
		billboardRing(vc, pose, right, up, ex, ey, ez, 0.25 + 0.85 * prog, 0.05, GOLD, (float) (0.72 * (1.0 - prog * 0.8)), 20);
		for (int i = 0; i < 10; i++) {
			double ang = i * (Math.PI * 2.0 / 10.0) + age * 0.8 + seed * 0.13;
			double r = 0.28 + prog * 1.45;
			double ox = right.x * Math.cos(ang) * r + up.x * Math.sin(ang) * r;
			double oy = right.y * Math.cos(ang) * r + up.y * Math.sin(ang) * r;
			double oz = right.z * Math.cos(ang) * r + up.z * Math.sin(ang) * r;
			billboardDiamond(vc, pose, right, up, ex + ox, ey + oy, ez + oz, 0.075 * (1.0 - prog * 0.5), i % 2 == 0 ? WHITE : CYAN, 0.90F * alpha);
		}
		// 落地/落点地面环
		groundRing(vc, pose, ex, ey - (len > 2.5 ? 1.0 : 0.9), ez, 0.4 + prog * 2.2, 0.09, GOLD, (float) (0.50 * (1.0 - prog * 0.8)), 22);
	}

	// ============================== 冰霜陷阱触发爆裂 ==============================

	private static void renderFrostBurst(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float prog = Math.min(1.0F, state.entityAge / 16.0F);
		float alpha = Math.max(0.0F, 1.0F - prog * 0.85F);
		float[] iceLight = {0.82F, 0.96F, 1.0F};
		float[] iceDeep = {0.28F, 0.62F, 0.95F};
		// 地面扩散冰环（三层）
		groundRing(vc, pose, 0.0, 0.07, 0.0, 0.6 + prog * 5.8, 0.14 * (1.0F - prog) + 0.03, CYAN, 0.90F * alpha, 28);
		groundRing(vc, pose, 0.0, 0.08, 0.0, 0.4 + prog * 3.8, 0.09 * (1.0F - prog) + 0.025, WHITE, 0.85F * alpha, 24);
		groundRing(vc, pose, 0.0, 0.09, 0.0, 0.3 + prog * 2.0, 0.06 * (1.0F - prog) + 0.02, GOLD, 0.55F * alpha, 20);
		billboardRing(vc, pose, right, up, 0.0, 0.8 + prog * 1.0, 0.0, 0.8 + prog * 4.5, 0.07, CYAN, 0.65F * alpha, 26);
		// 16 根放射冰晶向外飞出
		for (int i = 0; i < 16; i++) {
			double ang = i * (Math.PI * 2.0 / 16.0) + state.seedId * 0.17;
			double r = 0.5 + prog * 4.8;
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = 0.25 + Math.sin(prog * Math.PI) * (1.2 + (i % 3) * 0.45);
			double size = (i % 2 == 0 ? 0.20 : 0.13) * (1.0 - prog * 0.35);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 1.45, iceDeep, 0.65F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, size, i % 3 == 0 ? WHITE : CYAN, 0.92F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.45, WHITE, 0.95F * alpha);
		}
		// 中心爆发光球与上升冰刺
		billboardOrb(vc, pose, right, up, 0.0, 0.8, 0.0, 1.6 * (1.0 - prog * 0.6), BLUE, 0.45F * alpha);
		billboardOrb(vc, pose, right, up, 0.0, 0.8, 0.0, 0.9 * (1.0 - prog * 0.5), CYAN, 0.55F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.7, 0.0, 0.45, WHITE, 0.95F * alpha);
		for (int i = 0; i < 8; i++) {
			double ang = i * (Math.PI * 2.0 / 8.0) + 0.4;
			double r = 1.3;
			double x = Math.cos(ang) * r, z = Math.sin(ang) * r;
			double h = 0.5 + prog * 2.6;
			billboardDiamond(vc, pose, right, up, x, h * 0.5, z, 0.12, iceLight, 0.85F * alpha);
			billboardDiamond(vc, pose, right, up, x, h, z, 0.15, WHITE, 0.90F * alpha);
			billboardDiamond(vc, pose, right, up, x, h * 0.5, z, 0.06, BLUE, 0.70F * alpha);
		}
		// 漂浮霜晶微粒
		for (int i = 0; i < 12; i++) {
			double ang = i * 0.5236 + state.seedId * 0.11 + prog * 2.0;
			double r = 1.5 + (i % 4) * 0.7 + prog * 1.2;
			double x = Math.cos(ang) * r, z = Math.sin(ang) * r;
			double y = 0.4 + prog * 2.2 + Math.sin(i * 1.3) * 0.35;
			billboardDiamond(vc, pose, right, up, x, y, z, 0.065, i % 2 == 0 ? WHITE : CYAN, 0.80F * alpha);
		}
	}

	// ============================== 石墙生成土尘爆裂 ==============================

	private static void renderStoneWallBurst(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float prog = Math.min(1.0F, state.entityAge / 16.0F);
		float alpha = Math.max(0.0F, 1.0F - prog * 0.9F);
		float[] dust = {0.78F, 0.72F, 0.62F};
		float[] dustLight = {0.94F, 0.89F, 0.78F};
		float[] dustDark = {0.42F, 0.37F, 0.31F};
		float[] moss = {0.55F, 0.72F, 0.46F};
		groundRing(vc, pose, 0.0, 0.06, 0.0, 0.7 + prog * 2.8, 0.14 * (1.0F - prog) + 0.025, dust, 0.85F * alpha, 24);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 0.5 + prog * 1.7, 0.08 * (1.0F - prog) + 0.02, dustLight, 0.75F * alpha, 20);
		// 12 块飞溅石屑/土块
		for (int i = 0; i < 12; i++) {
			double ang = i * (Math.PI * 2.0 / 12.0) + state.seedId * 0.23;
			double r = 0.45 + prog * (1.9 + (i % 3) * 0.35);
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = 0.25 + Math.sin(prog * Math.PI) * (1.5 + (i % 4) * 0.35);
			double size = (i % 3 == 0 ? 0.19 : 0.13) * (1.0 - prog * 0.45);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 1.3, dustDark, 0.72F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, size, i % 4 == 0 ? dustLight : dust, 0.92F * alpha);
			if (i % 5 == 0) {
				billboardDiamond(vc, pose, right, up, x, y, z, size * 0.5, moss, 0.85F * alpha);
			}
		}
		// 中心土尘云团
		for (int i = 0; i < 6; i++) {
			double ang = i * 1.047 + state.seedId * 0.13;
			double r = 0.35 + prog * 0.9;
			billboardOrb(vc, pose, right, up, Math.cos(ang) * r, 0.5 + prog * 1.2, Math.sin(ang) * r,
					0.45 * (1.0 - prog * 0.5), i % 2 == 0 ? dust : dustDark, 0.45F * alpha);
		}
		billboardDiamond(vc, pose, right, up, 0.0, 0.6 + prog * 0.6, 0.0, 0.34 * (1.0 - prog * 0.4), dustLight, 0.85F * alpha);
		// 上升竖直土尘柱光
		for (int i = 0; i < 5; i++) {
			double y = 0.5 + i * 0.45 + prog * 1.5;
			billboardDiamond(vc, pose, right, up, 0.0, y, 0.0, 0.15 * (1.0 - prog * 0.6), dust, 0.60F * alpha);
		}
	}

	// ============================== 镜盾 / 镜面反射碎裂 ==============================

	private static void renderMirrorShield(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		float pulse = 0.80F + 0.20F * (float) Math.sin(ageSec * 5.5 + state.seedId);
		float[] silver = {0.88F, 0.96F, 1.0F};
		float[] glassBlue = {0.45F, 0.82F, 1.0F};
		float[] glassViolet = {0.68F, 0.66F, 1.0F};
		// 脚下与腰部镜像环
		groundRing(vc, pose, 0.0, 0.06, 0.0, 0.72, 0.06, CYAN, 0.55F * pulse, 26);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 0.52, 0.03, WHITE, 0.45F * pulse, 22);
		billboardRing(vc, pose, right, up, 0.0, 0.9, 0.0, 0.62 + 0.04 * Math.sin(ageSec * 4.0), 0.055, glassBlue, 0.72F * pulse, 28);
		billboardRing(vc, pose, right, up, 0.0, 1.35, 0.0, 0.48 + 0.04 * Math.cos(ageSec * 4.0), 0.04, silver, 0.60F * pulse, 24);
		// 8 片旋转镜面护盾板（半透明菱形）
		for (int i = 0; i < 8; i++) {
			double ang = ageSec * 1.4 + i * (Math.PI * 2.0 / 8.0);
			double r = 0.62 + 0.05 * Math.sin(ageSec * 5.0 + i * 1.7);
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = 0.95 + 0.34 * Math.sin(ageSec * 2.6 + i * 1.57);
			double size = 0.20 + 0.04 * Math.sin(ageSec * 6.0 + i);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 1.15, i % 3 == 0 ? glassViolet : glassBlue, 0.42F * pulse);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.72, silver, 0.62F * pulse);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.30, WHITE, 0.85F);
			// 镜面高光十字
			billboardDiamond(vc, pose, right, up, x, y + 0.02, z, 0.035, WHITE, 0.95F * pulse);
		}
		// 贴身六边形光片（上下两片，像镜盾正反面）
		for (int k = -1; k <= 1; k += 2) {
			double cy = 0.95 + k * 0.36;
			billboardRing(vc, pose, right, up, 0.0, cy, 0.0, 0.46, 0.045, k > 0 ? silver : glassBlue, 0.55F * pulse, 6);
			billboardDiamond(vc, pose, right, up, 0.0, cy, 0.0, 0.36, glassBlue, 0.16F * pulse);
			billboardDiamond(vc, pose, right, up, 0.0, cy, 0.0, 0.20, WHITE, 0.20F * pulse);
		}
		// 闪烁星芒
		for (int i = 0; i < 6; i++) {
			double ang = ageSec * 2.3 + i * 1.047;
			double r = 0.75 + 0.08 * Math.sin(ageSec * 7.0 + i * 2.0);
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = 0.45 + 1.1 * (0.5 + 0.5 * Math.sin(ageSec * 3.0 + i * 1.9));
			float tw = 0.55F + 0.45F * (float) Math.abs(Math.sin(ageSec * 8.0 + i * 1.3));
			billboardDiamond(vc, pose, right, up, x, y, z, 0.065, i % 2 == 0 ? WHITE : GOLD, 0.85F * tw);
			billboardOrb(vc, pose, right, up, x, y, z, 0.16, glassBlue, 0.22F * tw);
		}
	}

	private static void renderMirrorBurst(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float prog = Math.min(1.0F, state.entityAge / 18.0F);
		float alpha = Math.max(0.0F, 1.0F - prog * 0.9F);
		float[] silver = {0.90F, 0.97F, 1.0F};
		float[] glassBlue = {0.45F, 0.82F, 1.0F};
		float[] glassViolet = {0.68F, 0.66F, 1.0F};
		// 闪光核心 + 扩散环
		billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, 1.05 * (1.0F - prog * 0.6F), glassBlue, 0.42F * alpha);
		billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, 0.62 * (1.0F - prog * 0.55F), silver, 0.52F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, 0.40 * (1.0F - prog * 0.7F), WHITE, 0.96F * alpha);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.55 + prog * 2.2, 0.08, silver, 0.85F * alpha, 26);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.35 + prog * 1.3, 0.055, glassViolet, 0.72F * alpha, 22);
		groundRing(vc, pose, 0.0, -0.85, 0.0, 0.5 + prog * 2.6, 0.07, glassBlue, 0.55F * alpha, 24);
		// 16 片放射碎裂镜片
		for (int i = 0; i < 16; i++) {
			double ang = i * (Math.PI * 2.0 / 16.0) + state.seedId * 0.19;
			double r = 0.35 + prog * (2.2 + (i % 3) * 0.35);
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = Math.sin(prog * Math.PI) * (0.8 + (i % 4) * 0.28) + Math.sin(ang * 2.0) * 0.15;
			double size = (i % 3 == 0 ? 0.22 : 0.14) * (1.0F - prog * 0.4F);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 1.25, glassBlue, 0.48F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.82, i % 2 == 0 ? silver : glassViolet, 0.80F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.34, WHITE, 0.95F * alpha);
		}
		// 反射光针
		for (int i = 0; i < 8; i++) {
			double ang = i * (Math.PI * 2.0 / 8.0) + prog * 2.2;
			double r = 0.5 + prog * 1.8;
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, Math.sin(ang * 1.7) * 0.35, Math.sin(ang) * r,
					0.055, WHITE, 0.88F * alpha);
		}
	}

	// ============================== 洞察之眼：被显示的隐藏陷阱标记 ==============================

	private static void renderRevealedTrap(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		float alpha = 1.0F;
		if (state.entityAge < 6.0F) {
			alpha = state.entityAge / 6.0F;
		}
		if (state.entityAge > 180.0F) {
			alpha = Math.max(0.0F, 1.0F - (state.entityAge - 180.0F) / 20.0F);
		}
		float pulse = 0.72F + 0.28F * (float) Math.sin(ageSec * 5.0 + state.seedId);
		float[] iceDeep = {0.28F, 0.62F, 0.95F};
		// 地面警戒环
		groundRing(vc, pose, 0.0, 0.05, 0.0, 0.92, 0.09, CYAN, 0.88F * alpha * pulse, 28);
		groundRing(vc, pose, 0.0, 0.06, 0.0, 0.62, 0.05, WHITE, 0.75F * alpha, 24);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 1.35 + 0.12 * Math.sin(ageSec * 3.0), 0.035, GOLD, 0.48F * alpha, 30);
		// 悬浮雪花棱晶（6 条臂）
		double cy = 1.05 + 0.08 * Math.sin(ageSec * 3.2);
		billboardOrb(vc, pose, right, up, 0.0, cy, 0.0, 0.52 * pulse, BLUE, 0.38F * alpha);
		billboardRing(vc, pose, right, up, 0.0, cy, 0.0, 0.50 + 0.05 * Math.sin(ageSec * 4.0), 0.045, CYAN, 0.82F * alpha * pulse, 24);
		billboardDiamond(vc, pose, right, up, 0.0, cy, 0.0, 0.22, WHITE, 0.95F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, cy, 0.0, 0.34, iceDeep, 0.55F * alpha);
		for (int i = 0; i < 6; i++) {
			double ang = ageSec * 1.1 + i * (Math.PI * 2.0 / 6.0);
			double dirX = Math.cos(ang), dirZ = Math.sin(ang);
			for (int j = 1; j <= 4; j++) {
				double r = 0.20 + j * 0.13;
				double sz = 0.10 - j * 0.014;
				billboardDiamond(vc, pose, right, up, dirX * r, cy, dirZ * r, sz * 1.25, CYAN, 0.72F * alpha * pulse);
				billboardDiamond(vc, pose, right, up, dirX * r, cy, dirZ * r, sz * 0.60, WHITE, 0.92F * alpha);
				if (j >= 2) {
					double bx = dirX * r * 0.82 + dirZ * (j % 2 == 0 ? 0.11 : -0.11);
					double bz = dirZ * r * 0.82 - dirX * (j % 2 == 0 ? 0.11 : -0.11);
					billboardDiamond(vc, pose, right, up, bx, cy, bz, sz * 0.55, WHITE, 0.82F * alpha);
				}
			}
		}
		// 竖直标记光柱
		for (int i = 0; i < 10; i++) {
			double y = 0.35 + i * 0.33;
			double sz = 0.15 * (1.0 - i * 0.055);
			billboardOrb(vc, pose, right, up, 0.0, y, 0.0, sz * 2.2, BLUE, 0.20F * alpha * pulse);
			billboardDiamond(vc, pose, right, up, 0.0, y, 0.0, sz, i % 2 == 0 ? CYAN : WHITE, 0.70F * alpha * pulse);
		}
		// 顶部醒目菱形标记
		billboardDiamond(vc, pose, right, up, 0.0, 3.65, 0.0, 0.26 + 0.03 * Math.sin(ageSec * 5.0), GOLD, 0.90F * alpha * pulse);
		billboardDiamond(vc, pose, right, up, 0.0, 3.65, 0.0, 0.16, WHITE, 0.95F * alpha);
		billboardOrb(vc, pose, right, up, 0.0, 3.65, 0.0, 0.34, CYAN, 0.32F * alpha * pulse);
		for (int i = 0; i < 8; i++) {
			double ang = i * 0.785 + ageSec * 1.5;
			double r = 0.48 + 0.05 * Math.sin(ageSec * 6.0 + i);
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, 3.65 + Math.sin(ang) * r, 0.0, 0.06, i % 2 == 0 ? WHITE : GOLD, 0.85F * alpha * pulse);
		}
	}

	// ============================== 洞察之眼施放扫描特效 ==============================

	private static void renderInsightEye(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float prog = Math.min(1.0F, state.entityAge / 30.0F);
		float alpha = Math.max(0.0F, 1.0F - prog * 0.9F);
		float[] silver = {0.88F, 0.97F, 1.0F};
		float[] glassBlue = {0.45F, 0.82F, 1.0F};
		float[] violet = {0.68F, 0.66F, 1.0F};
		float[] pupilDark = {0.10F, 0.18F, 0.30F};
		// 前向扫描环（三层扩散）
		double forward = 0.6 + prog * 1.6;
		billboardRing(vc, pose, right, up, 0.0, 0.0, forward, 0.25 + prog * 1.4, 0.07, CYAN, 0.82F * alpha, 26);
		billboardRing(vc, pose, right, up, 0.0, 0.0, forward * 0.7, 0.16 + prog * 0.9, 0.05, GOLD, 0.66F * alpha, 22);
		billboardRing(vc, pose, right, up, 0.0, 0.0, -forward * 0.45, 0.18 + prog * 1.1, 0.05, violet, 0.55F * alpha, 22);
		// 眼眶轮廓：左右两片杏仁形镜片 + 中央虹膜/瞳孔
		billboardDiamond(vc, pose, right, up, -0.42, 0.0, 0.0, 0.34, glassBlue, 0.42F * alpha);
		billboardDiamond(vc, pose, right, up, 0.42, 0.0, 0.0, 0.34, glassBlue, 0.42F * alpha);
		billboardDiamond(vc, pose, right, up, -0.56, 0.0, 0.0, 0.18, silver, 0.72F * alpha);
		billboardDiamond(vc, pose, right, up, 0.56, 0.0, 0.0, 0.18, silver, 0.72F * alpha);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.30 + 0.03 * Math.sin(prog * 12.0), 0.055, CYAN, 0.90F * alpha, 24);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.19, 0.045, WHITE, 0.95F * alpha, 20);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.445, 0.025, GOLD, 0.70F * alpha, 28);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, 0.27, GOLD, 0.85F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, 0.18, WHITE, 0.96F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, 0.09, pupilDark, 0.95F * alpha);
		// 放射符文光针
		for (int i = 0; i < 12; i++) {
			double ang = i * (Math.PI * 2.0 / 12.0) + prog * 3.0;
			double r = 0.55 + prog * (1.2 + (i % 3) * 0.35);
			double x = Math.cos(ang) * r;
			double y = Math.sin(ang) * r;
			billboardDiamond(vc, pose, right, up, x, y, forward * 0.5, 0.065 * (1.0F - prog * 0.5F), i % 3 == 0 ? GOLD : (i % 2 == 0 ? WHITE : CYAN), 0.85F * alpha);
			if (i % 4 == 0) {
				billboardOrb(vc, pose, right, up, x, y, forward * 0.5, 0.16, glassBlue, 0.30F * alpha);
			}
		}
		// 前向扫描锥形微粒
		for (int i = 0; i < 8; i++) {
			double ang = i * 0.785 + state.seedId * 0.2;
			double r = 0.35 + prog * 1.5;
			double z = 0.8 + prog * 2.2;
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, Math.sin(ang) * r, z, 0.055, WHITE, 0.75F * alpha);
		}
	}

	// ============================== 寒霜护甲 ==============================

	private static void renderFrostArmor(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		float pulse = 0.80F + 0.20F * (float) Math.sin(ageSec * 4.5 + state.seedId);
		float[] iceLight = {0.82F, 0.96F, 1.0F};
		float[] iceDeep = {0.28F, 0.62F, 0.95F};
		float[] silver = {0.88F, 0.97F, 1.0F};
		// 脚下寒霜双环
		groundRing(vc, pose, 0.0, 0.06, 0.0, 0.78, 0.07, CYAN, 0.68F * pulse, 26);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 0.56, 0.04, WHITE, 0.55F * pulse, 22);
		groundRing(vc, pose, 0.0, 0.08, 0.0, 1.05 + 0.06 * Math.sin(ageSec * 3.0), 0.03, iceDeep, 0.45F * pulse, 28);
		// 胸甲冰晶镜片：围绕躯干旋转的 8 片护甲板
		for (int i = 0; i < 8; i++) {
			double ang = ageSec * 1.15 + i * (Math.PI * 2.0 / 8.0);
			double r = 0.56 + 0.04 * Math.sin(ageSec * 4.0 + i * 1.6);
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = 0.95 + 0.32 * Math.sin(ageSec * 2.2 + i * 1.3);
			double sz = 0.21 + 0.03 * Math.sin(ageSec * 5.0 + i);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 1.2, iceDeep, 0.48F * pulse);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 0.78, iceLight, 0.72F * pulse);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 0.34, WHITE, 0.95F);
		}
		// 躯干前后护胸冰晶
		billboardDiamond(vc, pose, right, up, 0.0, 1.0, 0.0, 0.46, iceDeep, 0.30F * pulse);
		billboardDiamond(vc, pose, right, up, 0.0, 1.0, 0.0, 0.30, iceLight, 0.36F * pulse);
		billboardRing(vc, pose, right, up, 0.0, 1.0, 0.0, 0.62, 0.045, CYAN, 0.58F * pulse, 24);
		billboardRing(vc, pose, right, up, 0.0, 1.42, 0.0, 0.44, 0.035, silver, 0.50F * pulse, 22);
		// 肩部冰刺与头冠冰晶
		for (int s = -1; s <= 1; s += 2) {
			billboardDiamond(vc, pose, right, up, right.x * 0.58 * s, 1.34, right.z * 0.58 * s, 0.20, iceLight, 0.78F * pulse);
			billboardDiamond(vc, pose, right, up, right.x * 0.68 * s, 1.30, right.z * 0.68 * s, 0.12, WHITE, 0.92F);
			billboardDiamond(vc, pose, right, up, right.x * 0.48 * s, 1.56, right.z * 0.48 * s, 0.09, WHITE, 0.75F * pulse);
		}
		billboardDiamond(vc, pose, right, up, 0.0, 1.95 + 0.04 * Math.sin(ageSec * 3.5), 0.0, 0.17, iceDeep, 0.55F * pulse);
		billboardDiamond(vc, pose, right, up, 0.0, 1.95 + 0.04 * Math.sin(ageSec * 3.5), 0.0, 0.10, WHITE, 0.92F);
		// 环绕寒晶微粒
		for (int i = 0; i < 10; i++) {
			double ang = ageSec * 2.0 + i * 0.628;
			double r = 0.72 + 0.10 * Math.sin(ageSec * 5.0 + i * 1.3);
			double x = Math.cos(ang) * r, z = Math.sin(ang) * r;
			double y = 0.35 + 0.9 * (0.5 + 0.5 * Math.sin(ageSec * 3.0 + i * 1.7));
			billboardDiamond(vc, pose, right, up, x, y, z, 0.06, i % 2 == 0 ? WHITE : CYAN, 0.78F * pulse);
			billboardOrb(vc, pose, right, up, x, y, z, 0.14, BLUE, 0.20F * pulse);
		}
	}

	private static void renderFrostArmorTrigger(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float prog = Math.min(1.0F, state.entityAge / 12.0F);
		float alpha = Math.max(0.0F, 1.0F - prog * 0.9F);
		float[] iceLight = {0.82F, 0.96F, 1.0F};
		float[] iceDeep = {0.28F, 0.62F, 0.95F};
		// 紧凑冰环 + 冰晶反震
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.45 + prog * 1.6, 0.07, CYAN, 0.88F * alpha, 24);
		billboardRing(vc, pose, right, up, 0.0, 0.0, 0.0, 0.28 + prog * 0.9, 0.045, WHITE, 0.85F * alpha, 20);
		groundRing(vc, pose, 0.0, -0.45, 0.0, 0.45 + prog * 1.9, 0.08, iceDeep, 0.62F * alpha, 24);
		billboardOrb(vc, pose, right, up, 0.0, 0.0, 0.0, 0.72 * (1.0F - prog * 0.55F), BLUE, 0.42F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.0, 0.0, 0.30 * (1.0F - prog * 0.5F), WHITE, 0.95F * alpha);
		for (int i = 0; i < 12; i++) {
			double ang = i * (Math.PI * 2.0 / 12.0) + state.seedId * 0.21;
			double r = 0.35 + prog * (1.5 + (i % 3) * 0.25);
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double y = Math.sin(ang * 2.0) * 0.35 + Math.sin(prog * Math.PI) * 0.65;
			double sz = (i % 2 == 0 ? 0.17 : 0.12) * (1.0F - prog * 0.35F);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 1.35, iceDeep, 0.55F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, sz, i % 3 == 0 ? WHITE : CYAN, 0.92F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 0.42, WHITE, 0.95F * alpha);
		}
		// 落点霜花菱形
		billboardDiamond(vc, pose, right, up, 0.0, 0.25, 0.0, 0.22 + 0.05 * Math.sin(prog * 10.0), GOLD, 0.75F * alpha);
		for (int i = 0; i < 6; i++) {
			double ang = i * (Math.PI * 2.0 / 6.0) + prog * 2.0;
			double r = 0.55 + prog * 1.1;
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, Math.sin(ang) * r, 0.0, 0.055, WHITE, 0.85F * alpha);
		}
	}

	// ============================== 暗影步起跳/落点 ==============================

	private static void renderShadowStep(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float prog = Math.min(1.0F, state.entityAge / 16.0F);
		float alpha = Math.max(0.0F, 1.0F - prog * 0.92F);
		float[] violet = {0.70F, 0.46F, 1.0F};
		float[] deepViolet = {0.34F, 0.18F, 0.62F};
		float[] magenta = {1.0F, 0.45F, 0.88F};
		float[] abyss = {0.10F, 0.05F, 0.20F};
		// 地面暗影扩散环
		groundRing(vc, pose, 0.0, 0.05, 0.0, 0.55 + prog * 2.7, 0.13 * (1.0F - prog) + 0.025F, deepViolet, 0.85F * alpha, 28);
		groundRing(vc, pose, 0.0, 0.06, 0.0, 0.35 + prog * 1.6, 0.07 * (1.0F - prog) + 0.02F, violet, 0.80F * alpha, 24);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 0.25 + prog * 0.9, 0.04, WHITE, 0.65F * alpha, 20);
		// 空中影环
		billboardRing(vc, pose, right, up, 0.0, 0.8 + prog * 0.6, 0.0, 0.55 + prog * 1.9, 0.065, deepViolet, 0.68F * alpha, 26);
		billboardRing(vc, pose, right, up, 0.0, 1.25 + prog * 0.5, 0.0, 0.35 + prog * 1.0, 0.045, violet, 0.72F * alpha, 22);
		// 竖直虚空裂隙（中央暗柱）
		for (int i = 0; i < 11; i++) {
			double y = 0.15 + i * 0.26 + prog * 0.35;
			double sz = 0.24 * (1.0 - Math.abs(i - 5) * 0.09) * (1.0F - prog * 0.25F);
			double jx = 0.06 * Math.sin(i * 2.3 + state.seedId + prog * 8.0);
			billboardDiamond(vc, pose, right, up, jx, y, 0.0, sz * 1.15, deepViolet, 0.62F * alpha);
			billboardDiamond(vc, pose, right, up, jx, y, 0.0, sz * 0.55, abyss, 0.88F * alpha);
			billboardDiamond(vc, pose, right, up, jx + 0.03, y, 0.0, sz * 0.22, magenta, 0.85F * alpha);
		}
		// 放射暗影残影碎片（带拖尾）
		for (int i = 0; i < 14; i++) {
			double ang = i * (Math.PI * 2.0 / 14.0) + state.seedId * 0.21;
			double d = Math.cos(ang), z = Math.sin(ang);
			double r = 0.45 + prog * (2.4 + (i % 3) * 0.35);
			double x = d * r;
			double zz = z * r;
			double y = 0.35 + Math.sin(prog * Math.PI) * (1.1 + (i % 4) * 0.32) + Math.sin(ang * 3.0) * 0.18;
			double sz = (i % 3 == 0 ? 0.22 : 0.15) * (1.0F - prog * 0.4F);
			billboardOrb(vc, pose, right, up, x, y, zz, sz * 1.8, deepViolet, 0.32F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, zz, sz * 1.25, violet, 0.62F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, zz, sz * 0.75, abyss, 0.86F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, zz, sz * 0.30, i % 4 == 0 ? magenta : WHITE, 0.90F * alpha);
			// 拖尾：指向中心
			for (int j = 1; j <= 3; j++) {
				double tr = r * (1.0 - j * 0.13);
				billboardDiamond(vc, pose, right, up, d * tr, y - j * 0.06, z * tr, sz * (0.55 - j * 0.10), deepViolet, 0.48F * alpha);
			}
		}
		// 中心闪光与暗雾
		billboardOrb(vc, pose, right, up, 0.0, 0.9, 0.0, 1.25 * (1.0F - prog * 0.55F), deepViolet, 0.50F * alpha);
		billboardOrb(vc, pose, right, up, 0.0, 0.9, 0.0, 0.65 * (1.0F - prog * 0.5F), violet, 0.55F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.9, 0.0, 0.34 * (1.0F - prog * 0.5F), WHITE, 0.94F * alpha);
		for (int i = 0; i < 8; i++) {
			double ang = i * 0.785 + prog * 2.4 + state.seedId * 0.15;
			double r = 0.6 + prog * 1.6;
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, 0.5 + Math.sin(ang * 2.0) * 0.45 + prog * 0.8, Math.sin(ang) * r,
					0.065, i % 2 == 0 ? magenta : violet, 0.85F * alpha);
		}
	}

	// ============================== 嘲讽旗击破爆裂 ==============================

	private static void renderBannerBurst(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float prog = Math.min(1.0F, state.entityAge / 18.0F);
		float alpha = Math.max(0.0F, 1.0F - prog * 0.9F);
		float[] crimson = {0.98F, 0.22F, 0.24F};
		float[] redDark = {0.55F, 0.07F, 0.11F};
		float[] gold = {1.0F, 0.86F, 0.44F};
		float[] goldLight = {1.0F, 0.96F, 0.75F};
		float[] white = {1.0F, 1.0F, 1.0F};
		// 地面/空中冲击波环
		groundRing(vc, pose, 0.0, 0.06, 0.0, 0.6 + prog * 5.0, 0.15 * (1.0F - prog) + 0.03F, crimson, 0.88F * alpha, 30);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 0.45 + prog * 3.5, 0.09 * (1.0F - prog) + 0.025F, gold, 0.80F * alpha, 26);
		groundRing(vc, pose, 0.0, 0.08, 0.0, 0.3 + prog * 2.0, 0.06 * (1.0F - prog) + 0.02F, goldLight, 0.65F * alpha, 22);
		billboardRing(vc, pose, right, up, 0.0, 0.8 + prog * 0.8, 0.0, 0.7 + prog * 3.8, 0.085, crimson, 0.78F * alpha, 28);
		billboardRing(vc, pose, right, up, 0.0, 0.8 + prog * 0.8, 0.0, 0.5 + prog * 2.3, 0.05, gold, 0.72F * alpha, 24);
		// 16 枚红金爆裂碎片 + 旗帜布片
		for (int i = 0; i < 16; i++) {
			double ang = i * (Math.PI * 2.0 / 16.0) + state.seedId * 0.19;
			double d = Math.cos(ang), z = Math.sin(ang);
			double r = 0.45 + prog * (3.8 + (i % 3) * 0.4);
			double x = d * r;
			double zz = z * r;
			double y = 0.25 + Math.sin(prog * Math.PI) * (1.4 + (i % 4) * 0.35) + Math.sin(ang * 3.0) * 0.22;
			double sz = (i % 3 == 0 ? 0.24 : 0.16) * (1.0F - prog * 0.4F);
			billboardOrb(vc, pose, right, up, x, y, zz, sz * 1.7, redDark, 0.35F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, zz, sz * 1.3, i % 2 == 0 ? crimson : redDark, 0.80F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, zz, sz * 0.80, i % 3 == 0 ? gold : goldLight, 0.88F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, zz, sz * 0.32, white, 0.92F * alpha);
			if (i % 4 == 0) {
				// 布片飘带拖尾
				for (int j = 1; j <= 4; j++) {
					double tr = r * (1.0 - j * 0.11);
					billboardDiamond(vc, pose, right, up, d * tr, y - j * 0.10, z * tr, sz * (0.62 - j * 0.11),
							j % 2 == 0 ? crimson : gold, 0.62F * alpha);
				}
			}
		}
		// 爆心闪光 + 金色钟声冲击
		billboardOrb(vc, pose, right, up, 0.0, 0.8, 0.0, 1.6 * (1.0F - prog * 0.55F), redDark, 0.48F * alpha);
		billboardOrb(vc, pose, right, up, 0.0, 0.8, 0.0, 1.0 * (1.0F - prog * 0.5F), gold, 0.58F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.8, 0.0, 0.5 * (1.0F - prog * 0.45F), white, 0.96F * alpha);
		// 放射光针
		for (int i = 0; i < 12; i++) {
			double ang = i * (Math.PI * 2.0 / 12.0) + prog * 2.2;
			double r = 0.65 + prog * 2.8;
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, 0.8 + Math.sin(ang) * r * 0.8, Math.sin(ang) * r * 0.3,
					0.07 * (1.0F - prog * 0.4F), i % 2 == 0 ? goldLight : white, 0.88F * alpha);
		}
		// 残余红色火花上升
		for (int i = 0; i < 10; i++) {
			double ang = i * 0.628 + state.seedId * 0.13;
			double r = 1.0 + (i % 4) * 0.55 + prog * 0.8;
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, 0.4 + prog * 3.2 + Math.sin(i * 1.7) * 0.4, Math.sin(ang) * r,
					0.06, i % 3 == 0 ? white : crimson, 0.82F * alpha);
		}
	}

	// ============================== 疾风步 ==============================

	private static void renderWindStep(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 503L;
		float pulse = 0.80F + 0.20F * (float) Math.sin(ageSec * 7.0 + state.seedId);
		float[] wind = {0.62F, 0.90F, 1.00F};
		float[] mist = {0.86F, 0.98F, 1.00F};
		float[] mint = {0.58F, 1.00F, 0.82F};
		// 地面与腰部风环
		groundRing(vc, pose, 0.0, 0.08, 0.0, 0.78, 0.06, wind, 0.50F * pulse, 26);
		groundRing(vc, pose, 0.0, 0.10, 0.0, 0.55, 0.03, mist, 0.42F * pulse, 20);
		for (int i = 0; i < 3; i++) {
			double s0 = ageSec * 5.5 + i * (Math.PI * 2.0 / 3.0);
			groundArc(vc, pose, 0.0, 0.42 + i * 0.48, 0.0, 0.72 - i * 0.05, 0.055, s0, s0 + 1.45, i == 1 ? mint : wind, 0.58F * pulse, 10);
			groundArc(vc, pose, 0.0, 0.66 + i * 0.42, 0.0, 0.66 - i * 0.04, 0.035, -s0 * 1.15, -s0 * 1.15 + 1.05, mist, 0.42F * pulse, 8);
		}
		// 三股螺旋风带（环绕身体上升的粒子流）
		for (int arm = 0; arm < 3; arm++) {
			double baseAng = arm * (Math.PI * 2.0 / 3.0) + ageSec * 4.2;
			for (int k = 0; k < 9; k++) {
				double f = k / 8.0;
				double ang = baseAng + f * 2.2;
				double radius = 0.72 + 0.10 * Math.sin(ageSec * 5.0 + k);
				double x = Math.cos(ang) * radius;
				double z = Math.sin(ang) * radius;
				double y = 0.18 + f * 1.55;
				double size = 0.035 + 0.045 * (1.0 - f * 0.5);
				float[] col = arm == 0 ? mint : (arm == 1 ? wind : mist);
				billboardDiamond(vc, pose, right, up, x, y, z, size * 2.0, col, 0.35F * pulse);
				billboardDiamond(vc, pose, right, up, x, y, z, size, mist, 0.78F * pulse);
			}
		}
		// 上身风之羽/光点
		for (int i = 0; i < 10; i++) {
			double ang = hash01(seed, i * 3 + 1) * Math.PI * 2.0 + ageSec * 3.0;
			double r = 0.45 + 0.35 * hash01(seed, i * 3 + 2);
			double y = 0.4 + 1.0 * hash01(seed, i * 3 + 3) + 0.12 * Math.sin(ageSec * 6.0 + i);
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, y, Math.sin(ang) * r, 0.045, i % 2 == 0 ? wind : mint, 0.65F * pulse);
		}
	}

	// ============================== 火油瓶燃烧区域 ==============================

	private static void renderFireOil(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		double ageSec = state.entityAge / 20.0;
		double life = 5.0;
		if (ageSec < 0.0 || ageSec > life) {
			return;
		}
		float fadeIn = clamp01(ageSec / 0.25);
		float fadeOut = clamp01((life - ageSec) / 0.7);
		float a = fadeIn * fadeOut;
		long seed = state.seedId * 0x9E3779B97F4A7C15L + 607L;
		float pulse = 0.78F + 0.22F * (float) Math.sin(ageSec * 9.0 + state.seedId);
		float[] oil = {0.22F, 0.10F, 0.05F};
		float[] deepRed = {0.72F, 0.18F, 0.06F};
		float[] orange = {1.00F, 0.48F, 0.10F};
		float[] yellow = {1.00F, 0.84F, 0.32F};
		// 油渍底面与火环
		groundRing(vc, pose, 0.0, 0.045, 0.0, 3.0, 0.42, oil, 0.50F * a, 40);
		groundRing(vc, pose, 0.0, 0.055, 0.0, 2.95, 0.14, deepRed, 0.55F * a * pulse, 40);
		groundRing(vc, pose, 0.0, 0.065, 0.0, 2.8, 0.07, orange, 0.62F * a * pulse, 36);
		groundRing(vc, pose, 0.0, 0.072, 0.0, 1.55, 0.10, deepRed, 0.38F * a, 30);
		groundRing(vc, pose, 0.0, 0.078, 0.0, 0.65, 0.08, yellow, 0.32F * a * pulse, 22);
		// 旋转火舌弧线
		for (int i = 0; i < 6; i++) {
			double s0 = ageSec * 1.8 + i * (Math.PI * 2.0 / 6.0);
			groundArc(vc, pose, 0.0, 0.09, 0.0, 2.35, 0.16, s0, s0 + 0.68, i % 2 == 0 ? orange : deepRed, 0.58F * a, 10);
			groundArc(vc, pose, 0.0, 0.095, 0.0, 1.25, 0.12, -s0 * 1.4, -s0 * 1.4 + 0.55, yellow, 0.45F * a, 8);
		}
		// 火焰粒子（火舌粒子向上跳动）
		for (int i = 0; i < 46; i++) {
			double r = Math.sqrt(hash01(seed, i * 5 + 1)) * 2.9;
			double ang = hash01(seed, i * 5 + 2) * Math.PI * 2.0 + ageSec * 0.25;
			double x = Math.cos(ang) * r;
			double z = Math.sin(ang) * r;
			double speed = 2.2 + hash01(seed, i * 5 + 3) * 2.6;
			double phase = (hash01(seed, i * 5 + 4) + ageSec * speed) % 1.0;
			double y = 0.12 + phase * (0.55 + 0.85 * hash01(seed, i * 5 + 5));
			double size = 0.075 + 0.12 * (1.0 - phase) * hash01(seed, i * 5 + 6);
			float[] col = phase < 0.3 ? yellow : (phase < 0.65 ? orange : deepRed);
			float alpha = (float) (a * (1.0 - phase * 0.75) * 0.95);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 1.8, deepRed, alpha * 0.32F);
			billboardDiamond(vc, pose, right, up, x, y, z, size, col, alpha * 0.85F);
			billboardDiamond(vc, pose, right, up, x, y, z, size * 0.45, yellow, alpha * 0.95F);
		}
		// 地面火油飞溅小点
		for (int i = 0; i < 14; i++) {
			double ang = hash01(seed, 700 + i) * Math.PI * 2.0;
			double r = 0.4 + hash01(seed, 730 + i) * 2.3;
			billboardOrb(vc, pose, right, up, Math.cos(ang) * r, 0.08, Math.sin(ang) * r, 0.05, orange, 0.55F * a);
		}
		billboardOrb(vc, pose, right, up, 0.0, 0.45, 0.0, 0.45 * pulse, orange, 0.55F * a);
	}

	// ============================== 吟唱（客户端本地实体） ==============================

	private static void renderChant(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		boolean heal = state.kind == 1;
		float progress = state.progress;
		double time = state.entityAge / 20.0;
		float[] accent = heal ? GREEN : CYAN;
		float[] accent2 = heal ? GOLD : WHITE;
		float[] accent3 = heal ? TEAL : BLUE;

		// 脚下蓄力环 + 顺时针进度弧
		float pulse = 0.45F + 0.22F * (float) Math.sin(time * 6.0);
		groundRing(vc, pose, 0.0, 0.045, 0.0, 0.85, 0.045, accent3, pulse, 28);
		if (progress > 0.02F) {
			double start = -Math.PI * 0.5;
			groundArc(vc, pose, 0.0, 0.06, 0.0, 0.98, 0.075, start, start + Math.PI * 2.0 * progress, accent2, 0.92F, 28);
			groundArc(vc, pose, 0.0, 0.062, 0.0, 0.98, 0.16, start, start + Math.PI * 2.0 * progress, accent, 0.22F, 28);
		}
		if (progress >= 0.999F) {
			float rp = 0.68F + 0.28F * (float) Math.sin(time * 11.0);
			groundRing(vc, pose, 0.0, 0.065, 0.0, 1.16, 0.04, accent2, rp, 24);
		}

		// 剑刃：吟唱期间只显示脚下进度环，剑刃粒子只在发射后出现，避免低头时挡视线
		if (!heal) {
			return;
		}

		// 身体周围竖直能量光带（随进度增强）
		beam(vc, pose, right, 0.0, 0.06, 0.0, 1.28, 0.035 + 0.03 * progress, accent, 0.12F + 0.2F * progress, 0.0F);

		// 10 个环绕上升光点
		for (int i = 0; i < 10; i++) {
			double phase = i / 10.0 * Math.PI * 2.0;
			double radius = 1.15 - 0.42 * progress + 0.14 * Math.sin(time * 3.0 + i);
			double angle = time * (heal ? 2.4 : 4.0) + phase;
			double wy = 0.12 + ((time * 1.15 + i * 0.09) % 1.0) * (1.3 + 0.4 * progress);
			double wx = Math.cos(angle) * radius;
			double wz = Math.sin(angle) * radius;
			float alpha = 0.6F + 0.3F * (float) Math.sin(time * 7.5 + phase);
			float[] col = i % 3 == 0 ? accent2 : accent;
			billboardOrb(vc, pose, right, up, wx, wy, wz, 0.04 + 0.02 * progress, col, alpha);
		}

		// 手上凝聚光球
		double size = 0.16 + 0.26 * progress;
		float orbPulse = 0.55F + 0.35F * progress;
		billboardDiamond(vc, pose, right, up, 0.0, 1.34, 0.0, size * 2.1, accent3, 0.14F + 0.1F * progress);
		billboardDiamond(vc, pose, right, up, 0.0, 1.34, 0.0, size * 1.15, accent, orbPulse);
		billboardDiamond(vc, pose, right, up, 0.0, 1.34, 0.0, Math.max(0.04, size * 0.45), WHITE, 0.65F + 0.3F * progress);
		if (progress >= 0.999F) {
			float rp = 0.7F + 0.25F * (float) Math.sin(time * 12.0);
			billboardRing(vc, pose, right, up, 0.0, 1.34, 0.0, Math.max(0.3, size * 1.55), 0.055, accent2, rp, 24);
			billboardOrb(vc, pose, right, up, 0.0, 1.34, 0.0, 0.16 + 0.05 * Math.sin(time * 10.0), WHITE, 0.9F);
		}
	}
	// ============================== 落冰：巨型冰柱从天而降 + 砸地碎裂 ==============================

	private static void renderFallingIce(VertexConsumer vc, PoseStack.Pose pose, SpellVfxRenderState state, Vector3f right, Vector3f up) {
		float age = state.entityAge;
		float[] iceDeep = {0.22F, 0.55F, 0.92F};
		float[] iceMid = {0.42F, 0.80F, 0.97F};
		float[] iceLight = {0.82F, 0.96F, 1.0F};
		float[] white = {1.0F, 1.0F, 1.0F};
		float[] gold = {1.0F, 0.90F, 0.62F};
		if (age < 6.0F) {
			// 下落阶段：冰柱从高空砸下，带高空冰晶云与风雪拖尾
			float t = Math.max(0.0F, Math.min(1.0F, age / 6.0F));
			double dropY = (1.0 - t * t) * 9.5 + 4.4;
			double tailLen = 2.6 + t * 4.2;
			billboardOrb(vc, pose, right, up, 0.0, dropY + 3.3, 0.0, 1.8, iceDeep, 0.42F);
			billboardOrb(vc, pose, right, up, 0.0, dropY + 2.8, 0.0, 1.2, iceLight, 0.40F);
			// 冰柱主体（底端尖锐朝下）
			for (int i = 0; i < 18; i++) {
				double u = i / 17.0;
				double y = dropY + u * 5.2;
				double width = 0.62 * (1.0 - u * 0.72);
				double jitter = 0.05 * Math.sin(i * 2.1 + state.seedId);
				billboardDiamond(vc, pose, right, up, jitter, y, 0.0, width * 1.45, iceDeep, 0.88F);
				billboardDiamond(vc, pose, right, up, jitter - 0.04, y, 0.0, width * 1.05, iceMid, 0.95F);
				billboardDiamond(vc, pose, right, up, jitter - 0.07, y, 0.0, width * 0.52, iceLight, 0.96F);
				billboardDiamond(vc, pose, right, up, jitter - 0.09, y, 0.0, width * 0.22, white, 0.95F);
			}
			// 底端巨大冰锥尖
			billboardDiamond(vc, pose, right, up, 0.0, dropY - 0.45, 0.0, 0.42, iceMid, 0.95F);
			billboardDiamond(vc, pose, right, up, 0.0, dropY - 0.95, 0.0, 0.30, iceLight, 0.96F);
			billboardDiamond(vc, pose, right, up, 0.0, dropY - 1.35, 0.0, 0.18, white, 0.98F);
			// 两侧锯齿冰棱
			for (int i = 0; i < 10; i++) {
				double u = i / 9.0;
				double y = dropY + 0.5 + u * 4.2;
				double baseW = 0.68 * (1.0 - u * 0.62);
				double side = (i % 2 == 0) ? 1.0 : -1.0;
				double len = 0.34 + (i % 3) * 0.12;
				double px = side * (baseW + len * 0.5);
				billboardDiamond(vc, pose, right, up, px + side * len * 0.35, y - len * 0.3, 0.0, 0.26 * (1.0 - u * 0.35), iceMid, 0.86F);
				billboardDiamond(vc, pose, right, up, px + side * len * 0.7, y - len * 0.62, 0.0, 0.13, iceLight, 0.94F);
				billboardDiamond(vc, pose, right, up, px + side * len * 0.95, y - len * 0.92, 0.0, 0.065, white, 0.95F);
			}
			// 拖尾光柱与风雪粒子
			for (int i = 0; i < 14; i++) {
				double yy = dropY + 4.8 + i * (tailLen / 14.0);
				double tw = 0.34 * (1.0 - i / 16.0);
				billboardOrb(vc, pose, right, up, 0.0, yy, 0.0, tw * 2.0, iceDeep, 0.30F);
				billboardDiamond(vc, pose, right, up, 0.0, yy, 0.0, tw, iceLight, 0.62F);
				billboardDiamond(vc, pose, right, up, 0.0, yy, 0.0, tw * 0.45, white, 0.86F);
			}
			for (int i = 0; i < 16; i++) {
				double ang = i * (Math.PI * 2.0 / 16.0) + age * 0.7;
				double r = 0.7 + (i % 4) * 0.35;
				double yy = dropY + 0.8 + (i % 5) * 1.1;
				billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, yy, Math.sin(ang) * r, 0.075, i % 2 == 0 ? iceLight : white, 0.85F);
			}
			groundRing(vc, pose, 0.0, 0.05, 0.0, 0.65 + t * 1.5, 0.05, iceLight, 0.45F + 0.35F * t, 26);
			return;
		}
		// 砸地/碎裂阶段（tick 6..24）
		float prog = Math.max(0.0F, Math.min(1.0F, (age - 6.0F) / 18.0F));
		float alpha = Math.max(0.0F, 1.0F - prog * 0.92F);
		groundRing(vc, pose, 0.0, 0.06, 0.0, 0.8 + prog * 4.2, 0.16 * (1.0F - prog) + 0.03F, iceLight, 0.92F * alpha, 30);
		groundRing(vc, pose, 0.0, 0.07, 0.0, 0.55 + prog * 2.8, 0.10 * (1.0F - prog) + 0.025F, iceMid, 0.86F * alpha, 26);
		groundRing(vc, pose, 0.0, 0.08, 0.0, 0.40 + prog * 1.7, 0.065 * (1.0F - prog) + 0.02F, white, 0.78F * alpha, 22);
		billboardRing(vc, pose, right, up, 0.0, 0.7 + prog * 0.9, 0.0, 0.8 + prog * 3.0, 0.085, iceLight, 0.82F * alpha, 28);
		billboardRing(vc, pose, right, up, 0.0, 0.9 + prog * 0.6, 0.0, 0.5 + prog * 1.6, 0.05, gold, 0.30F * alpha, 24);
		billboardOrb(vc, pose, right, up, 0.0, 0.55, 0.0, 1.9 * (1.0F - prog * 0.5F), iceDeep, 0.52F * alpha);
		billboardOrb(vc, pose, right, up, 0.0, 0.55, 0.0, 1.15 * (1.0F - prog * 0.45F), iceLight, 0.58F * alpha);
		billboardDiamond(vc, pose, right, up, 0.0, 0.55, 0.0, 0.55 * (1.0F - prog * 0.4F), white, 0.97F * alpha);
		if (prog < 0.45F) {
			float remain = 1.0F - prog / 0.45F;
			double h = 2.3 * remain;
			for (int i = 0; i < 9; i++) {
				double u = i / 8.0;
				double y = u * h;
				double w = 0.46 * (1.0 - u * 0.35);
				billboardDiamond(vc, pose, right, up, 0.0, y, 0.0, w * 1.2, iceDeep, 0.85F * alpha);
				billboardDiamond(vc, pose, right, up, 0.0, y, 0.0, w * 0.85, iceMid, 0.90F * alpha);
				billboardDiamond(vc, pose, right, up, 0.0, y, 0.0, w * 0.42, white, 0.95F * alpha);
			}
			billboardDiamond(vc, pose, right, up, 0.0, h + 0.25, 0.0, 0.36 * remain, iceLight, 0.95F * alpha);
		}
		for (int i = 0; i < 18; i++) {
			double ang = i * (Math.PI * 2.0 / 18.0) + state.seedId * 0.17;
			double dd = Math.cos(ang), zz = Math.sin(ang);
			double r = 0.5 + prog * (3.4 + (i % 3) * 0.45);
			double x = dd * r, z = zz * r;
			double y = 0.25 + Math.sin(prog * Math.PI) * (1.8 + (i % 4) * 0.35) + Math.sin(ang * 3.0) * 0.2;
			double sz = (i % 3 == 0 ? 0.25 : 0.17) * (1.0F - prog * 0.38F);
			billboardOrb(vc, pose, right, up, x, y, z, sz * 1.7, iceDeep, 0.32F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 1.25, i % 2 == 0 ? iceMid : iceDeep, 0.82F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 0.78, i % 3 == 0 ? white : iceLight, 0.92F * alpha);
			billboardDiamond(vc, pose, right, up, x, y, z, sz * 0.32, white, 0.95F * alpha);
			for (int j = 1; j <= 4; j++) {
				double tr = r * (1.0 - j * 0.10);
				billboardDiamond(vc, pose, right, up, dd * tr, y - j * 0.09, zz * tr, sz * (0.60 - j * 0.12),
						j % 2 == 0 ? iceLight : iceMid, 0.62F * alpha);
			}
		}
		if (prog < 0.65F) {
			float upH = Math.min(1.0F, prog / 0.25F) * (1.0F - Math.max(0.0F, (prog - 0.45F) / 0.2F));
			for (int i = 0; i < 8; i++) {
				double ang = i * (Math.PI * 2.0 / 8.0) + 0.45;
				double r = 1.45 + (i % 2) * 0.45;
				double x = Math.cos(ang) * r, z = Math.sin(ang) * r;
				double h = (0.6 + (i % 3) * 0.35) * upH;
				billboardDiamond(vc, pose, right, up, x, h * 0.45, z, 0.2, iceDeep, 0.78F * alpha);
				billboardDiamond(vc, pose, right, up, x, h * 0.72, z, 0.13, iceLight, 0.90F * alpha);
				billboardDiamond(vc, pose, right, up, x, h, z, 0.08, white, 0.94F * alpha);
			}
		}
		for (int i = 0; i < 16; i++) {
			double ang = i * 0.3927 + prog * 2.0 + state.seedId * 0.11;
			double r = 1.1 + (i % 4) * 0.5 + prog * 1.4;
			billboardDiamond(vc, pose, right, up, Math.cos(ang) * r, 0.35 + prog * 2.8 + Math.sin(i * 1.3) * 0.4, Math.sin(ang) * r,
					0.06, i % 3 == 0 ? white : iceLight, 0.82F * alpha);
		}
	}

}
