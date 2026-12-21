package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.spell.WandSelection;

import java.util.ArrayList;
import java.util.List;

/** 法杖槽位循环/规范化自检：防止退出重进后客户端残留旧槽位，或绝对槽位包被错误取模。 */
public final class WandSlotSelfCheck {
	private WandSlotSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	public static AozheSelfCheck.Result run() {
		List<String> failures = new ArrayList<>();
		int[] total = {0};

		check(failures, total, WandSelection.normalizeSlot(0, 3) == 0, "slot 0 normalizes to 0");
		check(failures, total, WandSelection.normalizeSlot(2, 3) == 2, "slot 2 normalizes to 2 with 3 slots");
		check(failures, total, WandSelection.normalizeSlot(3, 3) == 0, "slot 3 wraps to 0 with 3 slots");
		check(failures, total, WandSelection.normalizeSlot(-1, 3) == 2, "slot -1 wraps to 2 with 3 slots");
		check(failures, total, WandSelection.normalizeSlot(5, 0) == 0, "zero/negative slot count is clamped to 1 slot");

		check(failures, total, WandSelection.nextSlot(0, 1, 3) == 1, "0 + scroll down -> slot 1 (0-based 1)");
		check(failures, total, WandSelection.nextSlot(1, 1, 3) == 2, "slot 1 + scroll down -> slot 2");
		check(failures, total, WandSelection.nextSlot(2, 1, 3) == 0, "slot 2 + scroll down wraps to slot 0");
		check(failures, total, WandSelection.nextSlot(0, -1, 3) == 2, "slot 0 + scroll up wraps to slot 2");
		check(failures, total, WandSelection.nextSlot(2, -1, 3) == 1, "slot 2 + scroll up -> slot 1");
		check(failures, total, WandSelection.nextSlot(3, 1, 3) == 1, "stale out-of-range current slot is normalized before cycling");
		check(failures, total, WandSelection.nextSlot(0, 0, 3) == 0, "zero delta keeps the current slot");
		// 退出重进：服务端回到 0，客户端也重置为 0；第一次向下滚两边都必须得到 1，旧实现客户端从残留 2 算出 0 → 显示错位。
		int serverAfterRejoin = WandSelection.nextSlot(0, 1, 3);
		int clientAfterReset = WandSelection.nextSlot(0, 1, 3);
		check(failures, total, serverAfterRejoin == 1 && clientAfterReset == serverAfterRejoin,
				"after rejoin reset both client and server must agree: slot 0 +1 -> slot 1");
		// 绝对目标槽位由客户端送入服务端，服务端只做规范化；若客户端传 1，服务端不得再当 delta 叠回旧值。
		check(failures, total, WandSelection.normalizeSlot(1, 3) == 1, "absolute target slot 1 must stay 1 on server");

		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
