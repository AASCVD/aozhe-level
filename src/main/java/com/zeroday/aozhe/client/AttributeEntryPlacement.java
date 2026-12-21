package com.zeroday.aozhe.client;

/** 属性加点入口的纯坐标计算：生存/创造背包页均放到面板右侧外沿，不与原版槽位重叠；空间不足时退到左侧外沿。 */
public final class AttributeEntryPlacement {
	public static final int BUTTON_SIZE = 18;
	public static final int GAP = 6;
	public static final int MARGIN = 4;

	private AttributeEntryPlacement() {
	}

	public static int x(boolean survivalInventory, int leftPos, int imageWidth, int scaledWidth) {
		int rightSide = leftPos + imageWidth + GAP;
		if (rightSide + BUTTON_SIZE <= scaledWidth - 2) {
			return rightSide;
		}
		return Math.max(2, leftPos - GAP - BUTTON_SIZE);
	}

	public static int y(int topPos) {
		return topPos + MARGIN;
	}
}
