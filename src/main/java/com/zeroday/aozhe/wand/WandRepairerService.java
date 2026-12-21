package com.zeroday.aozhe.wand;

import com.zeroday.aozhe.menu.WandRepairerMenu;
import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** 奥法法杖修复器：每颗秘石恢复 50 点耐久，一次点击自动使用所需数量（不超过放入的秘石数）。 */
public final class WandRepairerService {
	public static final int DURABILITY_PER_STONE = 50;

	private WandRepairerService() {
	}

	public record RepairPlan(int stonesUsed, int durabilityRestored, int remainingDamage) {
	}

	public static int stonesNeeded(int damage) {
		int safeDamage = Math.max(0, damage);
		return safeDamage == 0 ? 0 : (safeDamage + DURABILITY_PER_STONE - 1) / DURABILITY_PER_STONE;
	}

	/** 纯计算：按当前损坏值与可用秘石数，计算本次消耗、恢复量与剩余损坏值。 */
	public static RepairPlan plan(int damage, int availableStones) {
		int safeDamage = Math.max(0, damage);
		int safeStones = Math.max(0, availableStones);
		int need = stonesNeeded(safeDamage);
		int used = Math.min(need, safeStones);
		int restored = Math.min(safeDamage, used * DURABILITY_PER_STONE);
		return new RepairPlan(used, restored, safeDamage - restored);
	}

	public static void tryRepair(ServerPlayer player, WandRepairerMenu menu) {
		if (player == null || menu == null) {
			return;
		}
		ItemStack wand = menu.getStationStack(WandRepairerMenu.WAND_SLOT);
		if (!(wand.getItem() instanceof WandItem)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand_repairer.no_wand"));
			return;
		}
		if (!wand.isDamageableItem() || wand.getDamageValue() <= 0) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand_repairer.full"));
			return;
		}
		int damage = wand.getDamageValue();
		int available = menu.countStation(WandRepairerMenu.AETHER_SLOT, AozheItems.AETHER_STONE);
		if (available <= 0) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand_repairer.no_stone"));
			return;
		}
		RepairPlan plan = plan(damage, available);
		if (plan.stonesUsed() <= 0 || plan.durabilityRestored() <= 0) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand_repairer.no_stone"));
			return;
		}
		menu.shrinkStation(WandRepairerMenu.AETHER_SLOT, plan.stonesUsed());
		wand.setDamageValue(plan.remainingDamage());
		menu.setStationStack(WandRepairerMenu.WAND_SLOT, wand);
		player.getInventory().setChanged();
		int maxDurability = Math.max(0, wand.getMaxDamage());
		int remainingDurability = Math.max(0, maxDurability - plan.remainingDamage());
		if (player.level() instanceof ServerLevel level) {
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
					SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.65F, 1.45F);
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
					SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.25F);
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.wand_repairer.success",
				plan.stonesUsed(), plan.durabilityRestored(), remainingDurability, maxDurability));
	}
}
