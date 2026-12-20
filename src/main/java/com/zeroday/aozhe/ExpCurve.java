package com.zeroday.aozhe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 奥者经验曲线。纯计算类，不依赖 Minecraft。
 * 每级升到下一级所需经验 = floor(100 * 当前等级^exponent)；超出最后一段后用 EXP_FIXED。
 */
public final class ExpCurve {
	public static final double BASE_COEF = 100.0;

	public record Segment(int minLevel, int maxLevel, double exponent) {
		public boolean contains(int level) {
			return level >= minLevel && level <= maxLevel;
		}
	}

	private final List<Segment> segments;
	private final double expFixed;
	private final int fixedFromLevel;

	public ExpCurve(List<Segment> segments, double expFixed) {
		List<Segment> sorted = new ArrayList<>(segments == null ? List.of() : segments);
		sorted.sort(Comparator.comparingInt(Segment::minLevel));
		this.segments = List.copyOf(sorted);
		this.expFixed = expFixed > 0.0 ? expFixed : 1.0;
		this.fixedFromLevel = this.segments.isEmpty() ? 1 : this.segments.get(this.segments.size() - 1).maxLevel() + 1;
	}

	/**
	 * @param level 当前等级；0 级按 1 级的公式处理（0→1 需要 100 经验）
	 * @return 升到下一级所需经验，向下取整
	 */
	public double expToNext(int level) {
		int effective = Math.max(1, level);
		if (effective >= fixedFromLevel) {
			return expFixed;
		}
		Segment segment = segmentAt(effective);
		double exponent;
		if (segment != null) {
			exponent = segment.exponent();
		} else {
			// 配置有缺口时使用不大于当前等级的最后一段指数，避免曲线中断
			exponent = segments.isEmpty() ? 1.0 : segments.get(0).exponent();
			for (Segment candidate : segments) {
				if (candidate.minLevel() <= effective) {
					exponent = candidate.exponent();
				}
			}
		}
		return Math.floor(BASE_COEF * Math.pow(effective, exponent));
	}

	public Segment segmentAt(int level) {
		int effective = Math.max(1, level);
		for (Segment segment : segments) {
			if (segment.contains(effective)) {
				return segment;
			}
		}
		return null;
	}

	/** 显示用：当前等级对应的指数；超出段范围返回 -1（表示使用 EXP_FIXED）。 */
	public double exponentFor(int level) {
		Segment segment = segmentAt(level);
		return segment == null ? -1.0 : segment.exponent();
	}

	public List<Segment> segments() {
		return segments;
	}

	public double expFixed() {
		return expFixed;
	}

	/** 第一使用 EXP_FIXED 的等级（默认 25001）。 */
	public int fixedFromLevel() {
		return fixedFromLevel;
	}

	public int maxDefinedLevel() {
		return fixedFromLevel - 1;
	}
}
