package com.zeroday.aozhe.item;

import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 绿芒套装：四件套工具类（逐件自然祝福加成、完整套装“自然力量”判定）。 */
public final class GreenRadianceArmor {
	public static final int HELMET_BLESSING_BONUS = 5;
	public static final int CHESTPLATE_BLESSING_BONUS = 6;
	public static final int LEGGINGS_BLESSING_BONUS = 2;
	public static final int BOOTS_BLESSING_BONUS = 2;
	public static final double FULL_SET_NATURE_POWER = 0.10;
	public static final int HELMET_ARMOR = 1;
	public static final int CHESTPLATE_ARMOR = 1;
	public static final int LEGGINGS_ARMOR = 1;
	public static final int BOOTS_ARMOR = 1;
	public static final int HELMET_DURABILITY = 940;
	public static final int CHESTPLATE_DURABILITY = 1200;
	public static final int LEGGINGS_DURABILITY = 955;
	public static final int BOOTS_DURABILITY = 850;

	private GreenRadianceArmor() {
	}

	public static boolean isGreenRadiancePiece(Item item) {
		return item == AozheItems.GREEN_RADIANCE_HELMET || item == AozheItems.GREEN_RADIANCE_CHESTPLATE
				|| item == AozheItems.GREEN_RADIANCE_LEGGINGS || item == AozheItems.GREEN_RADIANCE_BOOTS;
	}

	public static boolean isGreenRadiancePiece(ItemStack stack) {
		return stack != null && !stack.isEmpty() && isGreenRadiancePiece(stack.getItem());
	}

	/** 单件对“自然祝福”词条数值的加成（百分点）：头 5、胸 6、腿 2、靴 2；其他 0。 */
	public static double blessingBonusFor(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0.0;
		}
		Item item = stack.getItem();
		if (item == AozheItems.GREEN_RADIANCE_HELMET) {
			return HELMET_BLESSING_BONUS;
		}
		if (item == AozheItems.GREEN_RADIANCE_CHESTPLATE) {
			return CHESTPLATE_BLESSING_BONUS;
		}
		if (item == AozheItems.GREEN_RADIANCE_LEGGINGS) {
			return LEGGINGS_BLESSING_BONUS;
		}
		if (item == AozheItems.GREEN_RADIANCE_BOOTS) {
			return BOOTS_BLESSING_BONUS;
		}
		return 0.0;
	}

	/** 已装备绿芒各件提供的自然祝福加成总和（百分点）。 */
	public static double equippedBlessingBonus(LivingEntity entity) {
		if (entity == null) {
			return 0.0;
		}
		return blessingBonusFor(entity.getItemBySlot(EquipmentSlot.HEAD))
				+ blessingBonusFor(entity.getItemBySlot(EquipmentSlot.CHEST))
				+ blessingBonusFor(entity.getItemBySlot(EquipmentSlot.LEGS))
				+ blessingBonusFor(entity.getItemBySlot(EquipmentSlot.FEET));
	}

	/** 是否同时装备绿芒头盔、胸甲、护腿、靴子。 */
	public static boolean hasFullSet(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		return isGreenRadiancePiece(entity.getItemBySlot(EquipmentSlot.HEAD))
				&& isGreenRadiancePiece(entity.getItemBySlot(EquipmentSlot.CHEST))
				&& isGreenRadiancePiece(entity.getItemBySlot(EquipmentSlot.LEGS))
				&& isGreenRadiancePiece(entity.getItemBySlot(EquipmentSlot.FEET));
	}

	/** 自然祝福最终数值：法杖词条基础值 + 已装备绿芒件加成（各件独立相加）。 */
	public static double effectiveNatureBlessing(LivingEntity entity, double baseValue) {
		return Math.max(0.0, baseValue) + equippedBlessingBonus(entity);
	}
}
