package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.AozheTrap;
import com.zeroday.aozhe.api.TrapProvider;
import com.zeroday.aozhe.network.WandPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 隐藏陷阱统一注册与探测：内置 aozhe:frost_trap 与所有通过 AozheApi.registerTrapProvider 注册的其他模组陷阱。
 * 洞察之眼与 API revealHiddenTraps 都走这里，对每个陷阱独立掷骰，并把发现的坐标只发给探测玩家。
 */
public final class TrapRegistry {
	public static final Identifier BUILTIN_FROST_TRAP_ID = AozheMod.id("frost_trap");
	private static final Map<Identifier, TrapProvider> PROVIDERS = new LinkedHashMap<>();

	static {
		PROVIDERS.put(BUILTIN_FROST_TRAP_ID, viewer -> FrostTrapManager.snapshotHiddenTraps());
	}

	private TrapRegistry() {
	}

	public static synchronized void registerProvider(Identifier id, TrapProvider provider) {
		if (id == null || provider == null) {
			throw new IllegalArgumentException("trap provider id and provider must not be null");
		}
		PROVIDERS.put(id, provider);
	}

	public static synchronized boolean unregisterProvider(Identifier id) {
		if (id == null || BUILTIN_FROST_TRAP_ID.equals(id)) {
			return false;
		}
		return PROVIDERS.remove(id) != null;
	}

	public static synchronized List<Identifier> providerIds() {
		return Collections.unmodifiableList(new ArrayList<>(PROVIDERS.keySet()));
	}

	private static synchronized List<TrapProvider> snapshotProviders() {
		return new ArrayList<>(PROVIDERS.values());
	}

	/**
	 * 统一探测：对每个已注册提供者的每个陷阱独立判定——
	 * 同维度、未过期、isActive、距离 <= radius；陷阱施法者等级 > 观察者等级时概率 higherChance，否则 normalChance。
	 * 发现后通过 S2C RevealTraps 只向该玩家发送统一标记位置，并调用陷阱的 onRevealedByInsight 回调。
	 */
	public static int revealTraps(ServerPlayer viewer, double radius, double normalChance, double higherChance, int durationTicks) {
		if (viewer == null || !(viewer.level() instanceof ServerLevel viewerLevel)) {
			return 0;
		}
		int viewerLevelValue = AozheLevelService.data(viewer).level;
		long now = viewerLevel.getServer().getTickCount();
		double radiusSq = radius * radius;
		List<Vec3> revealed = new ArrayList<>();
		for (TrapProvider provider : snapshotProviders()) {
			Collection<? extends AozheTrap> traps;
			try {
				traps = provider.getHiddenTraps(viewer);
			} catch (RuntimeException ex) {
				AozheMod.LOGGER.error("TrapProvider failed during insight scan: {}", ex.toString());
				continue;
			}
			if (traps == null) {
				continue;
			}
			for (AozheTrap trap : traps) {
				if (trap == null) {
					continue;
				}
				try {
					ServerLevel trapLevel = trap.level();
					Vec3 pos = trap.position();
					if (trapLevel != viewerLevel || pos == null || !trap.isActive() || trap.expiresAtGameTick() <= now) {
						continue;
					}
					if (pos.distanceToSqr(viewer.position()) > radiusSq) {
						continue;
					}
					double chance = trap.casterLevel() > viewerLevelValue ? higherChance : normalChance;
					if (viewer.getRandom().nextDouble() >= chance) {
						continue;
					}
					revealed.add(pos);
					try {
						trap.onRevealedByInsight(viewer, durationTicks);
					} catch (RuntimeException ex) {
						AozheMod.LOGGER.error("Trap onRevealedByInsight failed: {}", ex.toString());
					}
				} catch (RuntimeException ex) {
					AozheMod.LOGGER.error("Trap evaluation failed during insight scan: {}", ex.toString());
				}
			}
		}
		if (!revealed.isEmpty()) {
			ServerPlayNetworking.send(viewer, new WandPayloads.RevealTraps(List.copyOf(revealed)));
		}
		return revealed.size();
	}
}
