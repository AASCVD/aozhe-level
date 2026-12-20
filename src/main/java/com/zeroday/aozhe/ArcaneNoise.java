package com.zeroday.aozhe;

/**
 * 纯数学的平滑梯度噪声（多倍频 value noise）。用于生成隐藏的“奥法浓度”空间分布：
 * 同一世界种子 + 坐标永远得到同一结果，相邻位置平滑过渡（梯度），大尺度上有多少之分。
 */
public final class ArcaneNoise {
	private ArcaneNoise() {
	}

	public static double normalized(long seed, double x, double z, double scale, int octaves, double persistence, double contrast) {
		double cell = Math.max(1.0, scale);
		double freq = 1.0 / cell;
		double amp = 1.0;
		double total = 0.0;
		double norm = 0.0;
		int oct = Math.max(1, Math.min(8, octaves));
		double pers = Math.max(0.0, Math.min(1.0, persistence));
		for (int i = 0; i < oct; i++) {
			long layerSeed = seed ^ ((i + 1L) * 0x9E3779B97F4A7C15L);
			total += valueNoise(layerSeed, x * freq, z * freq) * amp;
			norm += amp;
			amp *= pers;
			freq *= 2.0;
		}
		double value = norm > 0.0 ? total / norm : 0.5;
		// 对比度拉伸：让冷区/热区更明显，同时保持 [0,1]
		double stretched = (value - 0.5) * Math.max(0.1, contrast) + 0.5;
		return Math.max(0.0, Math.min(1.0, stretched));
	}

	private static double valueNoise(long seed, double x, double z) {
		long ix = (long) Math.floor(x);
		long iz = (long) Math.floor(z);
		double fx = x - ix;
		double fz = z - iz;
		double u = fade(fx);
		double v = fade(fz);
		double n00 = hash01(seed, ix, iz);
		double n10 = hash01(seed, ix + 1L, iz);
		double n01 = hash01(seed, ix, iz + 1L);
		double n11 = hash01(seed, ix + 1L, iz + 1L);
		double a = n00 + (n10 - n00) * u;
		double b = n01 + (n11 - n01) * u;
		return a + (b - a) * v;
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
	}

	private static double hash01(long seed, long x, long z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
		h ^= h >>> 30;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 27;
		h *= 0x94D049BB133111EBL;
		h ^= h >>> 31;
		return (h >>> 11) * 0x1.0P-53;
	}
}
