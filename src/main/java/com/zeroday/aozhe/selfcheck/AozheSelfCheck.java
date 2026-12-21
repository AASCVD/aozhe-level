package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.AozheMath;
import com.zeroday.aozhe.ArcaneNoise;
import com.zeroday.aozhe.ExpCurve;
import com.zeroday.aozhe.ExpCurveGenerator;

import java.util.ArrayList;
import java.util.List;

/** 纯 Java 自检：不依赖 Minecraft，可独立用 java -cp build/classes/java/main 运行。 */
public final class AozheSelfCheck {
	private AozheSelfCheck() {
	}

	public record Result(int total, List<String> failures) {
		public int passed() {
			return total - failures.size();
		}
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 1.0E-6;
	}

	public static Result run() {
		List<String> failures = new ArrayList<>();
		int[] total = {0};
		double expFixed = 1_000_000.0;
		ExpCurve curve = ExpCurveGenerator.defaultCurve(200, 0.2, 4.5, 25000, expFixed);
		List<ExpCurve.Segment> segments = curve.segments();

		// ---- 经验曲线表 ----
		check(failures, total, segments.size() == 24, "default segment count expected 24, got " + segments.size());
		check(failures, total, segments.get(0).equals(new ExpCurve.Segment(1, 50, 1.3)), "first segment must be 1..50 exp 1.3");
		check(failures, total, segments.get(9).equals(new ExpCurve.Segment(1351, 1550, 3.8)), "10th segment must be 1351..1550 exp 3.8");
		check(failures, total, segments.get(10).equals(new ExpCurve.Segment(1551, 1950, 4.0)), "11th segment must be 1551..1950 exp 4.0");
		check(failures, total, segments.get(13).equals(new ExpCurve.Segment(3351, 4350, 4.5)), "14th segment must be 3351..4350 exp 4.5");
		check(failures, total, segments.get(segments.size() - 1).maxLevel() == 25000, "last segment must end at 25000");
		check(failures, total, curve.fixedFromLevel() == 25001, "fixedFromLevel expected 25001");
		boolean continuous = segments.get(0).minLevel() == 1;
		boolean exponentCapped = true;
		for (int i = 0; i < segments.size(); i++) {
			ExpCurve.Segment s = segments.get(i);
			if (s.maxLevel() < s.minLevel()) continuous = false;
			if (s.exponent() > 4.5) exponentCapped = false;
			if (i > 0 && s.minLevel() != segments.get(i - 1).maxLevel() + 1) continuous = false;
			if (i > 10) {
				int prevWidth = segments.get(i - 1).maxLevel() - segments.get(i - 1).minLevel() + 1;
				int width = s.maxLevel() - s.minLevel() + 1;
				if (s.maxLevel() != 25000 && width != prevWidth + 200) continuous = false;
			}
		}
		check(failures, total, continuous, "segments must be continuous with +200 tail widths");
		check(failures, total, exponentCapped, "exponent must be capped at 4.5");

		// ---- 每级需求 ----
		check(failures, total, near(curve.expToNext(0), 100.0), "level 0->1 should cost 100");
		check(failures, total, near(curve.expToNext(1), 100.0), "level 1->2 should cost 100");
		check(failures, total, near(curve.expToNext(50), Math.floor(100.0 * Math.pow(50, 1.3))), "level 50 exp mismatch");
		check(failures, total, near(curve.expToNext(51), Math.floor(100.0 * Math.pow(51, 1.5))), "level 51 exp mismatch");
		check(failures, total, near(curve.expToNext(1550), Math.floor(100.0 * Math.pow(1550, 3.8))), "level 1550 exp mismatch");
		check(failures, total, near(curve.expToNext(1551), Math.floor(100.0 * Math.pow(1551, 4.0))), "level 1551 exp mismatch");
		check(failures, total, near(curve.expToNext(25000), Math.floor(100.0 * Math.pow(25000, 4.5))), "level 25000 exp mismatch");
		check(failures, total, near(curve.expToNext(25001), expFixed), "level 25001 must use EXP_FIXED");
		check(failures, total, near(curve.expToNext(999999), expFixed), "far levels must use EXP_FIXED");
		check(failures, total, near(curve.exponentFor(25000), 4.5), "level 25000 exponent must be 4.5");

		// ---- 属性上限 ----
		check(failures, total, near(AozheMath.bonus(1, 20, 5, 100, 0), 20), "health bonus cap at tier 0 should be 20");
		check(failures, total, near(AozheMath.bonus(1, 20, 5, 100, 1), 25), "health bonus cap at tier 1 should be 25");
		check(failures, total, near(AozheMath.bonus(1, 15, 5, 10, 0), 10), "strength bonus at level 10 should be 10");
		check(failures, total, near(AozheMath.bonus(1, 15, 5, 100, 2), 25), "strength cap at tier 2 should be 25");
		check(failures, total, near(AozheMath.bonus(150, 1500, 150, 10, 0), 1500), "mana bonus at level 10 should be 1500");
		check(failures, total, near(AozheMath.bonus(150, 1500, 150, 11, 0), 1500), "mana bonus at level 11 tier 0 capped 1500");
		check(failures, total, near(AozheMath.bonus(150, 1500, 150, 11, 1), 1650), "mana bonus at level 11 tier 1 = 1650");
		check(failures, total, near(AozheMath.bonus(150, 1500, 150, 100, 2), 1800), "mana bonus at tier 2 capped 1800");

		// ---- 怪物等级 ----
		check(failures, total, AozheMath.mobLevelCap(0, 2000, 100) == 0, "distance 0 cap 0");
		check(failures, total, AozheMath.mobLevelCap(1999.9, 2000, 100) == 0, "distance 1999.9 cap 0");
		check(failures, total, AozheMath.mobLevelCap(2000, 2000, 100) == 100, "distance 2000 cap 100");
		check(failures, total, AozheMath.mobLevelCap(5500, 2000, 100) == 200, "distance 5500 cap 200");
		check(failures, total, AozheMath.rollMobLevel(0, 0.8, 1.0, 0.5) == 0, "cap 0 -> level 0");
		check(failures, total, AozheMath.rollMobLevel(100, 0.8, 1.0, 0.0) == 80, "roll min -> 80");
		check(failures, total, AozheMath.rollMobLevel(100, 0.8, 1.0, 1.0) == 100, "roll max -> 100");
		check(failures, total, AozheMath.rollMobLevel(100, 0.8, 1.0, 0.5) == 90, "roll mid -> 90");
		check(failures, total, AozheMath.bossLevel(100, "CAP", 1.2) == 100, "boss CAP mode");
		check(failures, total, AozheMath.bossLevel(100, "CAP_X1_2", 1.2) == 120, "boss CAP_X1_2 mode");
		check(failures, total, AozheMath.bossLevel(0, "CAP_X1_2", 1.2) == 0, "boss cap 0 -> 0");

		// ---- 击杀经验 ----
		check(failures, total, near(AozheMath.mobKillXp(20, 3, 0, 0.5, 1.0, 1.2, 1), 13), "mob xp (20hp,3atk,lv0) = 13");
		check(failures, total, near(AozheMath.mobKillXp(20, 3, 100, 0.5, 1.0, 1.2, 1), 133), "mob xp (20hp,3atk,lv100) = 133");
		check(failures, total, near(AozheMath.mobKillXp(0, 0, 0, 0.5, 1.0, 1.2, 1), 1), "mob xp minimum 1");
		check(failures, total, near(AozheMath.bossXpMultiplier(100, 0.1, 10), 2.0), "boss xp multiplier at level 100 = 2.0");
		check(failures, total, near(AozheMath.bossXpMultiplier(0, 0.1, 10), 1.0), "boss xp multiplier at level 0 = 1.0");

		// ---- PvP 递减 ----
		check(failures, total, near(AozheMath.pvpMultiplier(0, 0.5, 0.05), 1.0), "pvp first kill 1.0");
		check(failures, total, near(AozheMath.pvpMultiplier(1, 0.5, 0.05), 0.5), "pvp second kill 0.5");
		check(failures, total, near(AozheMath.pvpMultiplier(4, 0.5, 0.05), 0.0625), "pvp fifth kill 0.0625");
		check(failures, total, near(AozheMath.pvpMultiplier(5, 0.5, 0.05), 0.05), "pvp sixth kill floors at 0.05");
		check(failures, total, near(AozheMath.pvpMultiplier(20, 0.5, 0.05), 0.05), "pvp far kill floors at 0.05");

		// ---- 秘石矿 ----
		check(failures, total, AozheMath.aetherStoneDropCount(0, 0) == 1, "fortune 0 -> 1");
		check(failures, total, AozheMath.aetherStoneDropCount(3, 0) == 1, "fortune 3 roll 0 -> 1");
		check(failures, total, AozheMath.aetherStoneDropCount(3, 3) == 4, "fortune 3 roll 3 -> 4");
		check(failures, total, AozheMath.pityForcesDrop(499, 500) == false, "pity at 499 not forced");
		check(failures, total, AozheMath.pityForcesDrop(500, 500) == true, "pity at 500 forces next drop");
		check(failures, total, near(AozheMath.horizontalDistance(3000, 4000, 0, 0), 5000), "horizontal distance 3-4-5");

		// ---- 奥法浓度噪声（隐藏能量场）----
		double a1 = ArcaneNoise.normalized(12345L, 100.0, -250.0, 384.0, 3, 0.5, 1.6);
		check(failures, total, a1 >= 0.0 && a1 <= 1.0, "arcane concentration normalized must be in [0,1]");
		check(failures, total, near(a1, ArcaneNoise.normalized(12345L, 100.0, -250.0, 384.0, 3, 0.5, 1.6)), "arcane noise must be deterministic");
		double a2 = ArcaneNoise.normalized(12345L, 100.001, -250.0, 384.0, 3, 0.5, 1.6);
		check(failures, total, Math.abs(a2 - a1) < 0.05, "arcane noise must vary smoothly (gradient)");
		double far1 = ArcaneNoise.normalized(12345L, 0.0, 0.0, 384.0, 3, 0.5, 1.6);
		double far2 = ArcaneNoise.normalized(12345L, 5000.0, 0.0, 384.0, 3, 0.5, 1.6);
		check(failures, total, Math.abs(far2 - far1) > 0.0001, "arcane concentration must differ across distant regions");
		double other = ArcaneNoise.normalized(54321L, 100.0, -250.0, 384.0, 3, 0.5, 1.6);
		check(failures, total, Math.abs(other - a1) > 0.0001, "different world seeds must give different fields");

		// ---- 属性加点入口布局：生存背包必须放在面板外沿，不遮挡槽位；窄屏回退左侧 ----
		int creativeX = com.zeroday.aozhe.client.AttributeEntryPlacement.x(false, 100, 195, 400);
		check(failures, total, creativeX == 301 && creativeX >= 100 + 195 + 6,
				"creative inventory attribute button must also sit outside the right edge of the 195px panel");
		int survivalX = com.zeroday.aozhe.client.AttributeEntryPlacement.x(true, 100, 176, 400);
		check(failures, total, survivalX == 282 && survivalX >= 100 + 176 + 6,
				"survival inventory attribute button must sit outside the right edge of the 176px panel");
		check(failures, total, survivalX + com.zeroday.aozhe.client.AttributeEntryPlacement.BUTTON_SIZE <= 398,
				"survival inventory attribute button must stay inside the scaled screen");
		int narrowX = com.zeroday.aozhe.client.AttributeEntryPlacement.x(true, 22, 176, 220);
		check(failures, total, narrowX + com.zeroday.aozhe.client.AttributeEntryPlacement.BUTTON_SIZE <= 22,
				"narrow survival inventory must fall back to the outside left edge");
		check(failures, total, com.zeroday.aozhe.client.AttributeEntryPlacement.y(40) == 44,
				"attribute entry button keeps topPos+4 vertically");

		return new Result(total[0], List.copyOf(failures));
	}

	public static void main(String[] args) {
		Result result = run();
		System.out.println("AozheSelfCheck: " + result.passed() + "/" + result.total() + " passed");
		for (String failure : result.failures()) {
			System.out.println("FAIL: " + failure);
		}
		if (!result.failures().isEmpty()) {
			System.exit(1);
		}
	}
}
