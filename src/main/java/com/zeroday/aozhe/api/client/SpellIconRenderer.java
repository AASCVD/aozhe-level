package com.zeroday.aozhe.api.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * 法术图标绘制回调（客户端）：左上角 (x, y)，基准尺寸 16×16 逻辑像素，按 scale 放大。
 * 例：画一个 16×16 像素图，每个像素 fill(x + px*scale, y + py*scale, x + (px+1)*scale, y + (py+1)*scale, argb)。
 */
@FunctionalInterface
public interface SpellIconRenderer {
	void draw(GuiGraphicsExtractor graphics, int x, int y, int scale);

	/**
	 * 便捷工厂：用 16×16 字符像素图 + 调色板生成图标绘制器。
	 * rows 每行最多 16 字符，'.' 透明；其余字符为 0-9/a-f 十六进制调色板下标。
	 */
	static SpellIconRenderer pixelMap(int[] palette, String... rows) {
		return (graphics, x, y, scale) -> {
			for (int row = 0; row < rows.length && row < 16; row++) {
				String line = rows[row];
				for (int col = 0; col < line.length() && col < 16; col++) {
					char code = line.charAt(col);
					if (code == '.' || code == ' ') {
						continue;
					}
					int index = Character.digit(code, 16);
					if (index < 0 || index >= palette.length) {
						continue;
					}
					int px = x + col * scale;
					int py = y + row * scale;
					graphics.fill(px, py, px + scale, py + scale, palette[index]);
				}
			}
		};
	}
}
