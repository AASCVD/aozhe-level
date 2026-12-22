package com.zeroday.aozhe.wand;

/**
 * 法杖品质：普通、优秀、精良、稀有、史诗、传说、神话、传奇。
 * 法术强度 / 法力消耗两条属性的“出现概率”按需求文档原样录入（>=100 视为必定出现）；
 * 额外属性加强用 [触发概率, 加强比例] 表示（例如 {0.20, 0.20} = 20% 概率 ×1.20）。
 */
public enum WandQuality {
	COMMON("common", 0, 0),
	UNCOMMON("uncommon", 0, 1),
	FINE("fine", 0, 3),
	RARE("rare", 0, 4),
	EPIC("epic", 1, 5),
	LEGENDARY("legendary", 2, 5),
	MYTHIC("mythic", 2, 5),
	TRANSCENDENT("transcendent", 3, 7);

	private static final double[] SPELL_POWER_PRESENCE = {10, 15, 52, 88, 100, 100, 120, 220};
	private static final double[] MANA_COST_PRESENCE = {5, 10, 42, 78, 95, 100, 110, 150};
	private static final double[][] NONE = new double[0][];

	private final String id;
	private final int minSpecial;
	private final int maxSpecial;

	WandQuality(String id, int minSpecial, int maxSpecial) {
		this.id = id;
		this.minSpecial = minSpecial;
		this.maxSpecial = maxSpecial;
	}

	public String id() {
		return id;
	}

	public String translationKey() {
		return "wand_quality.aozhe." + id;
	}

	public int tier() {
		return ordinal();
	}

	public int minSpecial() {
		return minSpecial;
	}

	public int maxSpecial() {
		return maxSpecial;
	}

	public double spellPowerPresenceChance() {
		return SPELL_POWER_PRESENCE[ordinal()];
	}

	public double manaCostPresenceChance() {
		return MANA_COST_PRESENCE[ordinal()];
	}

	/** 法杖品质固有吟唱时间缩减：普通0%、优秀10%、精良20%、稀有30%、史诗40%、传说50%、神话60%、传奇70%。 */
	public double chantTimeReduction() {
		return switch (this) {
			case COMMON -> 0.0;
			case UNCOMMON -> 0.10;
			case FINE -> 0.20;
			case RARE -> 0.30;
			case EPIC -> 0.40;
			case LEGENDARY -> 0.50;
			case MYTHIC -> 0.60;
			case TRANSCENDENT -> 0.70;
		};
	}

	public double[][] spellPowerEnhancements() {
		return switch (this) {
			case LEGENDARY -> new double[][]{{0.20, 0.20}};
			case MYTHIC -> new double[][]{{0.40, 0.25}};
			case TRANSCENDENT -> new double[][]{{0.50, 0.30}, {0.10, 0.50}};
			default -> NONE;
		};
	}

	public double[][] manaCostEnhancements() {
		return switch (this) {
			case LEGENDARY -> new double[][]{{0.10, 0.20}};
			case MYTHIC -> new double[][]{{0.20, 0.25}};
			case TRANSCENDENT -> new double[][]{{0.30, 0.30}, {0.02, 0.50}};
			default -> NONE;
		};
	}

	public static WandQuality byIndex(int index) {
		WandQuality[] values = values();
		return values[Math.max(0, Math.min(values.length - 1, index))];
	}

	public static WandQuality byId(String id) {
		for (WandQuality q : values()) {
			if (q.id.equalsIgnoreCase(id)) {
				return q;
			}
		}
		return COMMON;
	}

	/** 法杖 / 技能书掉落品质权重（%）：普通75.4478、优秀15、精良5、稀有3、史诗1.5、传说0.05、神话0.002、传奇0.0002。 */
	public static final double[] DROP_WEIGHTS = {75.4478, 15.0, 5.0, 3.0, 1.5, 0.05, 0.002, 0.0002};

	public static WandQuality rollWeighted(net.minecraft.util.RandomSource random) {
		double roll = random.nextDouble() * 100.0;
		double cumulative = 0.0;
		for (WandQuality quality : values()) {
			cumulative += DROP_WEIGHTS[quality.ordinal()];
			if (roll < cumulative) {
				return quality;
			}
		}
		return TRANSCENDENT;
	}
}
