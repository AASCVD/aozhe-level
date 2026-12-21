package com.zeroday.aozhe.menu;

import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 近战武器升级台：槽0=近战武器，槽1=以太石(AETHER_STONE)，外接玩家背包。 */
public class MeleeUpgradeMenu extends AbstractContainerMenu {
	public static final int WEAPON_SLOT = 0;
	public static final int STONE_SLOT = 1;
	public static final int PLAYER_START = 2;
	public static final int INVENTORY_X = 23;
	public static final int INVENTORY_Y = 154;
	private final SimpleContainer station = new SimpleContainer(2);

	public MeleeUpgradeMenu(int containerId, Inventory inventory) {
		super(AozheMenus.MELEE_UPGRADE_TABLE, containerId);
		this.addSlot(new Slot(station, WEAPON_SLOT, 14, 46) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return MeleeWeaponSystem.isMeleeWeapon(stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		this.addSlot(new Slot(station, STONE_SLOT, 14, 84) {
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

	public void setStationStack(int index, ItemStack stack) {
		station.setItem(index, stack);
		this.broadcastChanges();
	}

	public int countStation(int index, net.minecraft.world.item.Item item) {
		ItemStack stack = station.getItem(index);
		return !stack.isEmpty() && stack.getItem() == item ? stack.getCount() : 0;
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
			if (!this.moveItemStackTo(stack, PLAYER_START, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			boolean moved = false;
			if (MeleeWeaponSystem.isMeleeWeapon(stack)) {
				moved = this.moveItemStackTo(stack, WEAPON_SLOT, WEAPON_SLOT + 1, false);
			} else if (stack.is(AozheItems.AETHER_STONE)) {
				moved = this.moveItemStackTo(stack, STONE_SLOT, STONE_SLOT + 1, false);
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
		if (player instanceof ServerPlayer serverPlayer) {
			for (int i = 0; i < 2; i++) {
				ItemStack stack = station.getItem(i);
				if (!stack.isEmpty()) {
					station.setItem(i, ItemStack.EMPTY);
					if (!serverPlayer.getInventory().add(stack)) {
						serverPlayer.drop(stack, false, Prediction.SERVER_ONLY);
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
