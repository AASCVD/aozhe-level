package com.zeroday.aozhe.melee;

import com.zeroday.aozhe.menu.MeleeUpgradeMenu;
import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** 近战武器升级台：在界面中放入近战武器与以太石，每次消耗材料提升 +1 级（每级+1.3攻击力，无上限）。 */
public final class MeleeUpgradeService {
	/** 每 5 级提高一次单次升级材料需求：Lv.1-5 需1颗，Lv.6-10 需2颗，依此类推。 */
	public static final int LEVELS_PER_STONE_TIER = 5;

	private MeleeUpgradeService() {
	}

	public static int stonesNeeded(int currentLevel) {
		return 1 + Math.max(0, Math.max(1, currentLevel) - 1) / LEVELS_PER_STONE_TIER;
	}

	public static double nextLevelBonus(int currentLevel) {
		return (double) Math.max(1, currentLevel) * MeleeWeaponData.ATTACK_PER_LEVEL;
	}

	public static void tryUpgrade(ServerPlayer player, MeleeUpgradeMenu menu) {
		if (player == null || menu == null) {
			return;
		}
		ItemStack weapon = menu.getStationStack(MeleeUpgradeMenu.WEAPON_SLOT);
		if (com.zeroday.aozhe.armor.ArmorQualitySystem.isArmor(weapon)) {
			com.zeroday.aozhe.armor.ArmorQualitySystem.Data armorData = com.zeroday.aozhe.armor.ArmorQualitySystem.get(weapon);
			int armorNeed = stonesNeeded(armorData.level);
			int armorHave = menu.countStation(MeleeUpgradeMenu.STONE_SLOT, AozheItems.AETHER_STONE);
			if (armorHave < armorNeed) {
				player.sendSystemMessage(Component.translatable("message.aozhe.melee_upgrade.no_stone", armorHave, armorNeed));
				return;
			}
			menu.shrinkStation(MeleeUpgradeMenu.STONE_SLOT, armorNeed);
			int armorOld = armorData.level;
			armorData.level = armorData.level + 1;
			com.zeroday.aozhe.armor.ArmorQualitySystem.save(weapon, armorData);
			com.zeroday.aozhe.armor.ArmorQualitySystem.applyAttributes(weapon);
			menu.setStationStack(MeleeUpgradeMenu.WEAPON_SLOT, weapon);
			player.getInventory().setChanged();
			if (player.level() instanceof ServerLevel level) {
				level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8F, 1.15F);
			}
			player.sendSystemMessage(Component.translatable("message.aozhe.armor_upgrade.success", armorOld, armorData.level, armorNeed));
			return;
		}
		if (!MeleeWeaponSystem.isMeleeWeapon(weapon)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.melee_upgrade.no_weapon"));
			return;
		}
		MeleeWeaponData data = MeleeWeaponData.get(weapon);
		int need = stonesNeeded(data.level);
		int have = menu.countStation(MeleeUpgradeMenu.STONE_SLOT, AozheItems.AETHER_STONE);
		if (have < need) {
			player.sendSystemMessage(Component.translatable("message.aozhe.melee_upgrade.no_stone", have, need));
			return;
		}
		menu.shrinkStation(MeleeUpgradeMenu.STONE_SLOT, need);
		int oldLevel = data.level;
		data.level = data.level + 1;
		data.save(weapon);
		MeleeWeaponSystem.applyAttributes(weapon);
		menu.setStationStack(MeleeUpgradeMenu.WEAPON_SLOT, weapon);
		player.getInventory().setChanged();
		if (player.level() instanceof ServerLevel level) {
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8F, 1.15F);
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.45F, 1.6F);
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.melee_upgrade.success", oldLevel, data.level,
				String.format(java.util.Locale.ROOT, "%.1f", data.levelAttackBonus()), need));
	}
}
