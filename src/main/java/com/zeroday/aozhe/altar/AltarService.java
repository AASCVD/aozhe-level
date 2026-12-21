package com.zeroday.aozhe.altar;

import com.zeroday.aozhe.AozheConfig;
import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozhePlayerData;
import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.SimpleMenuProvider;
import com.zeroday.aozhe.menu.AltarMenu;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 奥者祭坛：7x7 黑曜石平台（四角为金块），平台上方中央为祭坛核心。
 * 每次升级消耗：秘者之石 ×1、钻石 ×8、金块 ×4（从背包扣，结构中金块不消耗）、奥者等级 −10、法力 −100。
 */
public final class AltarService {
	/** 祭坛底座固定为 3×3（半径 1）：四角金块、其余黑曜石（兼容金块放在四角上方）。 */
	public static final int PLATFORM_RADIUS = 1;
	private static final Map<UUID, BlockPos> OPEN_POS = new HashMap<>();

	private AltarService() {
	}

	public static void clearOpenPos(UUID playerId) {
		OPEN_POS.remove(playerId);
	}

	/** 右键祭坛核心：结构正确才打开界面，结构错误只提示。 */
	public static boolean openMenu(ServerPlayer player, ServerLevel level, BlockPos corePos) {
		AozheConfig.AltarCfg altar = AozheConfig.get().altar;
		if (!checkStructure(level, corePos, PLATFORM_RADIUS)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.altar.invalid_structure"));
			return false;
		}
		OPEN_POS.put(player.getUUID(), corePos.immutable());
		player.openMenu(new SimpleMenuProvider(
				(containerId, inventory, p) -> new AltarMenu(containerId, inventory),
				Component.translatable("screen.aozhe.altar")));
		return true;
	}

	/** 界面“升级祭坛”按钮：再次校验结构、距离与材料后升级。 */
	public static void tryUpgradeFromMenu(ServerPlayer player) {
		BlockPos corePos = OPEN_POS.get(player.getUUID());
		if (corePos == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.altar.invalid_structure"));
			return;
		}
		if (!(player.level() instanceof ServerLevel level)
				|| player.distanceToSqr(corePos.getX() + 0.5, corePos.getY() + 0.5, corePos.getZ() + 0.5) > 256.0) {
			player.sendSystemMessage(Component.translatable("message.aozhe.altar.invalid_structure"));
			return;
		}
		tryUpgrade(player, level, corePos);
	}

	public static boolean checkStructure(ServerLevel level, BlockPos corePos, int radius) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				BlockPos base = corePos.offset(dx, -1, dz);
				boolean corner = Math.abs(dx) == radius && Math.abs(dz) == radius;
				if (corner) {
					Block baseBlock = level.getBlockState(base).getBlock();
					// 兼容两种四角金块摆法：金块直接作为底座角块，或 7×7 黑曜石底座四角上方各放一个金块
					boolean goldCorner = baseBlock == Blocks.GOLD_BLOCK
							|| (baseBlock == Blocks.OBSIDIAN
									&& level.getBlockState(corePos.offset(dx, 0, dz)).getBlock() == Blocks.GOLD_BLOCK);
					if (!goldCorner) {
						return false;
					}
				} else if (level.getBlockState(base).getBlock() != Blocks.OBSIDIAN) {
					return false;
				}
			}
		}
		return true;
	}

	public static boolean tryUpgrade(ServerPlayer player, ServerLevel level, BlockPos corePos) {
		AozheConfig cfg = AozheConfig.get();
		AozheConfig.AltarCfg altar = cfg.altar;
		AozhePlayerData data = AozheLevelService.data(player);

		if (!checkStructure(level, corePos, PLATFORM_RADIUS)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.altar.invalid_structure"));
			return false;
		}
		if (data.level < altar.requiredLevel) {
			player.sendSystemMessage(Component.translatable("message.aozhe.altar.level_too_low", altar.requiredLevel));
			return false;
		}
		if (data.mana + 1.0E-9 < altar.manaCost) {
			player.sendSystemMessage(Component.translatable("message.aozhe.altar.mana_too_low", formatNumber(altar.manaCost)));
			return false;
		}
		if (count(player, AozheItems.MYSTIC_STONE) < altar.mysticCost
				|| count(player, Items.DIAMOND) < altar.diamondCost
				|| count(player, Items.GOLD_BLOCK) < altar.goldBlockCost) {
			player.sendSystemMessage(Component.translatable("message.aozhe.altar.missing_items",
					altar.mysticCost, altar.diamondCost, altar.goldBlockCost));
			return false;
		}

		// 扣材料（结构里的金块保留）
		remove(player, AozheItems.MYSTIC_STONE, altar.mysticCost);
		remove(player, Items.DIAMOND, altar.diamondCost);
		remove(player, Items.GOLD_BLOCK, altar.goldBlockCost);
		// 扣法力与等级（addLevels 会立即重算属性并钳制生命/法力）
		AozheLevelService.addMana(player, -altar.manaCost);
		AozheLevelService.addLevels(player, -altar.requiredLevel);
		int oldAltarTier = data.altarTier;
		data.altarTier++;
		AozheLevelService.applyAttributes(player);
		AozheLevelService.sync(player);
		com.zeroday.aozhe.api.AozheEventApi.fireAltarUpgrade(player, oldAltarTier, data.altarTier);
		player.sendSystemMessage(Component.translatable("message.aozhe.altar.success", data.altarTier));
		return true;
	}

	public static int count(ServerPlayer player, Item item) {
		Inventory inventory = player.getInventory();
		int total = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void remove(ServerPlayer player, Item item, int amount) {
		if (amount <= 0) {
			return;
		}
		Inventory inventory = player.getInventory();
		int remaining = amount;
		for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				int take = Math.min(remaining, stack.getCount());
				stack.shrink(take);
				remaining -= take;
				if (stack.isEmpty()) {
					inventory.setItem(slot, ItemStack.EMPTY);
				}
			}
		}
		inventory.setChanged();
	}

	private static String formatNumber(double value) {
		if (value == Math.rint(value)) {
			return Long.toString((long) value);
		}
		return String.format(java.util.Locale.ROOT, "%.1f", value);
	}
}
