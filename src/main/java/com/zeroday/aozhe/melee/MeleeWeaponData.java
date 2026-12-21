package com.zeroday.aozhe.melee;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Arrays;

/** 近战武器附加数据（存于 CUSTOM_DATA 的 aozhe_melee 子标签）：等级、品质、词条ID、元素祝福。 */
public final class MeleeWeaponData {
	public static final String TAG = "aozhe_melee";
	public static final double ATTACK_PER_LEVEL = 1.3;
	private static final int[] NONE = new int[0];

	public int level = 1;
	public MeleeQuality quality = MeleeQuality.COMMON;
	public int[] affixes = NONE;
	public int blessingPercent = 0;
	public String blessingElement = "";
	/** 原版武器变异获得的元素攻击（15元素path，空=无）。 */
	public String weaponElement = "";
	/** 测试剑专用：同时拥有全部15种元素攻击。 */
	public boolean allElements = false;
	public boolean attributesApplied = false;

	public MeleeWeaponData copy() {
		MeleeWeaponData d = new MeleeWeaponData();
		d.level = level;
		d.quality = quality;
		d.affixes = affixes.clone();
		d.blessingPercent = blessingPercent;
		d.blessingElement = blessingElement;
		d.weaponElement = weaponElement;
		d.allElements = allElements;
		d.attributesApplied = attributesApplied;
		return d;
	}

	public double levelAttackBonus() {
		return Math.max(0, level - 1) * ATTACK_PER_LEVEL;
	}

	public boolean hasAffix(int id) {
		return Arrays.stream(affixes).anyMatch(a -> a == id);
	}

	public static MeleeWeaponData get(ItemStack stack) {
		MeleeWeaponData data = new MeleeWeaponData();
		if (stack == null || stack.isEmpty()) {
			return data;
		}
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		if (custom == null) {
			return data;
		}
		CompoundTag root = custom.copyTag();
		if (!root.contains(TAG)) {
			return data;
		}
		CompoundTag tag = root.getCompound(TAG).orElse(new CompoundTag());
		data.level = Math.max(1, tag.getInt("level").orElse(1));
		data.quality = MeleeQuality.byKey(tag.getString("quality").orElse("common"));
		int[] stored = tag.getIntArray("affixes").orElse(NONE);
		data.affixes = stored != null ? stored.clone() : NONE;
		data.blessingPercent = Math.max(0, tag.getInt("blessingPercent").orElse(0));
		data.blessingElement = tag.getString("blessingElement").orElse("");
		data.weaponElement = tag.getString("weaponElement").orElse("");
		data.allElements = tag.getBoolean("allElements").orElse(false);
		data.attributesApplied = tag.getBoolean("attributesApplied").orElse(false);
		return data;
	}

	public void save(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> {
			CompoundTag tag = new CompoundTag();
			tag.putInt("level", Math.max(1, level));
			tag.putString("quality", quality.key);
			tag.putIntArray("affixes", affixes);
			tag.putInt("blessingPercent", Math.max(0, blessingPercent));
			tag.putString("blessingElement", blessingElement != null ? blessingElement : "");
			tag.putString("weaponElement", weaponElement != null ? weaponElement : "");
			tag.putBoolean("allElements", allElements);
			tag.putBoolean("attributesApplied", attributesApplied);
			root.put(TAG, tag);
		});
	}
}
