package com.zeroday.aozhe.registry;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.item.ArcaneBoltItem;
import com.zeroday.aozhe.item.SkillBookItem;
import com.zeroday.aozhe.item.AozheBottleItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemUseAnimation;
import java.util.List;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

public final class AozheItems {
	public static final Item AETHER_STONE = register("aether_stone", new Item(
			new Item.Properties().setId(itemKey("aether_stone")).stacksTo(64)));

	public static final Item MYSTIC_STONE = register("mystic_stone", new Item(
			new Item.Properties().setId(itemKey("mystic_stone")).stacksTo(64)));

	public static final Item ARCANE_BOLT = register("arcane_bolt", new ArcaneBoltItem(
			new Item.Properties().setId(itemKey("arcane_bolt")).stacksTo(16)));
	public static final Item MANA_BOTTLE = register("mana_bottle", new AozheBottleItem(
			new Item.Properties().setId(itemKey("mana_bottle")).stacksTo(16), true));
	public static final Item EXP_BOTTLE = register("exp_bottle", new AozheBottleItem(
			new Item.Properties().setId(itemKey("exp_bottle")).stacksTo(16), false));
	public static final Item MANA_BOTTLE_BASIC = register("mana_bottle_basic", new com.zeroday.aozhe.item.ManaBottleItem(
			new Item.Properties().setId(itemKey("mana_bottle_basic")).stacksTo(16), 100, "mana_bottle.basic"));
	public static final Item MANA_BOTTLE_MEDIUM = register("mana_bottle_medium", new com.zeroday.aozhe.item.ManaBottleItem(
			new Item.Properties().setId(itemKey("mana_bottle_medium")).stacksTo(16), 500, "mana_bottle.medium"));
	public static final Item MANA_BOTTLE_ADVANCED = register("mana_bottle_advanced", new com.zeroday.aozhe.item.ManaBottleItem(
			new Item.Properties().setId(itemKey("mana_bottle_advanced")).stacksTo(16), 1000, "mana_bottle.advanced"));

	public static final Item ALTAR_CORE = register("altar_core", new BlockItem(AozheBlocks.ALTAR_CORE,
			new Item.Properties().setId(itemKey("altar_core")).useBlockDescriptionPrefix()));

	public static final Item AETHER_ORE = register("aether_ore", new BlockItem(AozheBlocks.AETHER_ORE,
			new Item.Properties().setId(itemKey("aether_ore")).useBlockDescriptionPrefix()));

	public static final Item DEEPSLATE_AETHER_ORE = register("deepslate_aether_ore", new BlockItem(AozheBlocks.DEEPSLATE_AETHER_ORE,
			new Item.Properties().setId(itemKey("deepslate_aether_ore")).useBlockDescriptionPrefix()));

	public static final Item FRACTURE_STONE = register("fracture_stone", new Item(
			new Item.Properties().setId(itemKey("fracture_stone")).stacksTo(64)));

	public static final Item FRACTURE_ORE = register("fracture_ore", new BlockItem(AozheBlocks.FRACTURE_ORE,
			new Item.Properties().setId(itemKey("fracture_ore")).useBlockDescriptionPrefix()));

	public static final Item FOCUS_TABLE = register("focus_table", new BlockItem(AozheBlocks.FOCUS_TABLE,
			new Item.Properties().setId(itemKey("focus_table")).useBlockDescriptionPrefix()));

	public static final Item DEEPSLATE_FRACTURE_ORE = register("deepslate_fracture_ore", new BlockItem(AozheBlocks.DEEPSLATE_FRACTURE_ORE,
			new Item.Properties().setId(itemKey("deepslate_fracture_ore")).useBlockDescriptionPrefix()));

	public static final Item AETHER_BLOCK = register("aether_block", new BlockItem(AozheBlocks.AETHER_BLOCK,
			new Item.Properties().setId(itemKey("aether_block")).useBlockDescriptionPrefix()));

	public static final Item FRACTURE_BLOCK = register("fracture_block", new BlockItem(AozheBlocks.FRACTURE_BLOCK,
			new Item.Properties().setId(itemKey("fracture_block")).useBlockDescriptionPrefix()));

