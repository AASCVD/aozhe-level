package com.zeroday.aozhe.item;

import com.zeroday.aozhe.melee.MeleeQuality;
import com.zeroday.aozhe.melee.MeleeWeaponData;
import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * 品质光泽：沿用原版附魔光泽实现路径。
 * 原版 ItemStack.hasFoil() 优先读取 ENCHANTMENT_GLINT_OVERRIDE，否则问 Item.isFoil(stack)；
 * 模型提交时据此设置 FoilType.STANDARD，由 ItemFeatureRenderer 叠加 enchanted_glint_item 着色层。
 * 因此品质高于“普通”的近战武器与法杖设置 ENCHANTMENT_GLINT_OVERRIDE=true 即可显示原版附魔光泽。
 */
public final class QualityGlint {
	private QualityGlint() {
	}

	public static boolean shouldGlint(ItemStack stack) {
		return tierOf(stack) > 0;
	}

	/** 品质档位：0=普通/无品质，1..7 对应优秀→传奇；近战与法杖枚举顺序一致。 */
	public static int tierOf(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}
		if (MeleeWeaponSystem.isMeleeWeapon(stack) && MeleeWeaponSystem.isInitialized(stack)) {
			return MeleeWeaponData.get(stack).quality.ordinal();
		}
		if (com.zeroday.aozhe.armor.ArmorQualitySystem.isInitialized(stack)) {
			return com.zeroday.aozhe.armor.ArmorQualitySystem.get(stack).quality.ordinal();
		}
		if (stack.getItem() instanceof WandItem) {
			WandData data = WandComponents.get(stack);
			return data != null ? WandQuality.byIndex(data.quality()).ordinal() : 0;
		}
		return 0;
	}

	/** 返回组件是否发生变化。普通品质不写入任何覆盖，保留原版附魔自身的光泽行为。 */
	public static boolean refresh(ItemStack stack) {
		if (!shouldGlint(stack)) {
			return false;
		}
		if (Boolean.TRUE.equals(stack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE))) {
			return false;
		}
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
		return true;
	}
}
