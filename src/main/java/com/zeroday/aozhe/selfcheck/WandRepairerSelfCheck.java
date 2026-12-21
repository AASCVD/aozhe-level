package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.wand.WandRepairerService;
import com.zeroday.aozhe.registry.AozheBlocks;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheMenus;
import net.minecraft.world.item.BlockItem;

import java.util.ArrayList;
import java.util.List;

/** 奥法法杖修复器：每颗秘石恢复 50 耐久，按损坏值自动使用最少所需秘石（不超过可用数量）的纯规则自检。 */
public final class WandRepairerSelfCheck {
	private WandRepairerSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	private static boolean planEquals(WandRepairerService.RepairPlan plan, int used, int restored, int remaining) {
		return plan.stonesUsed() == used && plan.durabilityRestored() == restored && plan.remainingDamage() == remaining;
	}

	public static AozheSelfCheck.Result run() {
		List<String> failures = new ArrayList<>();
		int[] total = {0};

		check(failures, total, WandRepairerService.DURABILITY_PER_STONE == 50, "each Aether Stone must restore 50 durability");
		check(failures, total, AozheBlocks.WAND_REPAIRER instanceof com.zeroday.aozhe.block.WandRepairerBlock,
				"wand_repairer must be registered as a placeable WandRepairerBlock");
		check(failures, total, AozheItems.WAND_REPAIRER instanceof BlockItem blockItem
						&& blockItem.getBlock() == AozheBlocks.WAND_REPAIRER,
				"wand_repairer item must be the BlockItem for the repairer block");
		check(failures, total, AozheMenus.WAND_REPAIRER != null, "wand_repairer menu type must be registered");
		check(failures, total, WandRepairerService.stonesNeeded(0) == 0, "full wand needs 0 stones");
		check(failures, total, WandRepairerService.stonesNeeded(1) == 1, "1 missing durability needs 1 stone");
		check(failures, total, WandRepairerService.stonesNeeded(50) == 1, "50 missing durability needs 1 stone");
		check(failures, total, WandRepairerService.stonesNeeded(51) == 2, "51 missing durability needs 2 stones");
		check(failures, total, WandRepairerService.stonesNeeded(120) == 3, "120 missing durability needs 3 stones");
		check(failures, total, WandRepairerService.stonesNeeded(250) == 5, "a broken 250-durability wand needs 5 stones");
		check(failures, total, WandRepairerService.stonesNeeded(-10) == 0, "negative damage is treated as full");

		check(failures, total, planEquals(WandRepairerService.plan(0, 10), 0, 0, 0), "full wand consumes nothing even with stones");
		check(failures, total, planEquals(WandRepairerService.plan(1, 1), 1, 1, 0), "1 missing durability uses one stone and restores only 1");
		check(failures, total, planEquals(WandRepairerService.plan(50, 1), 1, 50, 0), "50 missing durability uses one stone and repairs to full");
		check(failures, total, planEquals(WandRepairerService.plan(51, 1), 1, 50, 1), "insufficient stones repair partially: 51 missing with 1 stone leaves 1");
		check(failures, total, planEquals(WandRepairerService.plan(51, 2), 2, 51, 0), "51 missing with 2 stones repairs to full using exactly 2");
		check(failures, total, planEquals(WandRepairerService.plan(120, 10), 3, 120, 0), "120 missing with 10 stones uses only needed 3 stones");
		check(failures, total, planEquals(WandRepairerService.plan(120, 2), 2, 100, 20), "120 missing with 2 stones restores 100 and leaves 20");
		check(failures, total, planEquals(WandRepairerService.plan(250, 5), 5, 250, 0), "broken 250-durability wand with 5 stones is fully repaired");
		check(failures, total, planEquals(WandRepairerService.plan(250, 64), 5, 250, 0), "surplus stones are never consumed");
		check(failures, total, planEquals(WandRepairerService.plan(120, 0), 0, 0, 120), "no stones performs no repair");
		check(failures, total, planEquals(WandRepairerService.plan(-5, 3), 0, 0, 0), "negative damage never consumes stones");
		check(failures, total, planEquals(WandRepairerService.plan(60, -3), 0, 0, 60), "negative stone count cannot repair");

		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
