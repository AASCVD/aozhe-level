package com.zeroday.aozhe.spell;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 当前法杖选中的法术槽（按玩家，会话级）。 */
public final class WandSelection {
	private static final Map<UUID, Integer> SELECTED = new ConcurrentHashMap<>();

	private WandSelection() {
	}

	public static int get(ServerPlayer player, int slotCount) {
		int max = Math.max(1, slotCount);
		int value = SELECTED.getOrDefault(player.getUUID(), 0);
		if (value < 0 || value >= max) {
			value = 0;
			SELECTED.put(player.getUUID(), 0);
		}
		return value;
	}

	public static int cycle(ServerPlayer player, int delta, int slotCount) {
		int max = Math.max(1, slotCount);
		int value = (get(player, max) + delta) % max;
		if (value < 0) {
			value += max;
		}
		SELECTED.put(player.getUUID(), value);
		return value;
	}

	public static void remove(UUID playerId) {
		SELECTED.remove(playerId);
	}

	public static boolean setSlot(ServerPlayer player, int slot, int slotCount) {
		if (slot < 0 || slot >= slotCount) {
			return false;
		}
		SELECTED.put(player.getUUID(), slot);
		return true;
	}

	public static void clear() {
		SELECTED.clear();
	}
}
