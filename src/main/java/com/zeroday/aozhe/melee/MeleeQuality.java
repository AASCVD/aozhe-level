package com.zeroday.aozhe.melee;

import net.minecraft.util.RandomSource;

import java.util.Locale;

/** 近战武器品质：掉落概率、攻击加成与词条数量区间。 */
public enum MeleeQuality {
	COMMON("common", 75.4478, 0.0, 0.0, 0, 0, 0.0, 0.0),
	UNCOMMON("uncommon", 15.0, 0.10, 0.0, 0, 2, 0.0, 0.0),
	SUPERIOR("superior", 5.0, 0.15, 0.0, 0, 3, 0.0, 0.0),
	RARE("rare", 3.0, 0.20, 0.0, 1, 5, 0.00005, 0.005),
	EPIC("epic", 1.5, 0.30, 20.0, 2, 6, 0.00015, 0.01),
	LEGENDARY("legendary", 0.05, 0.40, 40.0, 3, 8, 0.00115, 0.015),
	MYTHIC("mythic", 0.002, 0.50, 50.0, 3, 10, 0.01115, 0.02),
	RELIC("relic", 0.0002, 0.60, 60.0, 3, 12, 0.05115, 0.03);

	public final String key;
	public final double dropChancePercent;
	public final double attackPercent;
	public final double flatAttack;
	public final int minAffixes;
	public final int maxAffixes;
	public final double blessingChance;
	/** 原版近战武器在稀有及以上获得随机元素攻击（替换原版物理攻击）的概率。 */
	public final double elementChance;

	MeleeQuality(String key, double dropChancePercent, double attackPercent, double flatAttack,
			int minAffixes, int maxAffixes, double blessingChance, double elementChance) {
		this.key = key;
		this.dropChancePercent = dropChancePercent;
		this.attackPercent = attackPercent;
		this.flatAttack = flatAttack;
		this.minAffixes = minAffixes;
		this.maxAffixes = maxAffixes;
		this.blessingChance = blessingChance;
		this.elementChance = elementChance;
	}

	/** 高品质（稀有及以上）掉落必定同步生物等级。 */
	public boolean isHighQuality() {
		return this.ordinal() >= RARE.ordinal();
	}

	/** 元素祝福百分比：稀有10 / 史诗20 / 传说30 / 神话40 / 传奇60；低品质恒0。 */
	public int blessingPercent() {
		return switch (this) {
			case RARE -> 10;
			case EPIC -> 20;
			case LEGENDARY -> 30;
			case MYTHIC -> 40;
			case RELIC -> 60;
			default -> 0;
		};
	}

	public String translationKey() {
		return "quality.aozhe." + this.key;
	}

	public static MeleeQuality byKey(String key) {
		if (key != null) {
			for (MeleeQuality q : values()) {
				if (q.key.equals(key.toLowerCase(Locale.ROOT))) {
					return q;
				}
			}
		}
		return COMMON;
	}

	public static MeleeQuality roll(RandomSource random) {
		return fromRoll(random.nextDouble() * 100.0);
	}

	/** 把 [0,100) 随机数映射到品质；累计概率严格 100%。 */
	public static MeleeQuality fromRoll(double percentRoll) {
		double cursor = 0.0;
		for (MeleeQuality q : values()) {
			cursor += q.dropChancePercent;
			if (percentRoll < cursor) {
				return q;
			}
		}
		return RELIC;
	}
}
