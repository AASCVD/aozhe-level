package com.zeroday.aozhe.blockentity;

import com.zeroday.aozhe.ArcaneConcentration;
import com.zeroday.aozhe.menu.ManaCondenserMenu;
import com.zeroday.aozhe.registry.AozheBlockEntities;
import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** 法力凝聚器方块实体：槽0=奥石输入，槽1=法力瓶输出；按浓度速率逐瓶凝聚。 */
public class ManaCondenserBlockEntity extends BlockEntity implements Container, MenuProvider {
	public static final int INPUT_SLOT = 0;
	public static final int OUTPUT_SLOT = 1;
	public static final int[] MANA_VALUES = {100, 500, 1000};
	public static final int[] AETHER_COSTS = {1, 5, 10};
	public static final int BASE_MANA_PER_SECOND = 10;
	public static final int MAX_MANA_PER_SECOND_BONUS = 40;

	private ItemStack input = ItemStack.EMPTY;
	private ItemStack output = ItemStack.EMPTY;
	private int selectedTier = 0;
	private int activeTier = -1;
	private int progressMana = 0;
	private int targetMana = 0;
	private int concentrationPercent = 0;
	private int tickCounter = 0;

	public ManaCondenserBlockEntity(BlockPos pos, BlockState state) {
		super(AozheBlockEntities.MANA_CONDENSER, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ManaCondenserBlockEntity be) {
		be.tickCounter++;
		if (be.tickCounter % 20 != 0) {
			return;
		}
		double normalized = 0.0;
		if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
			normalized = Math.max(0.0, Math.min(1.0,
					ArcaneConcentration.normalizedAt(serverLevel, pos.getX() + 0.5, pos.getZ() + 0.5)));
		} else {
			return;
		}
		be.concentrationPercent = (int) Math.round(normalized * 100.0);
		if (be.activeTier < 0) {
			be.tryStartBatch();
		}
		if (be.activeTier >= 0) {
			int rate = BASE_MANA_PER_SECOND + (int) Math.round(MAX_MANA_PER_SECOND_BONUS * normalized);
			be.progressMana += rate;
			if (be.progressMana >= be.targetMana) {
				ItemStack bottle = bottleStack(be.activeTier);
				if (be.canAcceptOutput(bottle)) {
					be.addOutput(bottle);
					be.progressMana = 0;
					be.targetMana = 0;
					be.activeTier = -1;
					be.tryStartBatch();
				} else {
					be.progressMana = be.targetMana;
				}
			}
			be.setChanged();
		}
	}

	public static ItemStack bottleStack(int tier) {
		return switch (Math.max(0, Math.min(2, tier))) {
			case 0 -> new ItemStack(AozheItems.MANA_BOTTLE_BASIC);
			case 1 -> new ItemStack(AozheItems.MANA_BOTTLE_MEDIUM);
			default -> new ItemStack(AozheItems.MANA_BOTTLE_ADVANCED);
		};
	}

	private void tryStartBatch() {
		if (activeTier >= 0) {
			return;
		}
		int tier = Math.max(0, Math.min(2, selectedTier));
		ItemStack bottle = bottleStack(tier);
		if (!canAcceptOutput(bottle)) {
			return;
		}
		int cost = AETHER_COSTS[tier];
		if (input.isEmpty() || !input.is(AozheItems.AETHER_STONE) || input.getCount() < cost) {
			return;
		}
		input.shrink(cost);
		if (input.isEmpty()) {
			input = ItemStack.EMPTY;
		}
		activeTier = tier;
		targetMana = MANA_VALUES[tier];
		progressMana = 0;
		setChanged();
	}

	private boolean canAcceptOutput(ItemStack bottle) {
		if (bottle.isEmpty()) {
			return false;
		}
		if (output.isEmpty()) {
			return true;
		}
		return ItemStack.isSameItemSameComponents(output, bottle) && output.getCount() < output.getMaxStackSize();
	}

	private void addOutput(ItemStack bottle) {
		if (output.isEmpty()) {
			output = bottle.copy();
		} else {
			output.grow(1);
		}
	}

	public int selectedTier() {
		return selectedTier;
	}

	public void setSelectedTier(int tier) {
		this.selectedTier = Math.max(0, Math.min(2, tier));
		this.setChanged();
	}

	public int activeTier() {
		return activeTier;
	}

	public int progressMana() {
		return progressMana;
	}

	public int targetMana() {
		return targetMana;
	}

	public int concentrationPercent() {
		return concentrationPercent;
	}

	public ItemStack getInput() {
		return input;
	}

	public ItemStack getOutput() {
		return output;
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		input = in.read("input", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		output = in.read("output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		selectedTier = Math.max(0, Math.min(2, in.getIntOr("selected_tier", 0)));
		activeTier = in.getIntOr("active_tier", -1);
		if (activeTier < -1 || activeTier > 2) {
			activeTier = -1;
		}
		progressMana = Math.max(0, in.getIntOr("progress_mana", 0));
		targetMana = Math.max(0, in.getIntOr("target_mana", 0));
		concentrationPercent = Math.max(0, Math.min(100, in.getIntOr("concentration_percent", 0)));
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.store("input", ItemStack.OPTIONAL_CODEC, input);
		out.store("output", ItemStack.OPTIONAL_CODEC, output);
		out.putInt("selected_tier", selectedTier);
		out.putInt("active_tier", activeTier);
		out.putInt("progress_mana", progressMana);
		out.putInt("target_mana", targetMana);
		out.putInt("concentration_percent", concentrationPercent);
	}

	// ---- Container ----
	@Override
	public int getContainerSize() {
		return 2;
	}

	@Override
	public boolean isEmpty() {
		return input.isEmpty() && output.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return slot == INPUT_SLOT ? input : (slot == OUTPUT_SLOT ? output : ItemStack.EMPTY);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		if (amount <= 0) {
			return ItemStack.EMPTY;
		}
		ItemStack current = getItem(slot);
		if (current.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack removed = current.split(Math.min(amount, current.getCount()));
		if (current.isEmpty()) {
			setItem(slot, ItemStack.EMPTY);
		} else {
			setChanged();
		}
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack current = getItem(slot);
		if (slot == INPUT_SLOT) {
			input = ItemStack.EMPTY;
		} else if (slot == OUTPUT_SLOT) {
			output = ItemStack.EMPTY;
		}
		return current;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (slot == INPUT_SLOT) {
			input = stack.isEmpty() || !stack.is(AozheItems.AETHER_STONE) ? ItemStack.EMPTY : stack;
		} else if (slot == OUTPUT_SLOT) {
			output = stack;
		}
		setChanged();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return slot == INPUT_SLOT && stack.is(AozheItems.AETHER_STONE);
	}

	@Override
	public boolean stillValid(Player player) {
		return level != null && level.getBlockEntity(worldPosition) == this
				&& player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
				worldPosition.getZ() + 0.5) <= 64.0;
	}

	@Override
	public void clearContent() {
		input = ItemStack.EMPTY;
		output = ItemStack.EMPTY;
		setChanged();
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("screen.aozhe.mana_condenser");
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new ManaCondenserMenu(containerId, inventory, this);
	}
}
