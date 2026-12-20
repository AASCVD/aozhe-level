package com.zeroday.aozhe.menu;

import com.zeroday.aozhe.registry.AozheMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 奥者祭坛容器：只含原版玩家背包 36 格，方便在界面内整理升级材料；升级按钮由服务端校验结构与材料。 */
public class AltarMenu extends AbstractContainerMenu {
	public static final int INVENTORY_X = 23;
	public static final int INVENTORY_Y = 188;

	public AltarMenu(int containerId, Inventory inventory) {
		super(AozheMenus.ALTAR, containerId);
		this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (index < 0 || index >= this.slots.size()) {
			return ItemStack.EMPTY;
		}
		Slot slot = this.slots.get(index);
		if (slot == null || !slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack result = stack.copy();
		if (index < 27) {
			if (!this.moveItemStackTo(stack, 27, 36, false)) {
				return ItemStack.EMPTY;
			}
		} else if (index < 36) {
			if (!this.moveItemStackTo(stack, 0, 27, false)) {
				return ItemStack.EMPTY;
			}
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return result;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		com.zeroday.aozhe.altar.AltarService.clearOpenPos(player.getUUID());
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}
}
