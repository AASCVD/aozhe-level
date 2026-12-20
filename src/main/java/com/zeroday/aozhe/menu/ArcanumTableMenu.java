package com.zeroday.aozhe.menu;

import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 奥秘台容器：槽 0=奥石（升级材料，不再需要技能书）；另含原版玩家背包 36 格。 */
public class ArcanumTableMenu extends AbstractContainerMenu {
	public static final int AETHER_SLOT = 0;
	public static final int PLAYER_START = 1;
	public static final int INVENTORY_X = 23;
	public static final int INVENTORY_Y = 150;

	private final SimpleContainer station = new SimpleContainer(1);

	public ArcanumTableMenu(int containerId, Inventory inventory) {
		super(AozheMenus.ARCANUM_TABLE, containerId);
		this.addSlot(new Slot(station, AETHER_SLOT, 14, 82) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(AozheItems.AETHER_STONE);
			}
		});
		this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
	}

	public ItemStack getStationStack(int index) {
		return station.getItem(index);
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
			if (stack.is(AozheItems.AETHER_STONE)) {
				moved = this.moveItemStackTo(stack, AETHER_SLOT, AETHER_SLOT + 1, false);
			}
			if (!moved) {
				if (index < PLAYER_START + 27) {
					moved = this.moveItemStackTo(stack, PLAYER_START + 27, this.slots.size(), false);
				} else {
					moved = this.moveItemStackTo(stack, PLAYER_START, PLAYER_START + 27, false);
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
			for (int i = 0; i < 1; i++) {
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
