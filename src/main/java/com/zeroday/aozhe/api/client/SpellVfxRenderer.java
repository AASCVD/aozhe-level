package com.zeroday.aozhe.api.client;

import net.minecraft.client.multiplayer.ClientLevel;

/** 其他模组法术自定义 VFX 客户端回调：收到服务端 AozheVfxApi.spawn 广播后调用。 */
@FunctionalInterface
public interface SpellVfxRenderer {
	void onVfx(ClientLevel level, double x, double y, double z);
}
