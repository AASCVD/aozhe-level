package com.zeroday.aozhe.armor;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 装备（盔甲）品质/等级/词条系统：品质+等级+32条防御向词条，数值受上限约束，避免超模。 */
public final class ArmorQualitySystem {
	public static final String TAG = "aozhe_armor";
	/** 无等级上限；成长递减并渐近：护甲最多 +6、韧性最多 +1.2（每件）。 */
	public static final double ARMOR_GROWTH_MAX = 0.6;
	public static final double TOUGHNESS_GROWTH_MAX = 0.2;
	public static final double LEVEL_GROWTH_RATE = 0.03;
	public static final Identifier ARMOR_MOD_ID = AozheMod.id("armor_quality_armor");
	public static final Identifier TOUGHNESS_MOD_ID = AozheMod.id("armor_quality_toughness");
	public static final Identifier HEALTH_MOD_ID = AozheMod.id("armor_quality_health");
	public static final Identifier KNOCKBACK_MOD_ID = AozheMod.id("armor_quality_knockback");
	public static final Identifier SPEED_MOD_ID = AozheMod.id("armor_quality_speed");
	private static final int[] NONE = new int[0];
	private static final Map<UUID, Map<String, Long>> SPECIAL_COOLDOWNS = new HashMap<>();

	private ArmorQualitySystem() {
	}

	public enum ArmorQuality {
		COMMON("common", 75.4478, 0.0, 0.0, 0, 0, 0, 0.0),
		UNCOMMON("uncommon", 15.0, 3.0, 0.1, 1, 2, 400, 2.0),
		SUPERIOR("superior", 5.0, 6.0, 0.2, 1, 3, 800, 4.0),
		RARE("rare", 3.0, 9.0, 0.3, 2, 4, 1200, 6.0),
		EPIC("epic", 1.5, 12.0, 0.5, 2, 5, 1600, 8.0),
		LEGENDARY("legendary", 0.05, 15.0, 0.8, 3, 6, 2000, 11.0),
		MYTHIC("mythic", 0.002, 18.0, 1.2, 3, 7, 2400, 14.0),
		RELIC("relic", 0.0002, 20.0, 1.6, 4, 8, 2800, 18.0);

		public final String key;
		public final double weight;
		public final double armorPercent;
		public final double toughnessFlat;
		public final int minAffix;
		public final int maxAffix;
		public final int durabilityBonus;
		/** 高品质额外减伤百分比（每件，乘在护甲公式之后）。 */
		public final double damageReductionPercent;

		ArmorQuality(String key, double weight, double armorPercent, double toughnessFlat, int minAffix, int maxAffix, int durabilityBonus, double damageReductionPercent) {
			this.key = key;
			this.weight = weight;
			this.armorPercent = armorPercent;
			this.toughnessFlat = toughnessFlat;
			this.minAffix = minAffix;
			this.maxAffix = maxAffix;
			this.durabilityBonus = durabilityBonus;
			this.damageReductionPercent = damageReductionPercent;
		}

		public String translationKey() {
			return "quality.aozhe." + key;
		}

		public static ArmorQuality byKey(String key) {
			for (ArmorQuality q : values()) {
				if (q.key.equalsIgnoreCase(key)) {
					return q;
				}
			}
			return COMMON;
		}
	}

	/** 32条防御词条：7族，数值按阶递增，同类多阶只取最高阶。 */
	public record Affix(int id, String key, String family, int tier, double value) {
	}

	public static final String[] FAMILIES = {"armor", "toughness", "health", "knockback", "movespeed", "element_resist", "thorns"};
	private static final double[] FAMILY_RATE = {0.1, 0.06, 0.2, 0.015, 0.0025, 0.25, 0.125};
	/** 单件装备单族上限。 */
	public static final double[] FAMILY_CAP = {0.5, 0.3, 1.0, 0.075, 0.01, 1.0, 0.5};
	private static final int[] FAMILY_TIERS = {5, 5, 5, 5, 4, 4, 4};
	public static final List<Affix> AFFIXES;
	public static final int AFFIX_COUNT;
	public static final int STAT_AFFIX_COUNT = 32;

	/** 特殊“特殊属性”：元素反击/小技能，带概率与独立冷却，同类多件只触发一次。 */
	public record SpecialDef(String key, String effect, double chance, int cooldownTicks, double amount, int durationTicks) {
	}

