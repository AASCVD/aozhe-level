package com.zeroday.aozhe.client;

import com.zeroday.aozhe.wand.WandItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 客户端当前选中的法术槽（服务端 WandSelection 通过 SelectSlot 包同步切换）与法术冷却倒计时。 */
public final class WandClientState {
	public static int selectedSlot = 0;
	public static boolean gWasDown = false;
	private static final Map<String, Long> COOLDOWN_END_MS = new ConcurrentHashMap<>();
	private static String chantSpellId;
	private static int chantTicksLeft;
	private static int chantTotalTicks;

	private WandClientState() {
	}

	public static void cycle(int slotCount, int delta) {
		int max = Math.max(1, slotCount);
		int value = (selectedSlot + delta) % max;
		if (value < 0) {
			value += max;
		}
		selectedSlot = value;
	}

	/** 服务端下发冷却：记录到客户端本地时钟，用于阻止冷却期间进入拉弓吟唱状态。 */
	public static void setCooldown(String spellId, int ticks) {
		if (spellId == null) {
			return;
		}
		COOLDOWN_END_MS.put(spellId, System.currentTimeMillis() + Math.max(0, ticks) * 50L);
	}

	public static long remainingCooldownTicks(String spellId) {
		if (spellId == null) {
			return 0L;
		}
		Long end = COOLDOWN_END_MS.get(spellId);
		if (end == null) {
			return 0L;
		}
		long remainingMs = end - System.currentTimeMillis();
		if (remainingMs <= 0L) {
			COOLDOWN_END_MS.remove(spellId);
			return 0L;
		}
		return (remainingMs + 49L) / 50L;
	}

	public static void clearCooldowns() {
		COOLDOWN_END_MS.clear();
	}

	/** 服务端确认进入吟唱后，客户端让法杖进入原版 BOW 拉弓使用状态（仅视觉/本地 useItem，不发送 use 包）。 */
	public static void startChantVisual(Minecraft minecraft, String spellId, int ticks) {
		LocalPlayer player = minecraft.player;
		if (player == null) {
			return;
		}
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof WandItem)) {
			return;
		}
		chantSpellId = spellId;
		chantTicksLeft = Math.max(1, ticks);
		chantTotalTicks = chantTicksLeft;
		player.startUsingItem(InteractionHand.MAIN_HAND);
	}

	/** 每客户端 tick 递减吟唱动画计时；吟唱结束/切走法杖/死亡时停止拉弓状态。 */
	public static void tickChantVisual(Minecraft minecraft) {
		if (chantTicksLeft <= 0) {
			return;
		}
		LocalPlayer player = minecraft.player;
		if (player == null || !player.isAlive() || !(player.getMainHandItem().getItem() instanceof WandItem)) {
			stopChantVisual(minecraft);
			return;
		}
		chantTicksLeft--;
		if (chantTicksLeft <= 0) {
			stopChantVisual(minecraft);
		}
	}

	public static void stopChantVisual(Minecraft minecraft) {
		LocalPlayer player = minecraft == null ? null : minecraft.player;
		if (player != null && player.isUsingItem() && player.getUseItem().getItem() instanceof WandItem) {
			player.stopUsingItem();
		}
		chantTicksLeft = 0;
		chantTotalTicks = 0;
		chantSpellId = null;
	}

	public static String chantSpellId() {
		return chantTicksLeft > 0 ? chantSpellId : null;
	}

	public static float chantProgress() {
		if (chantTicksLeft <= 0 || chantTotalTicks <= 0) {
			return 0.0F;
		}
		return Math.max(0.0F, Math.min(1.0F, (chantTotalTicks - chantTicksLeft) / (float) chantTotalTicks));
	}
}
