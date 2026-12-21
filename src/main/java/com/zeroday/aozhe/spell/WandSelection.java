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

	/** 将槽位下标规范到 0..slotCount-1（负值按循环处理，避免旧会话/越界值破坏取模结果）。 */
	public static int normalizeSlot(int slot, int slotCount) {
		int max = Math.max(1, slotCount);
		return Math.floorMod(slot, max);
	}

	/** 从 current 循环移动 delta 格后的目标槽位（纯计算，客户端/服务端/自检共用同一规则）。 */
	public static int nextSlot(int current, int delta, int slotCount) {
		int max = Math.max(1, slotCount);
		return normalizeSlot(normalizeSlot(current, max) + delta, max);
	}

	public static int get(ServerPlayer player, int slotCount) {
		int max = Math.max(1, slotCount);
		int raw = SELECTED.getOrDefault(player.getUUID(), 0);
		int value = normalizeSlot(raw, max);
		if (value != raw) {
			SELECTED.put(player.getUUID(), value);
		}
		return value;
	}

	public static int getRawSlot(ServerPlayer player) {
		return Math.max(0, SELECTED.getOrDefault(player.getUUID(), 0));
	}

	public static int cycle(ServerPlayer player, int delta, int slotCount) {
		int max = Math.max(1, slotCount);
		int value = nextSlot(get(player, max), delta, max);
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