	public static final Item MYSTIC_BLOCK = register("mystic_block", new BlockItem(AozheBlocks.MYSTIC_BLOCK,
			new Item.Properties().setId(itemKey("mystic_block")).useBlockDescriptionPrefix()));

	public static final Item ARCANUM_TABLE = register("arcanum_table", new BlockItem(AozheBlocks.ARCANUM_TABLE,
			new Item.Properties().setId(itemKey("arcanum_table")).useBlockDescriptionPrefix()));

	public static final Item SKILL_BOOK = register("skill_book", new SkillBookItem(
			new Item.Properties().setId(itemKey("skill_book")).stacksTo(64)));

	/** 极冰核心：冰魔 90% 掉落，冰系技能书升级必需品。 */
	public static final Item EXTREME_ICE_CORE = register("extreme_ice_core", new Item(
			new Item.Properties().setId(itemKey("extreme_ice_core")).stacksTo(64)));

	/** 奥法师工会徽章：使用后创建 40×40 工会领地与公会控制中心。 */
	public static final Item GUILD_EMBLEM = register("guild_emblem", new com.zeroday.aozhe.item.GuildEmblemItem(
			new Item.Properties().setId(itemKey("guild_emblem")).stacksTo(16)));

	/** 公会级心：扩展领地消耗材料（每次 ×1：领地 +20 格、保护罩 +2000 万、核心 +1000 万）。 */
	public static final Item GUILD_HEART = register("guild_heart", new Item(
			new Item.Properties().setId(itemKey("guild_heart")).stacksTo(64)));

	/** 公会勋章：记录所属公会，仅该公会成员可用；右键打开传送界面。 */
	public static final Item GUILD_MEDAL = register("guild_medal", new com.zeroday.aozhe.item.GuildMedalItem(
			new Item.Properties().setId(itemKey("guild_medal")).stacksTo(1)));

	/** 奥者指南：右键打开模组介绍界面（玩法入门、设施、公会、掉落概率）。 */
	public static final Item GUIDE_BOOK = register("guide_book", new com.zeroday.aozhe.item.GuideBookItem(
			new Item.Properties().setId(itemKey("guide_book")).stacksTo(16)));

	/** 奥法法杖修复器（方块物品）：放置后右键打开修复界面，消耗秘石恢复放入法杖的耐久（每颗秘石 +50 耐久）。 */
	public static final Item WAND_REPAIRER = register("wand_repairer", new BlockItem(AozheBlocks.WAND_REPAIRER,
			new Item.Properties().setId(itemKey("wand_repairer")).useBlockDescriptionPrefix()));

	/** 近战武器升级台（方块物品）。 */
	public static final Item MELEE_UPGRADE_TABLE = register("melee_upgrade_table", new BlockItem(AozheBlocks.MELEE_UPGRADE_TABLE,
			new Item.Properties().setId(itemKey("melee_upgrade_table")).useBlockDescriptionPrefix()));

	/** 法力凝聚器方块物品。 */
	public static final Item MANA_CONDENSER = register("mana_condenser", new BlockItem(AozheBlocks.MANA_CONDENSER,
			new Item.Properties().setId(itemKey("mana_condenser")).useBlockDescriptionPrefix()));

	/** 自然核心：升级自然系技能的必需品（如自然爆及既有自然元素法术）。 */
	public static final Item NATURE_CORE = register("nature_core", new Item(
			new Item.Properties().setId(itemKey("nature_core")).stacksTo(64)));

	/** 自然之剑：自然元素伤害 6 点、耐久 870，每次攻击 0.05% 概率恢复自身 10% 生命值。 */
	public static final Item NATURE_SWORD = register("nature_sword",
			new com.zeroday.aozhe.item.NatureSwordItem(
					com.zeroday.aozhe.item.NatureSwordItem.createProperties(itemKey("nature_sword"))));

