package com.zeroday.aozhe.client;

/** 客户端圣光炮持续引导状态：引导期间降低鼠标视角灵敏度。 */
public final class HolyCannonClient {
	private static volatile boolean channeling;

	private HolyCannonClient() {
	}

	public static void setChanneling(boolean value) {
		channeling = value;
	}

	public static boolean isChanneling() {
		return channeling;
	}
}
