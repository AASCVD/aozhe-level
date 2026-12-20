package com.zeroday.aozhe;

import java.util.ArrayList;
import java.util.List;

/**
 * 默认 exp_segments.json 的生成器。纯计算类。
 *
 * 种子表为需求文档给出的 10 段（1..1550）；1551 起按生成规则继续：
 * 每档宽度在上档基础上 +200，指数在上档基础上 +0.2，指数封顶 4.5（封顶后只加宽），生成到 maxLevel。
 */
public final class ExpCurveGenerator {
	private ExpCurveGenerator() {
	}

	public static List<ExpCurve.Segment> defaultSegments(int widthStep, double exponentStep, double exponentCap, int maxLevel) {
		List<ExpCurve.Segment> list = new ArrayList<>();
		// 需求文档给出的显式表
		list.add(new ExpCurve.Segment(1, 50, 1.3));
		list.add(new ExpCurve.Segment(51, 150, 1.5));
		list.add(new ExpCurve.Segment(151, 250, 1.7));
		list.add(new ExpCurve.Segment(251, 350, 2.2));
		list.add(new ExpCurve.Segment(351, 450, 2.6));
		list.add(new ExpCurve.Segment(451, 650, 2.9));
		list.add(new ExpCurve.Segment(651, 850, 3.3));
		list.add(new ExpCurve.Segment(851, 1250, 3.5));
		list.add(new ExpCurve.Segment(1251, 1350, 3.6));
		list.add(new ExpCurve.Segment(1351, 1550, 3.8));

		int cur = 1550;
		int width = 200; // 最后一段宽度：1351..1550
		double exponent = 3.8;
		int stepWidth = Math.max(1, widthStep);
		double stepExp = Math.max(0.0, exponentStep);
		double cap = Math.max(1.0, exponentCap);
		int limit = Math.max(1550, maxLevel);
		while (cur < limit) {
			width += stepWidth;
			exponent = Math.min(cap, exponent + stepExp);
			int min = cur + 1;
			int max = Math.min(limit, cur + width);
			list.add(new ExpCurve.Segment(min, max, round4(exponent)));
			cur = max;
		}
		return list;
	}

	public static ExpCurve defaultCurve(int widthStep, double exponentStep, double exponentCap, int maxLevel, double expFixed) {
		return new ExpCurve(defaultSegments(widthStep, exponentStep, exponentCap, maxLevel), expFixed);
	}

	public static double round4(double value) {
		return Math.round(value * 10000.0) / 10000.0;
	}
}
