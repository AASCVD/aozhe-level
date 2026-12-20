package com.zeroday.aozhe.menu;

import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheMenus;
import com.zeroday.aozhe.wand.WandItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Prediction;

/**
 * 聚法台容器：3 个专用槽（0=法杖、1=奥石、2=裂化石）+ 原版玩家背包 27 格 + 快捷栏 9 格。
 * 强化时只消耗专用槽里的材料并把专用槽里的法杖升级；关闭界面时专用槽物品自动退回玩家背包。
 */
public class FocusTableMenu extends AbstractContainerMenu {
	public static final int WAND_SLOT = 0;
	public static final int AETHER_SLOT = 1;
	public static final int FRACTURE_SLOT = 2;
	public static final int PLAYER_START = 3;
	public static final int INVENTORY_X = 23;
	public static final int INVENTORY_Y = 154;

	private final SimpleContainer station = new SimpleContainer(3);

	public FocusTableMenu(int containerId, Inventory inventory) {
		super(AozheMenus.FOCUS_TABLE, containerId);
		this.addSlot(new Slot(station, WAND_SLOT, 14, 46) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.getItem() instanceof WandItem;
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		this.addSlot(new Slot(station, AETHER_SLOT, 14, 84) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(AozheItems.AETHER_STONE);
			}
		});
		this.addSlot(new Slot(station, FRACTURE_SLOT, 14, 102) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(AozheItems.FRACTURE_STONE);
			}
		});
		this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
	}

	public ItemStack getStationStack(int index) {
		return station.getItem(index);
	}

	public void setStationStack(int index, ItemStack stack) {
		station.setItem(index, stack);
		this.broadcastChanges();
	}

	public int countStation(int index, Item item) {
		ItemStack stack = station.getItem(index);
		if (!stack.isEmpty() && stack.getItem() == item) {
			return stack.getCount();
		}
		return 0;
	}

	public void shrinkStation(int index, int amount) {
		if (amount <= 0) {
			return;
		}
		ItemStack stack = station.getItem(index);
		if (!stack.isEmpty()) {
			stack.shrink(amount);
			if (stack.isEmpty()) {
				station.setItem(index, ItemStack.EMPTY);
			} else {
				station.setChanged();
			}
		}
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
		if (index < PLAYER_START) {
			if (!this.moveItemStackTo(stack, PLAYER_START, this.slots.size(), false)) {
				return ItemStack.EMPTY;
			}
		} else {
			boolean moved = false;
			if (stack.getItem() instanceof WandItem) {
				moved = this.moveItemStackTo(stack, WAND_SLOT, WAND_SLOT + 1, false);
			} else if (stack.is(AozheItems.AETHER_STONE)) {
				moved = this.moveItemStackTo(stack, AETHER_SLOT, AETHER_SLOT + 1, false);
			} else if (stack.is(AozheItems.FRACTURE_STONE)) {
				moved = this.moveItemStackTo(stack, FRACTURE_SLOT, FRACTURE_SLOT + 1, false);
			}
			if (!moved) {
				if (index < 30) {
					moved = this.moveItemStackTo(stack, 30, 39, false);
				} else {
					moved = this.moveItemStackTo(stack, PLAYER_START, 30, false);
				}
			}
			if (!moved) {
				return ItemStack.EMPTY;
			}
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
		if (player instanceof ServerPlayer) {
			for (int i = 0; i < 3; i++) {
				ItemStack stack = station.getItem(i);
				if (!stack.isEmpty()) {
					station.setItem(i, ItemStack.EMPTY);
					if (!player.getInventory().add(stack)) {
						player.drop(stack, false, Prediction.SERVER_ONLY);
					}
				}
			}
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}
}
