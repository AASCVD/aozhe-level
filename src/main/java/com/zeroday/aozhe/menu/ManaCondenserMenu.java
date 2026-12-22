package com.zeroday.aozhe.menu;

import com.zeroday.aozhe.blockentity.ManaCondenserBlockEntity;
import com.zeroday.aozhe.registry.AozheBlocks;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 法力凝聚器 UI：槽0奥石输入、槽1法力瓶输出；ContainerData同步选择档位/当前批次/进度/浓度。 */
public class ManaCondenserMenu extends AbstractContainerMenu {
	public static final int INPUT_SLOT = 0;
	public static final int OUTPUT_SLOT = 1;
	public static final int PLAYER_START = 2;
	public static final int INVENTORY_X = 29;
	public static final int INVENTORY_Y = 156;
	public static final int DATA_SELECTED = 0;
	public static final int DATA_ACTIVE = 1;
	public static final int DATA_PROGRESS = 2;
	public static final int DATA_TARGET = 3;
	public static final int DATA_CONCENTRATION = 4;
	public static final int DATA_COUNT = 5;

	private final ManaCondenserBlockEntity condenser;
	private final ContainerLevelAccess access;
	private final ContainerData data;

	public ManaCondenserMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null);
	}

	public ManaCondenserMenu(int containerId, Inventory inventory, ManaCondenserBlockEntity condenser) {
		super(AozheMenus.MANA_CONDENSER, containerId);
		this.condenser = condenser;
		this.access = condenser != null ? ContainerLevelAccess.create(condenser.getLevel(), condenser.getBlockPos()) : null;
		Container container = condenser != null ? condenser : new SimpleContainer(2);
		this.addSlot(new Slot(container, INPUT_SLOT, 21, 82) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(AozheItems.AETHER_STONE);
			}
		});
		this.addSlot(new Slot(container, OUTPUT_SLOT, 143, 82) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
		if (condenser != null) {
			this.data = new ContainerData() {
				@Override
				public int get(int index) {
					return switch (index) {
						case DATA_SELECTED -> condenser.selectedTier();
						case DATA_ACTIVE -> condenser.activeTier();
						case DATA_PROGRESS -> condenser.progressMana();
						case DATA_TARGET -> condenser.targetMana();
						case DATA_CONCENTRATION -> condenser.concentrationPercent();
						default -> 0;
					};
				}

				@Override
				public void set(int index, int value) {
				}

				@Override
				public int getCount() {
					return DATA_COUNT;
				}
			};
		} else {
			this.data = new SimpleContainerData(DATA_COUNT);
		}
		this.addDataSlots(this.data);
	}

	public int selectedTier() {
		return data.get(DATA_SELECTED);
	}

	public int activeTier() {
		return data.get(DATA_ACTIVE);
	}

	public int progressMana() {
		return data.get(DATA_PROGRESS);
	}

	public int targetMana() {
		return data.get(DATA_TARGET);
	}

	public int concentrationPercent() {
		return data.get(DATA_CONCENTRATION);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (condenser != null && id >= 0 && id <= 2) {
			condenser.setSelectedTier(id);
			this.broadcastChanges();
			return true;
		}
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		if (access == null) {
			return true;
		}
		return stillValid(access, player, AozheBlocks.MANA_CONDENSER);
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
			if (stack.is(AozheItems.AETHER_STONE)) {
				if (!this.moveItemStackTo(stack, INPUT_SLOT, INPUT_SLOT + 1, false)) {
					return ItemStack.EMPTY;
				}
			} else {
				if (index < PLAYER_START + 27) {
					if (!this.moveItemStackTo(stack, PLAYER_START + 27, this.slots.size(), false)) {
						return ItemStack.EMPTY;
					}
				} else if (!this.moveItemStackTo(stack, PLAYER_START, PLAYER_START + 27, false)) {
					return ItemStack.EMPTY;
				}
			}
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return result;
	}
}
