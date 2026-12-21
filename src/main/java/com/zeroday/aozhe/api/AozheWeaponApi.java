package com.zeroday.aozhe.api;

import com.zeroday.aozhe.armor.ArmorQualitySystem;
import com.zeroday.aozhe.melee.MeleeWeaponData;
import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 扩展武器/盔甲注册 API：让其他模组的物品接入奥者的等级、品质、词条与面板属性体系。
 *
 * 近战武器示例（在模组初始化阶段调用一次）：
 * <pre>{@code
 * AozheWeaponApi.registerMeleeWeapon(AozheMod.id("my_sword"),
 *         stack -> stack.is(MyModItems.MY_SWORD));
 * }</pre>
 * 注册后该物品自动适用：合成/拾取初始化品质等级词条、升级台升级、左侧词条面板、tooltip、
 * 攻击力属性写入与命中时的词条/元素伤害结算。
 *
 * 盔甲默认已涵盖所有带 EQUIPPABLE 四部位组件的物品；特殊自定义判定可用 {@link #registerArmorType}。
 */
public final class AozheWeaponApi {
	private static final Map<Identifier, Predicate<ItemStack>> MELEE_WEAPONS = new LinkedHashMap<>();
	private static final Map<Identifier, Predicate<ItemStack>> ARMOR_TYPES = new LinkedHashMap<>();
	private static final Map<Identifier, CustomSpecialAttribute> SPECIAL_ATTRIBUTES = new LinkedHashMap<>();
	private static final String CUSTOM_SPECIAL_TAG = "aozhe_custom_specials";

	private AozheWeaponApi() {
	}

	/** 注册其他模组的近战武器判定器；同一 id 重复注册会覆盖旧判定器。 */
	public static synchronized void registerMeleeWeapon(Identifier id, Predicate<ItemStack> predicate) {
		MELEE_WEAPONS.put(Objects.requireNonNull(id, "id"), Objects.requireNonNull(predicate, "predicate"));
	}

	public static synchronized void registerMeleeWeapon(Identifier id, net.minecraft.world.item.Item... items) {
		Objects.requireNonNull(items, "items");
		registerMeleeWeapon(id, stack -> {
			for (net.minecraft.world.item.Item item : items) {
				if (stack.is(item)) {
					return true;
				}
			}
			return false;
		});
	}

	public static synchronized boolean unregisterMeleeWeapon(Identifier id) {
		return MELEE_WEAPONS.remove(id) != null;
	}

	public static synchronized boolean isRegisteredMeleeWeapon(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		for (Predicate<ItemStack> predicate : MELEE_WEAPONS.values()) {
			try {
				if (predicate.test(stack)) {
					return true;
				}
			} catch (RuntimeException ignored) {
				// 单个扩展判定器异常不影响其他注册项与原版武器判定
			}
		}
		return false;
	}

	public static synchronized Set<Identifier> getRegisteredMeleeWeaponIds() {
		return Collections.unmodifiableSet(MELEE_WEAPONS.keySet());
	}

	/** 物品是否接入近战等级体系：原版/本模组武器或已注册的外部近战武器。 */
	public static boolean isMeleeWeapon(ItemStack stack) {
		return MeleeWeaponSystem.isMeleeWeapon(stack);
	}

	public static boolean isMeleeInitialized(ItemStack stack) {
		return MeleeWeaponSystem.isInitialized(stack);
	}

	public static MeleeWeaponData getMeleeData(ItemStack stack) {
		return MeleeWeaponData.get(stack);
	}

	public static MeleeWeaponData initializeMelee(ItemStack stack, RandomSource random, int sourceLevel,
			AozheElement affinity) {
		return MeleeWeaponSystem.rollAndSave(stack, random, sourceLevel, affinity);
	}

	public static MeleeWeaponData initializeMelee(ItemStack stack, RandomSource random, int sourceLevel) {
		return MeleeWeaponSystem.rollAndSave(stack, random, sourceLevel, MeleeWeaponSystem.nativeElement(stack));
	}

	/** 把当前等级/品质攻击力重新写入物品面板属性（外部模组自行修改等级/品质后调用）。 */
	public static void reapplyMeleeAttributes(ItemStack stack) {
		MeleeWeaponSystem.applyAttributes(stack);
	}

	/** 直接按玩家当前奥者等级生成该外部武器的等级/品质/词条（用于任务奖励、商店购买等场景）。 */
	public static MeleeWeaponData initializeMeleeForPlayer(ServerPlayer player, ItemStack stack) {
		int level = Math.max(1, AozheApi.getLevel(player));
		return MeleeWeaponSystem.rollAndSave(stack, player.getRandom(), level, MeleeWeaponSystem.nativeElement(stack));
	}

	/** 自定义盔甲判定器（默认所有带四部位 EQUIPPABLE 的物品已自动识别，只有非标准物品需要）。 */
	public static synchronized void registerArmorType(Identifier id, Predicate<ItemStack> predicate) {
		ARMOR_TYPES.put(Objects.requireNonNull(id, "id"), Objects.requireNonNull(predicate, "predicate"));
	}

	public static synchronized boolean unregisterArmorType(Identifier id) {
		return ARMOR_TYPES.remove(id) != null;
	}

	public static synchronized boolean isRegisteredArmorType(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		for (Predicate<ItemStack> predicate : ARMOR_TYPES.values()) {
			try {
				if (predicate.test(stack)) {
					return true;
				}
			} catch (RuntimeException ignored) {
			}
		}
		return false;
	}

	public static synchronized Set<Identifier> getRegisteredArmorTypeIds() {
		return Collections.unmodifiableSet(ARMOR_TYPES.keySet());
	}

	public static ArmorQualitySystem.Data getArmorData(ItemStack stack) {
		return ArmorQualitySystem.get(stack);
	}

	public static ArmorQualitySystem.Data initializeArmor(ItemStack stack, RandomSource random, int sourceLevel) {
		ArmorQualitySystem.rollAndSave(stack, random, sourceLevel);
		return ArmorQualitySystem.get(stack);
	}

	public static ArmorQualitySystem.Data initializeArmorForPlayer(ServerPlayer player, ItemStack stack) {
		int level = Math.max(1, AozheApi.getLevel(player));
		ArmorQualitySystem.rollAndSave(stack, player.getRandom(), level);
		return ArmorQualitySystem.get(stack);
	}

	// ===== 其他模组自定义特殊属性 =====

	public static synchronized void registerSpecialAttribute(Identifier id, CustomSpecialAttribute attribute) {
		SPECIAL_ATTRIBUTES.put(Objects.requireNonNull(id, "id"), Objects.requireNonNull(attribute, "attribute"));
	}

	public static synchronized boolean unregisterSpecialAttribute(Identifier id) {
		return SPECIAL_ATTRIBUTES.remove(id) != null;
	}

	public static synchronized CustomSpecialAttribute getSpecialAttribute(Identifier id) {
		return id == null ? null : SPECIAL_ATTRIBUTES.get(id);
	}

	public static synchronized Set<Identifier> getRegisteredSpecialAttributeIds() {
		return Collections.unmodifiableSet(SPECIAL_ATTRIBUTES.keySet());
	}

	/** 给任意 ItemStack 附加自定义特殊属性数值（存 CUSTOM_DATA 的 aozhe_custom_specials 标签）。 */
	public static void addSpecialAttribute(ItemStack stack, Identifier id, double value) {
		if (stack == null || stack.isEmpty() || id == null || !Double.isFinite(value)) {
			return;
		}
		net.minecraft.world.item.component.CustomData.update(
				net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, root -> {
					net.minecraft.nbt.CompoundTag tag = root.getCompound(CUSTOM_SPECIAL_TAG)
							.orElseGet(net.minecraft.nbt.CompoundTag::new);
					tag.putDouble(id.toString(), value);
					root.put(CUSTOM_SPECIAL_TAG, tag);
				});
	}

	public static boolean removeSpecialAttribute(ItemStack stack, Identifier id) {
		if (stack == null || stack.isEmpty() || id == null) {
			return false;
		}
		boolean[] removed = {false};
		net.minecraft.world.item.component.CustomData.update(
				net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, root -> {
					net.minecraft.nbt.CompoundTag tag = root.getCompound(CUSTOM_SPECIAL_TAG).orElse(null);
					if (tag != null && tag.contains(id.toString())) {
						tag.remove(id.toString());
						root.put(CUSTOM_SPECIAL_TAG, tag);
						removed[0] = true;
					}
				});
		return removed[0];
	}

	public static Map<Identifier, Double> getSpecialAttributes(ItemStack stack) {
		Map<Identifier, Double> out = new LinkedHashMap<>();
		if (stack == null || stack.isEmpty()) {
			return out;
		}
		net.minecraft.world.item.component.CustomData custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		if (custom == null) {
			return out;
		}
		net.minecraft.nbt.CompoundTag root = custom.copyTag();
		net.minecraft.nbt.CompoundTag tag = root.getCompound(CUSTOM_SPECIAL_TAG).orElse(null);
		if (tag == null) {
			return out;
		}
		for (String key : tag.keySet()) {
			Identifier id = Identifier.tryParse(key);
			if (id != null) {
				double value = tag.getDouble(key).orElse(0.0);
				if (Double.isFinite(value)) {
					out.put(id, value);
				}
			}
		}
		return out;
	}
}