	/** 绿芒套装：头盔（护甲 1、耐久 940、自然祝福 +5 个百分点）。 */
	public static final Item GREEN_RADIANCE_HELMET = register("green_radiance_helmet",
			createGreenArmor("green_radiance_helmet", EquipmentSlot.HEAD, EquipmentSlotGroup.HEAD, 940, 1, 5));
	/** 绿芒胸甲（护甲 1、耐久 1200、自然祝福 +6 个百分点）。 */
	public static final Item GREEN_RADIANCE_CHESTPLATE = register("green_radiance_chestplate",
			createGreenArmor("green_radiance_chestplate", EquipmentSlot.CHEST, EquipmentSlotGroup.CHEST, 1200, 1, 6));
	/** 绿芒护腿（护甲 1、耐久 955、自然祝福 +2 个百分点）。 */
	public static final Item GREEN_RADIANCE_LEGGINGS = register("green_radiance_leggings",
			createGreenArmor("green_radiance_leggings", EquipmentSlot.LEGS, EquipmentSlotGroup.LEGS, 955, 1, 2));
	/** 绿芒靴子（护甲 1、耐久 850、自然祝福 +2 个百分点）。 */
	public static final Item GREEN_RADIANCE_BOOTS = register("green_radiance_boots",
			createGreenArmor("green_radiance_boots", EquipmentSlot.FEET, EquipmentSlotGroup.FEET, 850, 1, 2));

	/** 生巨牛肉：恢复 3 点饱食度，生吃获得 5 秒反胃。 */
	public static final Item RAW_GIANT_BEEF = register("raw_giant_beef", createGiantBeef("raw_giant_beef",
			"tooltip.aozhe.raw_giant_beef", 3, 0.1F, List.of(new MobEffectInstance(MobEffects.NAUSEA, 100, 0))));

	/** 熟巨牛肉排：恢复 20 点饱食度，获得力量 III 2 分钟。 */
	public static final Item COOKED_GIANT_BEEF = register("cooked_giant_beef", createGiantBeef("cooked_giant_beef",
			"tooltip.aozhe.cooked_giant_beef", 20, 1.0F, List.of(new MobEffectInstance(MobEffects.STRENGTH, 2400, 2))));

	/** 巨牛之剑：攻击力 8、无元素、耐久 500，命中概率翻倍伤害与触发力量 III。 */
	public static final Item GIANT_BULL_SWORD = register("giant_bull_sword",
			new com.zeroday.aozhe.item.GiantBullSwordItem(
					com.zeroday.aozhe.item.GiantBullSwordItem.createProperties(itemKey("giant_bull_sword"))));

	private AozheItems() {
	}

	private static Item createGreenArmor(String name, EquipmentSlot slot, EquipmentSlotGroup group, int durability, int armor, int blessingBonus) {
		ResourceKey<Item> key = itemKey(name);
		ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, AozheMod.id("green_radiance"));
		ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
				.add(Attributes.ARMOR, new AttributeModifier(AozheMod.id(name + "_armor"), armor, AttributeModifier.Operation.ADD_VALUE), group)
				.build();
		Item.Properties props = new Item.Properties().setId(key).stacksTo(1).durability(durability)
				.component(DataComponents.EQUIPPABLE, Equippable.builder(slot)
						.setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER)
						.setAsset(asset)
						.setDamageOnHurt(true)
						.build())
				.attributes(modifiers);
		return new com.zeroday.aozhe.item.GreenRadianceArmorItem(props, blessingBonus);
	}

	private static Item createGiantBeef(String name, String tooltipKey, int nutrition, float saturationModifier, List<MobEffectInstance> effects) {
		ResourceKey<Item> key = itemKey(name);
		FoodProperties food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturationModifier).build();
		Consumable.Builder consumable = Consumable.builder()
				.consumeSeconds(1.6F)
				.animation(ItemUseAnimation.EAT)
				.sound(SoundEvents.GENERIC_EAT);
		for (MobEffectInstance effect : effects) {
			consumable.onConsume(new ApplyStatusEffectsConsumeEffect(effect));
		}
		Item.Properties props = new Item.Properties().setId(key).stacksTo(64).food(food, consumable.build());
		return new com.zeroday.aozhe.item.GiantBeefItem(props, tooltipKey);
	}

	public static void init() {
	}

	private static ResourceKey<Item> itemKey(String name) {
		return ResourceKey.create(Registries.ITEM, AozheMod.id(name));
	}

	private static Item register(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, itemKey(name), item);
	}
}
