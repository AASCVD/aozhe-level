package com.zeroday.aozhe;

import net.minecraft.server.level.ServerLevel;

/**
 * 隐藏的奥法能量（奥法浓度）：按世界种子 + 维度 + 坐标确定的平滑空间场，数值范围 [minConcentration, maxConcentration]。
 * 影响：1) 玩家法力自然恢复速度；2) 怪物生成时按当地浓度强化生命与攻击力（快照写入怪物 NBT）。
 */
public final class ArcaneConcentration {
	private ArcaneConcentration() {
	}

	public static double normalizedAt(ServerLevel level, double x, double z) {
		AozheConfig.ArcaneCfg cfg = AozheConfig.get().arcane;
		long dimensionSalt = ((long) level.dimension().identifier().hashCode()) * 0x9E3779B97F4A7C15L;
		long seed = level.getSeed() ^ dimensionSalt;
		return ArcaneNoise.normalized(seed, x, z, cfg.scale, cfg.octaves, cfg.persistence, cfg.contrast);
	}

	/** 该位置的实际奥法浓度（默认 0..100）。 */
	public static double at(ServerLevel level, double x, double z) {
		AozheConfig.ArcaneCfg cfg = AozheConfig.get().arcane;
		return cfg.minConcentration + normalizedAt(level, x, z) * (cfg.maxConcentration - cfg.minConcentration);
	}

	/** 玩家每秒法力恢复量 = baseRegenPerSecond + 浓度 × regenPerConcentration。 */
	public static double manaRegenPerSecond(double concentration) {
		AozheConfig.ArcaneCfg cfg = AozheConfig.get().arcane;
		return Math.max(0.0, cfg.manaRegenBasePerSecond + Math.max(0.0, concentration) * cfg.manaRegenPerConcentration);
	}

	/** 怪物生命倍率 = 1 + (浓度/100) × healthFactorPer100（默认 100 浓度时 ×1.5）。 */
	public static double mobHealthFactor(double concentration) {
		AozheConfig.ArcaneCfg cfg = AozheConfig.get().arcane;
		return Math.max(0.0, 1.0 + Math.max(0.0, concentration) / 100.0 * cfg.mobHealthFactorPer100);
	}

	/** 怪物攻击倍率 = 1 + (浓度/100) × attackFactorPer100（默认 100 浓度时 ×1.5）。 */
	public static double mobAttackFactor(double concentration) {
		AozheConfig.ArcaneCfg cfg = AozheConfig.get().arcane;
		return Math.max(0.0, 1.0 + Math.max(0.0, concentration) / 100.0 * cfg.mobAttackFactorPer100);
	}
}
