package com.zeroday.aozhe.special;

import com.zeroday.aozhe.api.CustomSpecialAttribute;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** 外部注册的自定义特殊属性运行时：背包/装备触发、受击/近战/法术伤害修改。 */
public final class CustomSpecialAttributeRuntime {
	private CustomSpecialAttributeRuntime() {
	}

	public static float modifyIncoming(ServerPlayer player, DamageSource source, float amount) {
		double result = amount;
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
			ItemStack stack = player.getItemBySlot(slot);
			result = applyIncoming(player, stack, source, result);
		}
		return (float) Math.max(0.0, result);
	}

	private static double applyIncoming(ServerPlayer player, ItemStack stack, DamageSource source, double amount) {
		for (Map.Entry<Identifier, Double> e : com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(stack).entrySet()) {
			CustomSpecialAttribute attr = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(e.getKey());
			if (attr == null) {
				continue;
			}
			try {
				amount = attr.modifyIncomingDamage(player, stack, e.getValue(), source, (float) amount);
			} catch (RuntimeException ignored) {
			}
		}
		return amount;
	}

	public static float modifyOutgoing(ServerPlayer player, LivingEntity target, DamageSource source, float amount) {
		ItemStack stack = player.getMainHandItem();
		double result = amount;
		for (Map.Entry<Identifier, Double> e : com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(stack).entrySet()) {
			CustomSpecialAttribute attr = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(e.getKey());
			if (attr == null) {
				continue;
			}
			try {
				result = attr.modifyOutgoingDamage(player, stack, e.getValue(), target, source, (float) result);
			} catch (RuntimeException ignored) {
			}
		}
		return (float) Math.max(0.0, result);
	}

	public static double modifySpell(ServerPlayer player, ItemStack stack, Identifier spellId, double amount) {
		double result = amount;
		if (player == null || stack == null) {
			return result;
		}
		for (Map.Entry<Identifier, Double> e : com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(stack).entrySet()) {
			CustomSpecialAttribute attr = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(e.getKey());
			if (attr == null) {
				continue;
			}
			try {
				result = attr.modifySpellDamage(player, stack, e.getValue(), spellId, result);
			} catch (RuntimeException ignored) {
			}
		}
		return Math.max(0.0, result);
	}

	public static void onPlayerTick(ServerPlayer player) {
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
			ItemStack stack = player.getItemBySlot(slot);
			for (Map.Entry<Identifier, Double> e : com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(stack).entrySet()) {
				CustomSpecialAttribute attr = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(e.getKey());
				if (attr == null) {
					continue;
				}
				try {
					attr.onEquippedTick(player, stack, e.getValue());
				} catch (RuntimeException ignored) {
				}
			}
		}
	}
}