	public static final List<SpecialDef> SPECIALS = List.of(
			new SpecialDef("sp_flame_retort", "damage_fire", 0.20, 120, 2.0, 0),
			new SpecialDef("sp_frost_armor", "slow", 0.25, 160, 1.0, 30),
			new SpecialDef("sp_thunder_retort", "damage_lightning_knock", 0.15, 100, 1.0, 0),
			new SpecialDef("sp_toxic_cloud", "poison", 0.15, 160, 0.0, 60),
			new SpecialDef("sp_shadow_veil", "self_speed", 0.20, 240, 0.0, 30),
			new SpecialDef("sp_holy_aegis", "self_absorption", 0.20, 300, 0.0, 60),
			new SpecialDef("sp_nature_mend", "self_heal", 0.12, 120, 1.0, 0),
			new SpecialDef("sp_water_veil", "self_clear_fire", 0.20, 100, 0.0, 0),
			new SpecialDef("sp_earth_roots", "slow_strong", 0.15, 200, 2.0, 40),
			new SpecialDef("sp_wind_step", "self_jump", 0.20, 240, 0.0, 60),
			new SpecialDef("sp_metal_thorns", "damage_metal", 0.25, 80, 1.0, 0),
			new SpecialDef("sp_death_mark", "wither", 0.12, 200, 0.0, 40),
			new SpecialDef("sp_corruption_rot", "weakness", 0.15, 200, 0.0, 60),
			new SpecialDef("sp_light_cleanse", "self_cleanse", 0.15, 300, 0.0, 0),
			new SpecialDef("sp_hell_ember", "ignite", 0.20, 160, 0.0, 40),
			new SpecialDef("sp_heaven_grace", "self_regen_lowhp", 0.10, 400, 0.0, 60),
			new SpecialDef("sp_heavy_plate", "passive_heavy_plate", 1.0, 0, 3.0, 0),
			new SpecialDef("sp_iron_curse", "passive_iron_curse", 1.0, 0, 5.0, 0),
			new SpecialDef("sp_titan_heart", "passive_titan_heart", 1.0, 0, 8.0, 0),
			new SpecialDef("sp_glass_cannon", "passive_glass_cannon", 1.0, 0, 4.0, 0),
			new SpecialDef("sp_berserk_fury", "passive_berserk_fury", 1.0, 0, 6.0, 0),
			new SpecialDef("sp_swift_fragile", "passive_swift_fragile", 1.0, 0, 8.0, 0),
			new SpecialDef("sp_vampire_pact", "passive_vampire_pact", 1.0, 0, 6.0, 0),
			new SpecialDef("sp_reckless_blaze", "passive_reckless_blaze", 1.0, 0, 5.0, 0)
	);

	static {
		List<Affix> list = new ArrayList<>();
		int id = 1;
		for (int f = 0; f < FAMILIES.length; f++) {
			for (int t = 1; t <= FAMILY_TIERS[f]; t++) {
				String key = "aa_" + FAMILIES[f] + "_" + t;
				list.add(new Affix(id++, key, FAMILIES[f], t, FAMILY_RATE[f] * t));
			}
		}
		for (int i = 0; i < SPECIALS.size(); i++) {
			SpecialDef sp = SPECIALS.get(i);
			list.add(new Affix(id++, sp.key(), "special", i + 1, sp.amount()));
		}
		AFFIXES = List.copyOf(list);
		AFFIX_COUNT = AFFIXES.size();
	}

	public static Affix affixById(int id) {
		return id >= 1 && id <= AFFIXES.size() ? AFFIXES.get(id - 1) : null;
	}

	public static final class Data {
		public ArmorQuality quality = ArmorQuality.COMMON;
		public int level = 1;
		public int[] affixes = NONE;

		public Data copy() {
			Data d = new Data();
			d.quality = quality;
			d.level = level;
			d.affixes = affixes.clone();
			return d;
		}
	}

	public static boolean isArmor(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		if (com.zeroday.aozhe.api.AozheWeaponApi.isRegisteredArmorType(stack)) {
			return true;
		}
		Equippable eq = stack.get(DataComponents.EQUIPPABLE);
		return eq != null && (eq.slot() == EquipmentSlot.HEAD || eq.slot() == EquipmentSlot.CHEST
				|| eq.slot() == EquipmentSlot.LEGS || eq.slot() == EquipmentSlot.FEET);
	}

