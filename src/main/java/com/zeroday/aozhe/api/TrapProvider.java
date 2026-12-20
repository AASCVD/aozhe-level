package com.zeroday.aozhe.api;

import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;

/**
 * 隐藏陷阱提供者：洞察之眼或 API 探测法术扫描时按需调用。
 * 实现方负责维护自己的陷阱列表与生命周期；只在被扫描时返回当前隐藏陷阱（建议返回快照，避免并发修改）。
 */
@FunctionalInterface
public interface TrapProvider {
	/**
	 * 返回当前隐藏陷阱。仅服务端主线程调用；可能频繁被不同玩家触发，应保持轻量、无副作用。
	 * viewer 为正在使用探测法术的玩家，可按需过滤维度/距离；扫描器本身会再过滤维度、距离、过期与概率。
	 */
	Collection<? extends AozheTrap> getHiddenTraps(ServerPlayer viewer);
}
