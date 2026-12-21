package com.zeroday.aozhe.api;

import com.zeroday.aozhe.network.CustomVfxPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 其他模组自定义法术/技能 VFX 广播 API：客户端先通过 AozheClientApi.registerSpellVfx 注册渲染回调。 */
public final class AozheVfxApi {
	private AozheVfxApi() {}

	/** 向附近(64格)玩家广播一次自定义 VFX 事件；id 对应客户端注册的 SpellVfxRenderer。 */
	public static int spawn(ServerLevel level, Vec3 pos, Identifier vfxId) {
		if (level == null || pos == null || vfxId == null) return 0;
		int sent = 0;
		Vec3 center = pos;
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(center) <= 64.0 * 64.0) {
				ServerPlayNetworking.send(player, new CustomVfxPayload(vfxId, pos.x, pos.y, pos.z));
				sent++;
			}
		}
		return sent;
	}
}
