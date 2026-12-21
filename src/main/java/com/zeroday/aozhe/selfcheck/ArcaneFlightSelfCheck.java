package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.item.SkillBookItem;
import com.zeroday.aozhe.loot.ChestLootManager;
import com.zeroday.aozhe.spell.ArcaneFlightManager;
import com.zeroday.aozhe.spell.ArcaneFlightSpell;
import net.minecraft.resources.Identifier;
import com.zeroday.aozhe.spell.LearnedSpell;
import com.zeroday.aozhe.spell.SkillBookData;
import com.zeroday.aozhe.spell.Spell;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 精良-奥法飞行：法术后端、递增耗蓝、连续飞行计时、15 级解锁与掉落池排除自检。 */
public final class ArcaneFlightSelfCheck {
	private ArcaneFlightSelfCheck() {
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

	public static AozheSelfCheck.Result run() {
		List<String> failures = new ArrayList<>();
		int[] total = {0};

		// ---- 法术定义 ----
		Spell registered = SpellRegistry.get(ArcaneFlightSpell.ID);
		check(failures, total, registered instanceof ArcaneFlightSpell, "arcane_flight must be registered");
		ArcaneFlightSpell spell = (ArcaneFlightSpell) registered;
		check(failures, total, ArcaneFlightSpell.ID.toString().equals("aozhe:arcane_flight"), "id must be aozhe:arcane_flight");
		check(failures, total, near(spell.baseManaCost(), 0.0) && near(spell.manaCostPercentOfMax(), 0.0), "arcane_flight upfront mana cost must be 0");
		check(failures, total, near(spell.baseChantTicks(), 0.0), "arcane_flight chant ticks must be 0");
		check(failures, total, near(spell.baseCooldownTicks(), 0.0), "arcane_flight cooldown ticks must be 0");
		check(failures, total, spell.instantCast(), "arcane_flight must be an instant cast (no bow chanting)");
		check(failures, total, spell.maxQuality() == WandQuality.FINE, "arcane_flight quality must be FINE (精良)");
		check(failures, total, spell.maxLevel() == 1, "arcane_flight must be Lv.1 / not upgradable");
		check(failures, total, !spell.canBeMobCarried(), "arcane_flight must be excluded from mob carry pools");
		LearnedSpell learned = new LearnedSpell(1, WandQuality.FINE.id());
		check(failures, total, learned.qualityEnum() == WandQuality.FINE, "auto-learned quality must serialize as fine");
		check(failures, total, SkillBookItem.clampQuality(ArcaneFlightSpell.ID, WandQuality.COMMON) == WandQuality.FINE, "skill book quality clamp must be FINE");

		// ---- 15 级自动获得门槛 ----
		check(failures, total, ArcaneFlightManager.UNLOCK_LEVEL == 15, "unlock level must be 15");
		check(failures, total, !ArcaneFlightManager.isUnlockLevel(14), "level 14 must not unlock Arcane Flight");
		check(failures, total, ArcaneFlightManager.isUnlockLevel(15) && ArcaneFlightManager.isUnlockLevel(16), "level 15+ must unlock Arcane Flight");
		check(failures, total, ArcaneFlightManager.shouldAutoLearn(15, false), "level 15 without spell must auto-learn");
		check(failures, total, !ArcaneFlightManager.shouldAutoLearn(15, true), "already learned spell must not be granted twice");
		check(failures, total, !ArcaneFlightManager.shouldAutoLearn(14, false), "level 14 must not auto-learn");

		// ---- 每秒耗蓝与 5/10/15 分钟阶梯 ----
		check(failures, total, ArcaneFlightManager.TICKS_PER_SECOND == 20L, "one drain interval must be 20 ticks");
		check(failures, total, ArcaneFlightManager.STEP_ONE_TICKS == 6000L, "5 minutes must be 6000 ticks");
		check(failures, total, ArcaneFlightManager.STEP_TWO_TICKS == 12000L, "10 minutes must be 12000 ticks");
		check(failures, total, ArcaneFlightManager.STEP_THREE_TICKS == 18000L, "15 minutes must be 18000 ticks");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(0L, 1000.0), 20.0), "base flight drain must be 20 mana/s");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(20L, 1000.0), 20.0), "1 second of flight still costs 20");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_ONE_TICKS - 1L, 1000.0), 20.0), "just before 5 minutes drain remains 20");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_ONE_TICKS, 1000.0), 40.0), "at 5 minutes drain becomes 20+20=40");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_TWO_TICKS - 1L, 1000.0), 40.0), "just before 10 minutes drain remains 40");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_TWO_TICKS, 1000.0), 60.0), "at 10 minutes drain becomes 20+20+20=60");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_THREE_TICKS - 1L, 1000.0), 60.0), "just before 15 minutes drain remains 60");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_THREE_TICKS, 1000.0), 80.0), "at 15 minutes with 1000 max mana drain becomes 60 + 2%*1000 = 80");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_THREE_TICKS, 100.0), 62.0), "at 15 minutes with 100 max mana drain becomes 60 + 2 = 62");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_THREE_TICKS, 0.0), 60.0), "zero max mana adds no percentage component");
		check(failures, total, near(ArcaneFlightManager.manaDrainPerSecond(ArcaneFlightManager.STEP_THREE_TICKS, Double.NaN), 60.0), "non-finite max mana adds no percentage component");
		// 每秒末结算时按该秒开始时刻选档：前 5 分钟恰好 300×20，跨过 5 分钟后的下一秒才进入 40。
		check(failures, total, near(ArcaneFlightManager.drainForSecondEndingAt(20L, 1000.0), 20.0), "first second costs 20");
		check(failures, total, near(ArcaneFlightManager.drainForSecondEndingAt(ArcaneFlightManager.STEP_ONE_TICKS, 1000.0), 20.0), "300th second still costs base 20");
		check(failures, total, near(ArcaneFlightManager.drainForSecondEndingAt(ArcaneFlightManager.STEP_ONE_TICKS + 20L, 1000.0), 40.0), "first second after 5 minutes costs 40");
		check(failures, total, near(ArcaneFlightManager.drainForSecondEndingAt(ArcaneFlightManager.STEP_TWO_TICKS, 1000.0), 40.0), "600th second costs 40");
		check(failures, total, near(ArcaneFlightManager.drainForSecondEndingAt(ArcaneFlightManager.STEP_TWO_TICKS + 20L, 1000.0), 60.0), "first second after 10 minutes costs 60");
		check(failures, total, near(ArcaneFlightManager.drainForSecondEndingAt(ArcaneFlightManager.STEP_THREE_TICKS, 1000.0), 60.0), "900th second still costs 60");
		check(failures, total, near(ArcaneFlightManager.drainForSecondEndingAt(ArcaneFlightManager.STEP_THREE_TICKS + 20L, 1000.0), 80.0), "first second after 15 minutes costs 60 + 2% max mana");

		// ---- 连续飞行计时：飞行 +1t，落地/不飞行清零，不扣小数秒 ----
		check(failures, total, ArcaneFlightManager.advanceFlightTicks(0L, true) == 1L, "first airborne tick advances continuous flight to 1");
		check(failures, total, ArcaneFlightManager.advanceFlightTicks(5999L, true) == 6000L, "airborne tick must reach 5-minute boundary");
		check(failures, total, ArcaneFlightManager.advanceFlightTicks(1234L, false) == 0L, "landing / not flying must reset continuous flight timer");
		check(failures, total, ArcaneFlightManager.advanceFlightTicks(0L, false) == 0L, "staying on ground keeps timer at 0");
		check(failures, total, !ArcaneFlightManager.shouldChargeThisTick(0L), "no charge at timer 0");
		check(failures, total, !ArcaneFlightManager.shouldChargeThisTick(19L), "no charge at 19 ticks");
		check(failures, total, ArcaneFlightManager.shouldChargeThisTick(20L), "charge once per 20 ticks (1 second)");
		check(failures, total, !ArcaneFlightManager.shouldChargeThisTick(21L), "no second charge at 21 ticks");
		check(failures, total, ArcaneFlightManager.shouldChargeThisTick(ArcaneFlightManager.STEP_ONE_TICKS), "charge at 5-minute boundary uses raised tier");

		// ---- 自动获得的法术不进入通用随机战利品池 ----
		boolean randomBookLeak = false;
		for (int seed = 0; seed < 256; seed++) {
			ItemStack stack = ChestLootManager.createRandomBook(RandomSource.create(seed));
			if (stack.isEmpty()) {
				continue;
			}
			SkillBookData data = SkillBookItem.dataOf(stack);
			if (data != null && ArcaneFlightSpell.ID.toString().equals(data.spellId())) {
				randomBookLeak = true;
				break;
			}
		}
		check(failures, total, !randomBookLeak, "arcane_flight must never appear in the generic chest skill-book pool");
		check(failures, total, SpellRegistry.all().stream()
				.filter(spell2 -> spell2.canBeMobCarried())
				.noneMatch(spell2 -> ArcaneFlightSpell.ID.equals(spell2.id())), "arcane_flight must be absent from mob-carryable spell pool");
		Identifier[] utilityIds = {com.zeroday.aozhe.spell.UtilitySpells.FEATHER_FALL_ID,
				com.zeroday.aozhe.spell.UtilitySpells.WATER_STRIDE_ID,
				com.zeroday.aozhe.spell.UtilitySpells.CRAFTSMAN_BLESSING_ID,
				com.zeroday.aozhe.spell.UtilitySpells.MENDING_RAIN_ID,
				com.zeroday.aozhe.spell.UtilitySpells.ORE_SENSE_ID,
				com.zeroday.aozhe.spell.UtilitySpells.ARCANE_SIGHT_ID};
		boolean utilityOk = true;
		for (Identifier uid : utilityIds) {
			Spell us = SpellRegistry.get(uid);
			if (us == null || us.canBeMobCarried() || us.baseManaCost() <= 0.0) utilityOk = false;
		}
		check(failures, total, utilityOk, "six utility spells registered with non-zero mana and excluded from mob carry pool");

		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
