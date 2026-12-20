package com.zeroday.aozhe.api;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 可被“洞察之眼”等探测法术发现的隐藏陷阱数据接口。
 * 其他模组只需在 {@link TrapProvider#getHiddenTraps(ServerPlayer)} 返回当前存活陷阱的实现对象。
 */
public interface AozheTrap {
	/** 陷阱所在维度/世界；必须与探测玩家处于同一 ServerLevel 才会被扫描。 */
	ServerLevel level();

	/** 陷阱世界坐标（通常取陷阱地面中心）。 */
	Vec3 position();

	/** 陷阱施法者的奥者等级；高于观察者等级时，洞察之眼只有 0.5% 概率显示（否则 60%）。 */
	int casterLevel();

	/** 陷阱到期的绝对服务器 tick（{@code server.getTickCount()} 时间轴）；到期的陷阱不会被显示。 */
	long expiresAtGameTick();

	/** 陷阱是否仍然存在（未被触发/拆除）；默认 true。 */
	default boolean isActive() {
		return true;
	}

	/** 施法者（放置者）UUID，可空；不参与洞察之眼概率计算。 */
	default UUID casterId() {
		return null;
	}

	/**
	 * 被洞察之眼成功发现时的回调（可选）：可在此生成自定义提示粒子/音效/状态。
	 * 若未实现，客户端仍会收到本模组统一的陷阱标记显示（本地青/白/金雪花光柱标记，持续 durationTicks）。
	 */
	default void onRevealedByInsight(ServerPlayer viewer, int durationTicks) {
	}
}
