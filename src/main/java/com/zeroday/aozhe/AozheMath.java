package com.zeroday.aozhe;

/** 所有数值公式的纯函数实现，便于脱离 Minecraft 运行自检。 */
public final class AozheMath {
	private AozheMath() {
	}

	/** 等级带来的属性加成：min(等级 * perLevel, 初始上限 + 祭坛阶数 * 每阶上限增量)。 */
	public static double bonus(double perLevel, double initialCap, double capPerTier, int level, int altarTier) {
		double cap = Math.max(0.0, initialCap + Math.max(0, altarTier) * capPerTier);
		double raw = Math.max(0, level) * perLevel;
		return Math.max(0.0, Math.min(raw, cap));
	}

	/** 从坐标原点 (originX, originZ) 到 (x, z) 的水平欧氏距离。 */
	public static double horizontalDistance(double x, double z, double originX, double originZ) {
		double dx = x - originX;
		double dz = z - originZ;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** 怪物等级上限 = floor(d / stepDistance) * capPerStep。 */
	public static int mobLevelCap(double distance, double stepDistance, int capPerStep) {
		if (stepDistance <= 0.0 || distance <= 0.0) {
			return 0;
		}
		int gradient = (int) Math.floor(distance / stepDistance);
		return Math.max(0, gradient * Math.max(0, capPerStep));
	}

	/** 非 Boss 怪物等级 = round(上限 * random(minRoll, maxRoll))；上限为 0 时等级为 0。 */
	public static int rollMobLevel(int cap, double minRoll, double maxRoll, double random01) {
		if (cap <= 0) {
			return 0;
		}
		double lo = Math.min(minRoll, maxRoll);
		double hi = Math.max(minRoll, maxRoll);
		double r = Math.max(0.0, Math.min(1.0, random01));
		return (int) Math.round(cap * (lo + r * (hi - lo)));
	}

	/** Boss 等级：mode=CAP 固定为上限；mode=CAP_X1_2 为 round(上限 * multiplier)。 */
	public static int bossLevel(int cap, String mode, double multiplier) {
		if (cap <= 0) {
			return 0;
		}
		if ("CAP_X1_2".equalsIgnoreCase(mode)) {
			return (int) Math.round(cap * multiplier);
		}
		return cap;
	}

	/** 击杀怪物基础经验 = max(minXp, floor(maxHealth*hpFactor + attack*attackFactor + mobLevel*levelFactor))。 */
	public static double mobKillXp(double maxHealth, double attack, int mobLevel,
			double hpFactor, double attackFactor, double levelFactor, double minXp) {
		double value = Math.floor(maxHealth * hpFactor + attack * attackFactor + mobLevel * levelFactor);
		return Math.max(minXp, value);
	}

	/** Boss 额外倍率 = 1 + extraPerLevel * bossLevel / levelDivisor（默认 1 + 0.1 * 等级 / 10）。 */
	public static double bossXpMultiplier(int bossLevel, double extraPerLevel, double levelDivisor) {
		double divisor = levelDivisor <= 0.0 ? 1.0 : levelDivisor;
		return 1.0 + extraPerLevel * Math.max(0, bossLevel) / divisor;
	}

	/**
	 * PvP 递减倍率：窗口内第 1 次击杀为 1.0；之后每次乘 decay（默认 0.5），不低于 minMultiplier（默认 0.05）。
	 * @param priorKillsInWindow 该击杀者在本窗口内已击杀同一受害者的次数
	 */
	public static double pvpMultiplier(int priorKillsInWindow, double decay, double minMultiplier) {
		if (priorKillsInWindow <= 0) {
			return 1.0;
		}
		double d = Math.max(0.0, Math.min(1.0, decay));
		double floor = Math.max(0.0, Math.min(1.0, minMultiplier));
		return Math.max(floor, Math.pow(d, priorKillsInWindow));
	}

	/** 时运只增加奥石数量：基础 1 个，时运 N 时随机额外 0..N 个。 */
	public static int aetherStoneDropCount(int fortuneLevel, int roll0ToFortune) {
		int fortune = Math.max(0, fortuneLevel);
		if (fortune == 0) {
			return 1;
		}
		int roll = Math.max(0, Math.min(fortune, roll0ToFortune));
		return 1 + roll;
	}

	/** 秘石保底：计数达到阈值（500）后下一次强制掉落。 */
	public static boolean pityForcesDrop(int failuresBefore, int threshold) {
		return threshold > 0 && failuresBefore >= threshold;
	}
}