	public static boolean isInitialized(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		return custom != null && custom.copyTag().contains(TAG);
	}

	public static Data get(ItemStack stack) {
		Data data = new Data();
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
		data.quality = ArmorQuality.byKey(tag.getString("quality").orElse("common"));
		int[] stored = tag.getIntArray("affixes").orElse(NONE);
		data.affixes = stored != null ? stored.clone() : NONE;
		return data;
	}

	public static void save(ItemStack stack, Data data) {
		if (stack == null || stack.isEmpty() || data == null) {
			return;
		}
		CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> {
			CompoundTag tag = new CompoundTag();
			tag.putInt("level", Math.max(1, data.level));
			tag.putString("quality", data.quality.key);
			tag.putIntArray("affixes", data.affixes);
			root.put(TAG, tag);
		});
	}

	public static ArmorQuality rollQuality(RandomSource random) {
		double roll = random.nextDouble() * 100.0;
		double cumulative = 0.0;
		for (ArmorQuality q : ArmorQuality.values()) {
			cumulative += q.weight;
			if (roll < cumulative) {
				return q;
			}
		}
		return ArmorQuality.RELIC;
	}

	public static Data roll(RandomSource random, int sourceLevel) {
		Data data = new Data();
		data.quality = rollQuality(random);
		int sync = Math.max(1, sourceLevel - 5);
		if (data.quality.ordinal() >= 3) {
			data.level = Math.max(1, sourceLevel);
		} else {
			data.level = random.nextBoolean() ? Math.max(1, sourceLevel) : sync;
		}
		int count = data.quality.minAffix + random.nextInt(data.quality.maxAffix - data.quality.minAffix + 1);
		List<Integer> pool = new ArrayList<>();
		for (Affix a : AFFIXES) {
			pool.add(a.id());
		}
		int[] chosen = new int[Math.min(count, pool.size())];
		for (int i = 0; i < chosen.length; i++) {
			chosen[i] = pool.remove(random.nextInt(pool.size()));
		}
		data.affixes = chosen;
		return data;
	}

	public static void rollAndSave(ItemStack stack, RandomSource random, int sourceLevel) {
		if (!isArmor(stack)) {
			return;
		}
		Data data = roll(random, sourceLevel);
		save(stack, data);
		applyAttributes(stack);
		com.zeroday.aozhe.api.AozheWeaponApi.rollCustomAffixes(stack,
				com.zeroday.aozhe.api.AozheWeaponApi.AffixPool.ARMOR, data.quality.ordinal(), random);
	}

	public static void initializeCrafted(ServerPlayer player, ItemStack stack) {
		if (player == null || !isArmor(stack) || isInitialized(stack)) {
			return;
		}
		int playerLevel = Math.max(1, com.zeroday.aozhe.AozheLevelService.data(player).level);
		rollAndSave(stack, player.getRandom(), playerLevel);
	}

	public static void initializeIfMissing(ServerPlayer player, ItemStack stack) {
		if (player != null && isArmor(stack) && !isInitialized(stack)) {
			initializeCrafted(player, stack);
		}
	}

	public static double affixValue(Data data, String family) {
		if (data == null) {
			return 0.0;
		}
		double best = 0.0;
		for (int id : data.affixes) {
			Affix a = affixById(id);
			if (a != null && a.family().equals(family)) {
				best = Math.max(best, a.value());
			}
		}
		return Math.min(best, FAMILY_CAP[java.util.Arrays.asList(FAMILIES).indexOf(family)]);
	}

	public static double levelArmorBonus(int level) {
		double l = Math.max(0, level - 1);
		return ARMOR_GROWTH_MAX * (1.0 - 1.0 / (1.0 + LEVEL_GROWTH_RATE * l));
	}

	public static double levelToughnessBonus(int level) {
		double l = Math.max(0, level - 1);
		return TOUGHNESS_GROWTH_MAX * (1.0 - 1.0 / (1.0 + LEVEL_GROWTH_RATE * l));
	}

	/** 装备等级对耐久上限的加成百分比：每级 +0.1%（Lv.1 为 +0%，Lv.N 为 +0.1%×(N-1)）。 */
	public static double levelDurabilityPercent(int level) {
		return Math.max(0, level - 1) * 0.1;
	}

	/** 远区生存：装备等级额外减伤渐近最多每件 +8%（Lv30约+3.68%）。 */
	public static double levelDamageReductionPercent(int level) {
		double l = Math.max(0, level - 1);
		return 8.0 * (1.0 - 1.0 / (1.0 + 0.03 * l));
	}

	/** 单件装备提供的额外减伤百分比 = 品质减伤 + 等级减伤。 */
	public static double pieceDamageReductionPercent(ArmorQuality quality, int level) {
		return (quality != null ? quality.damageReductionPercent : 0.0) + levelDamageReductionPercent(level);
	}

	public static final double DAMAGE_REDUCTION_CAP_PERCENT = 50.0;

	/** 四件已穿戴盔甲的额外乘算减伤（上限50%），在 LivingEntity.hurtServer 入口乘到护甲公式之后。 */
	public static double damageReductionFraction(Player player) {
		if (player == null) {
			return 0.0;
		}
		double sum = 0.0;
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack stack = player.getItemBySlot(slot);
			if (isArmor(stack) && isInitialized(stack)) {
				Data data = get(stack);
				sum += pieceDamageReductionPercent(data.quality, data.level);
			}
		}
		return Math.min(DAMAGE_REDUCTION_CAP_PERCENT, sum) / 100.0;
	}

	/** 最终耐久上限 = (物品基础耐久 + 品质附加耐久) × (1 + 等级百分比/100)，四舍五入。 */
	public static int maxDurability(ItemStack stack, Data data) {
		if (stack == null || stack.isEmpty() || data == null) {
			return 0;
		}
		int base = new ItemStack(stack.getItem()).getMaxDamage();
		if (base <= 0) {
			return 0;
		}
		double value = (base + data.quality.durabilityBonus) * (1.0 + levelDurabilityPercent(data.level) / 100.0);
		return Math.max(1, (int) Math.round(value));
	}

	/** 把品质/等级耐久应用到 ItemStack 的 MAX_DAMAGE 组件；返回是否发生变化。 */
	public static boolean applyDurability(ItemStack stack) {
		if (stack == null || stack.isEmpty() || !isArmor(stack) || !isInitialized(stack)) {
			return false;
		}
		Data data = get(stack);
		int target = maxDurability(stack, data);
		if (target <= 0) {
			return false;
		}
		Integer current = stack.get(DataComponents.MAX_DAMAGE);
		if (current != null && current == target) {
			return false;
		}
		stack.set(DataComponents.MAX_DAMAGE, target);
		if (stack.getDamageValue() > target) {
			stack.setDamageValue(target);
		}
		return true;
	}

	private static EquipmentSlotGroup groupOf(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> EquipmentSlotGroup.HEAD;
			case CHEST -> EquipmentSlotGroup.CHEST;
			case LEGS -> EquipmentSlotGroup.LEGS;
			case FEET -> EquipmentSlotGroup.FEET;
			default -> null;
		};
	}

	private static String slotKey(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> "head";
			case CHEST -> "chest";
			case LEGS -> "legs";
			case FEET -> "feet";
			default -> "other";
		};
	}

	/** 每个部位使用独立修饰符ID，否则四件同ID会在玩家属性表里互相覆盖，脱下一件会导致整套加成被移除。 */
	private static Identifier slotModId(String base, EquipmentSlot slot) {
		return AozheMod.id(base + "_" + slotKey(slot));
	}

	public static void applyAttributes(ItemStack stack) {
		if (!isArmor(stack)) {
			return;
		}
		Equippable eq = stack.get(DataComponents.EQUIPPABLE);
		EquipmentSlot slot = eq != null ? eq.slot() : null;
		EquipmentSlotGroup group = slot != null ? groupOf(slot) : null;
		if (slot == null || group == null) {
			return;
		}
		ItemAttributeModifiers base = new ItemStack(stack.getItem()).get(DataComponents.ATTRIBUTE_MODIFIERS);
		if (base == null) {
			return;
		}
		Data data = get(stack);
		double baseArmor = base.compute(Attributes.ARMOR, 0.0, slot);
		double baseTough = base.compute(Attributes.ARMOR_TOUGHNESS, 0.0, slot);
		double affArmor = affixValue(data, "armor");
		double affTough = affixValue(data, "toughness");
		// 品质只乘基础护甲；等级/词条为小额加值，防止四件套超过原版 ARMOR 上限30被截断浪费
		double finalArmor = baseArmor * (1.0 + data.quality.armorPercent / 100.0) + levelArmorBonus(data.level) + affArmor;
		double finalTough = baseTough + data.quality.toughnessFlat + levelToughnessBonus(data.level) + affTough;
		// 高风险大数值词条：正面与负面属性同时生效
		double tradeArmor = 0.0;
		double tradeHealth = 0.0;
		double tradeSpeed = 0.0;
		double tradeAttack = 0.0;
		double tradeAttackSpeed = 0.0;
		for (int aid : data.affixes) {
			Affix ta = affixById(aid);
			if (ta == null || !"special".equals(ta.family()) || ta.tier() < 1 || ta.tier() > SPECIALS.size()) {
				continue;
			}
			switch (SPECIALS.get(ta.tier() - 1).effect()) {
				case "passive_heavy_plate" -> { tradeArmor += 3.0; tradeSpeed -= 0.06; }
				case "passive_iron_curse" -> { tradeArmor += 5.0; tradeSpeed -= 0.10; }
				case "passive_titan_heart" -> { tradeHealth += 8.0; tradeSpeed -= 0.04; }
				case "passive_glass_cannon" -> { tradeAttack += 4.0; tradeHealth -= 4.0; tradeArmor -= 1.0; }
				case "passive_berserk_fury" -> { tradeAttackSpeed += 0.06; tradeArmor -= 2.0; }
				case "passive_swift_fragile" -> { tradeSpeed += 0.08; tradeHealth -= 4.0; }
				case "passive_vampire_pact" -> { tradeHealth += 6.0; tradeArmor -= 2.0; }
				case "passive_reckless_blaze" -> { tradeAttack += 5.0; tradeArmor -= 3.0; }
				default -> { }
			}
		}
		finalArmor = Math.max(0.0, finalArmor + tradeArmor);
		List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();
		for (ItemAttributeModifiers.Entry e : base.modifiers()) {
			boolean sameSlot = e.slot() == group;
			boolean replaceAttr = sameSlot && (e.attribute().value() == Attributes.ARMOR.value()
					|| e.attribute().value() == Attributes.ARMOR_TOUGHNESS.value());
			if (!replaceAttr) {
				entries.add(e);
			}
		}
		entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR,
				new AttributeModifier(slotModId("armor_quality_armor", slot), finalArmor, AttributeModifier.Operation.ADD_VALUE), group));
		if (finalTough > 0.0) {
			entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR_TOUGHNESS,
					new AttributeModifier(slotModId("armor_quality_toughness", slot), finalTough, AttributeModifier.Operation.ADD_VALUE), group));
		}
		double health = affixValue(data, "health") + tradeHealth;
		if (health != 0.0) {
			entries.add(new ItemAttributeModifiers.Entry(Attributes.MAX_HEALTH,
					new AttributeModifier(slotModId("armor_quality_health", slot), health, AttributeModifier.Operation.ADD_VALUE), group));
		}
		double kb = affixValue(data, "knockback");
		if (kb > 0.0) {
			entries.add(new ItemAttributeModifiers.Entry(Attributes.KNOCKBACK_RESISTANCE,
					new AttributeModifier(slotModId("armor_quality_knockback", slot), kb, AttributeModifier.Operation.ADD_VALUE), group));
		}
		double speed = affixValue(data, "movespeed") + tradeSpeed;
		if (speed != 0.0) {
			entries.add(new ItemAttributeModifiers.Entry(Attributes.MOVEMENT_SPEED,
					new AttributeModifier(slotModId("armor_quality_speed", slot), speed, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), group));
		}
		if (tradeAttack != 0.0) {
			entries.add(new ItemAttributeModifiers.Entry(Attributes.ATTACK_DAMAGE,
					new AttributeModifier(slotModId("armor_quality_attack", slot), tradeAttack, AttributeModifier.Operation.ADD_VALUE), group));
		}
		if (tradeAttackSpeed != 0.0) {
			entries.add(new ItemAttributeModifiers.Entry(Attributes.ATTACK_SPEED,
					new AttributeModifier(slotModId("armor_quality_attack_speed", slot), tradeAttackSpeed, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), group));
		}
		ItemAttributeModifiers built = new ItemAttributeModifiers(entries);
		if (!built.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS))) {
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, built);
		}
		applyDurability(stack);
		com.zeroday.aozhe.item.QualityGlint.refresh(stack);
	}

	public static double elementalResistFraction(Player player) {
		if (player == null) {
			return 0.0;
		}
		double sum = 0.0;
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack stack = player.getItemBySlot(slot);
			if (isArmor(stack) && isInitialized(stack)) {
				sum += affixValue(get(stack), "element_resist");
			}
		}
		return Math.min(10.0, sum) / 100.0;
	}

	public static float thornsDamage(Player player) {
		if (player == null) {
			return 0.0F;
		}
		double sum = 0.0;
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack stack = player.getItemBySlot(slot);
			if (isArmor(stack) && isInitialized(stack)) {
				sum += affixValue(get(stack), "thorns");
			}
		}
		return (float) Math.min(4.0, sum);
	}

	public static void onPlayerHurt(ServerPlayer victim, DamageSource source) {
		if (victim == null || source == null) {
			return;
		}
		if (!(victim.level() instanceof ServerLevel level)) {
			return;
		}
		LivingEntity attacker = source.getEntity() instanceof LivingEntity le && le != victim && le.isAlive() ? le : null;
		long now = level.getGameTime();
		RandomSource random = victim.getRandom();
		// 特殊属性：元素反击/小技能；同一词条穿多件只触发一次，按玩家独立冷却
		for (int id : collectAffixIds(victim)) {
			Affix a = affixById(id);
			if (a == null || !"special".equals(a.family()) || a.tier() < 1 || a.tier() > SPECIALS.size()) {
				continue;
			}
			SpecialDef sp = SPECIALS.get(a.tier() - 1);
			if (sp.effect().startsWith("passive_")) {
				continue; // 大数值负面词条作为常驻装备属性生效，不需要受击触发
			}
			if (sp.effect().startsWith("self_") || sp.effect().equals("self_clear_fire") || sp.effect().equals("self_cleanse")) {
				// 自身类允许无攻击者（如环境伤害）触发，但必须有本次实际受伤
			} else if (attacker == null) {
				continue;
			}
			if (random.nextDouble() >= sp.chance() || !specialReady(victim, sp.key(), now)) {
				continue;
			}
			if ("self_regen_lowhp".equals(sp.effect())
					&& !(victim.getMaxHealth() > 0.0F && victim.getHealth() / victim.getMaxHealth() < 0.30F)) {
				continue;
			}
			if (!applySpecial(victim, attacker, level, sp)) {
				continue;
			}
			specialStart(victim, sp.key(), now, sp.cooldownTicks());
		}
		if (attacker == null || attacker instanceof Player) {
			return;
		}
		float dmg = thornsDamage(victim);
		if (dmg <= 0.0F) {
			return;
		}
		int saved = attacker.damageCooldownTime;
		attacker.damageCooldownTime = 0;
		boolean hurt = attacker.hurtServer(level, level.damageSources().indirectMagic(victim, victim), dmg);
		if (!hurt) {
			attacker.damageCooldownTime = saved;
		}
	}

	private static List<Integer> collectAffixIds(Player player) {
		List<Integer> ids = new ArrayList<>();
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack stack = player.getItemBySlot(slot);
			if (isArmor(stack) && isInitialized(stack)) {
				for (int id : get(stack).affixes) {
					if (!ids.contains(id)) {
						ids.add(id);
					}
				}
			}
		}
		return ids;
	}

	private static boolean specialReady(ServerPlayer player, String key, long now) {
		Map<String, Long> cd = SPECIAL_COOLDOWNS.get(player.getUUID());
		return cd == null || now >= cd.getOrDefault(key, Long.MIN_VALUE);
	}

	private static void specialStart(ServerPlayer player, String key, long now, int ticks) {
		SPECIAL_COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).put(key, now + ticks);
	}

	public static void onPlayerLeave(UUID playerId) {
		SPECIAL_COOLDOWNS.remove(playerId);
	}

	private static boolean applySpecial(ServerPlayer victim, LivingEntity attacker, ServerLevel level, SpecialDef sp) {
		return switch (sp.effect()) {
			case "damage_fire" -> hurtAttacker(victim, attacker, level, sp.amount());
			case "damage_lightning_knock" -> {
				boolean hit = hurtAttacker(victim, attacker, level, sp.amount());
				if (hit) {
					Vec3 push = attacker.position().subtract(victim.position());
					if (push.lengthSqr() > 1.0E-6) {
						push = push.normalize();
						attacker.addDeltaMovement(new Vec3(push.x * 0.25, 0.08, push.z * 0.25));
					}
				}
				yield hit;
			}
			case "damage_metal" -> hurtAttacker(victim, attacker, level, sp.amount());
			case "slow" -> {
				attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, sp.durationTicks(), 0));
				yield true;
			}
			case "slow_strong" -> {
				attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, sp.durationTicks(), 1));
				yield true;
			}
			case "poison" -> {
				attacker.addEffect(new MobEffectInstance(MobEffects.POISON, sp.durationTicks(), 0));
				yield true;
			}
			case "wither" -> {
				attacker.addEffect(new MobEffectInstance(MobEffects.WITHER, sp.durationTicks(), 0));
				yield true;
			}
			case "weakness" -> {
				attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, sp.durationTicks(), 0));
				yield true;
			}
			case "ignite" -> {
				attacker.igniteForTicks(sp.durationTicks());
				yield true;
			}
			case "self_speed" -> {
				victim.addEffect(new MobEffectInstance(MobEffects.SPEED, sp.durationTicks(), 0));
				yield true;
			}
			case "self_jump" -> {
				victim.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, sp.durationTicks(), 0));
				yield true;
			}
			case "self_absorption" -> {
				victim.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, sp.durationTicks(), 0));
				yield true;
			}
			case "self_regen_lowhp" -> {
				victim.addEffect(new MobEffectInstance(MobEffects.REGENERATION, sp.durationTicks(), 0));
				yield true;
			}
			case "self_heal" -> {
				victim.heal((float) sp.amount());
				yield true;
			}
			case "self_clear_fire" -> {
				boolean burning = victim.isOnFire() || victim.getRemainingFireTicks() > 0;
				victim.clearFire();
				yield burning;
			}
			case "self_cleanse" -> {
				boolean removed = false;
				for (MobEffectInstance inst : new ArrayList<>(victim.getActiveEffects())) {
					if (!inst.getEffect().value().isBeneficial()) {
						victim.removeEffect(inst.getEffect());
						removed = true;
						break;
					}
				}
				yield removed;
			}
			default -> false;
		};
	}

	private static boolean hurtAttacker(ServerPlayer victim, LivingEntity attacker, ServerLevel level, double amount) {
		int saved = attacker.damageCooldownTime;
		attacker.damageCooldownTime = 0;
		boolean hurt = attacker.hurtServer(level, level.damageSources().indirectMagic(victim, victim), (float) amount);
		if (!hurt) {
			attacker.damageCooldownTime = saved;
		}
		return hurt;
	}

	/** 测试命令专用：传奇品质、Lv.30、全部48条特殊词条（32属性+16特殊效果）的指定盔甲。 */
	public static ItemStack createTestArmor(ItemStack stack) {
		if (!isArmor(stack)) {
			return stack;
		}
		Data data = new Data();
		data.quality = ArmorQuality.RELIC;
		data.level = 30;
		int[] all = new int[AFFIXES.size()];
		for (int i = 0; i < all.length; i++) {
			all[i] = AFFIXES.get(i).id();
		}
		data.affixes = all;
		save(stack, data);
		applyAttributes(stack);
		String baseName = stack.is(net.minecraft.world.item.Items.DIAMOND_HELMET) ? "钻石头盔"
				: stack.is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE) ? "钻石胸甲"
				: stack.is(net.minecraft.world.item.Items.DIAMOND_LEGGINGS) ? "钻石护腿"
				: stack.is(net.minecraft.world.item.Items.DIAMOND_BOOTS) ? "钻石靴子"
				: stack.getHoverName().getString();
		stack.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("特殊" + baseName)
				.withStyle(net.minecraft.ChatFormatting.GOLD));
		return stack;
	}
}
