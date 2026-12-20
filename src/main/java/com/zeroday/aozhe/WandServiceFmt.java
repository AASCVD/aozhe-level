package com.zeroday.aozhe;

import java.util.Locale;

/** 数字显示小工具，避免多处重复实现。 */
public final class WandServiceFmt {
	private WandServiceFmt() {
	}

	public static String fmt(double value) {
		if (Math.abs(value - Math.rint(value)) < 1.0E-4) {
			return Long.toString((long) Math.rint(value));
		}
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
