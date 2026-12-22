package com.zeroday.aozhe.melee;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMobLeveling;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.entity.GiantBullEntity;
import com.zeroday.aozhe.item.GiantBullSwordItem;
import com.zeroday.aozhe.item.NatureSwordItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageSource;
import com.zeroday.aozhe.element.ElementResistanceRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 近战武器系统：适用判定、品质/等级/词条/元素祝福生成，以及玩家合成与生物掉落初始化。 */
public final class MeleeWeaponSystem {
	private static final Map<UUID, Long> LAST_LEVEL_WARN = new HashMap<>();

	private MeleeWeaponSystem() {
	}

	/** 武器等级限制：武器等级高于玩家奥者等级时不能使用；玩家等级0时视作可承受Lv.1基础武器。 */
	public static boolean meetsLevelRequirement(int weaponLevel, int playerLevel) {
		return weaponLevel <= Math.max(1, playerLevel);
	}

	public static int playerAozheLevel(ServerPlayer player) {
		return AozheLevelService.data(player).level;
	}

	private static void warnLevelTooLow(ServerPlayer player, int weaponLevel, int playerLevel, long now) {
		Long last = LAST_LEVEL_WARN.get(player.getUUID());
		if (last == null || now - last >= 20) {
			LAST_LEVEL_WARN.put(player.getUUID(), now);
			player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.aozhe.melee.level_too_low",
					weaponLevel, playerLevel), true);
		}
	}

	/** 适用近战武器：原版剑/斧/重锤/三叉戟 + 巨牛之剑 + 自然之剑。 */
	public static boolean isMeleeWeapon(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		if (com.zeroday.aozhe.api.AozheWeaponApi.isRegisteredMeleeWeapon(stack)) {
			return true;
		}
		if (stack.getItem() instanceof NatureSwordItem || stack.getItem() instanceof GiantBullSwordItem) {
			return true;
		}
		return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
				|| stack.is(Items.MACE) || stack.is(Items.TRIDENT);
	}

	public static boolean isInitialized(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		return custom != null && custom.copyTag().contains(MeleeWeaponData.TAG);
	}

	public static AozheElement nativeElement(ItemStack stack) {
		return stack != null && stack.getItem() instanceof NatureSwordItem ? AozheElement.NATURE : null;
	}

	/** 按品质概率与给定等级/亲和元素生成完整武器数据，并写入 ItemStack。 */
	public static MeleeWeaponData rollAndSave(ItemStack stack, RandomSource random, int sourceLevel, AozheElement affinity) {
		MeleeWeaponData data = rollData(random, sourceLevel, affinity, canGainInnateElement(stack));
		data.save(stack);
		applyAttributes(stack);
		com.zeroday.aozhe.api.AozheWeaponApi.rollCustomAffixes(stack,
				com.zeroday.aozhe.api.AozheWeaponApi.AffixPool.MELEE, data.quality.ordinal(), random);
		return data;
	}

	/**
	 * 把等级与品质的攻击力写入原版 ATTRIBUTE_MODIFIERS（主手 ATTACK_DAMAGE 单个修饰符）：
	 * 面板“攻击伤害”= (玩家基础1 + 原版武器攻击修饰符 + 1.3×(等级-1) + 品质固定攻击) × (1+品质百分比)。
	 * 这样原版武器面板/实际命中属性一致，力量/攻速/暴击继续由原版流程计算。
	 */
	public static void applyAttributes(ItemStack stack) {
		if (!isMeleeWeapon(stack)) {
			return;
		}
		MeleeWeaponData data = MeleeWeaponData.get(stack);
		ItemAttributeModifiers base = new ItemStack(stack.getItem()).get(DataComponents.ATTRIBUTE_MODIFIERS);
		if (base == null) {
			return;
		}
		double baseModifier = base.compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
		double totalAttack = (1.0 + baseModifier + data.levelAttackBonus() + data.quality.flatAttack)
				* (1.0 + data.quality.attackPercent);
		double finalModifier = totalAttack - 1.0;
		List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();
		for (ItemAttributeModifiers.Entry entry : base.modifiers()) {
			boolean isMainhandAttack = entry.attribute().value() == Attributes.ATTACK_DAMAGE.value()
					&& entry.slot() == EquipmentSlotGroup.MAINHAND;
			if (!isMainhandAttack) {
				entries.add(entry);
			}
		}
		entries.add(new ItemAttributeModifiers.Entry(Attributes.ATTACK_DAMAGE,
				new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, finalModifier, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND));
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(entries));
		data.attributesApplied = true;
		data.save(stack);
		com.zeroday.aozhe.item.QualityGlint.refresh(stack);
	}

	public static boolean hasAppliedAttributes(ItemStack stack) {
		return stack != null && !stack.isEmpty() && MeleeWeaponData.get(stack).attributesApplied;
	}

	/** 仅非模组近战武器（原版剑/斧/重锤/三叉戟）可触发“原版元素替换”。 */
	public static boolean canGainInnateElement(ItemStack stack) {
		return isMeleeWeapon(stack) && !(stack.getItem() instanceof NatureSwordItem) && !(stack.getItem() instanceof GiantBullSwordItem);
	}

	public static boolean shouldGrantInnateElement(MeleeQuality quality, double roll) {
		return quality.elementChance > 0.0 && roll < quality.elementChance;
	}

	public static MeleeWeaponData rollData(RandomSource random, int sourceLevel, AozheElement affinity, boolean allowInnateElement) {
		int baseLevel = Math.max(1, sourceLevel);
		MeleeQuality quality = MeleeQuality.roll(random);
		int level = rollLevel(quality, baseLevel, random);
		MeleeWeaponData data = new MeleeWeaponData();
		data.level = level;
		data.quality = quality;
		int count = quality.minAffixes + (quality.maxAffixes > quality.minAffixes
				? random.nextInt(quality.maxAffixes - quality.minAffixes + 1) : 0);
		List<Integer> pool = new ArrayList<>(200);
		for (int i = 1; i <= 200; i++) {
			pool.add(i);
		}
		Collections.shuffle(pool, new java.util.Random(random.nextLong()));
		int[] picked = new int[Math.min(count, 200)];
		for (int i = 0; i < picked.length; i++) {
			picked[i] = pool.get(i);
		}
		java.util.Arrays.sort(picked);
		data.affixes = picked;
		if (allowInnateElement && shouldGrantInnateElement(quality, random.nextDouble())) {
			data.weaponElement = AozheElement.builtins().get(random.nextInt(AozheElement.builtins().size())).path();
		}
		if (quality.blessingPercent() > 0 && random.nextDouble() < quality.blessingChance) {
			data.blessingPercent = quality.blessingPercent();
			AozheElement elem = affinity != null ? affinity
					: (!data.weaponElement.isEmpty() ? AozheElement.byId(data.weaponElement)
							: AozheElement.builtins().get(random.nextInt(AozheElement.builtins().size())));
			data.blessingElement = elem != null ? elem.path() : "";
		}
		return data;
	}

	/** 高品质（稀有及以上）强制同步；其余品质在“同步”与“来源等级-5（最低1）”之间二选一。 */
	public static int rollLevel(MeleeQuality quality, int sourceLevel, RandomSource random) {
		int sync = Math.max(1, sourceLevel);
		if (quality.isHighQuality()) {
			return sync;
		}
		return random.nextBoolean() ? sync : Math.max(1, sync - 5);
	}

	/** 巨牛/自然精灵等模组生物掉落武器：品质概率判定，等级按生物等级-5或同步。 */
	public static void initializeDropWeapon(ServerLevel level, LivingEntity mob, ItemStack stack, RandomSource random) {
		int mobLevel = 1;
		if (mob instanceof Mob m) {
			Integer stored = AozheMobLeveling.getLevel(m);
			if (stored != null && stored > 0) {
				mobLevel = stored;
			}
		}
		rollAndSave(stack, random, mobLevel, nativeElement(stack));
		com.zeroday.aozhe.api.AozheEventApi.fireLootGenerate(stack, mobLevel, "mob_drop");
	}

	/** 玩家合成台取出武器：品质按掉落概率，等级跟随玩家等级-5或同步，高品质强制同步。 */
	public static void initializeCrafted(Player player, ItemStack stack) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (com.zeroday.aozhe.armor.ArmorQualitySystem.isArmor(stack)) {
			com.zeroday.aozhe.armor.ArmorQualitySystem.initializeCrafted(serverPlayer, stack);
			return;
		}
		if (!isMeleeWeapon(stack) || isInitialized(stack)) {
			return;
		}
		int playerLevel = Math.max(1, AozheLevelService.data(serverPlayer).level);
		rollAndSave(stack, serverPlayer.getRandom(), playerLevel, nativeElement(stack));
	}

	/**
	 * 原版近战命中伤害统一入口：先套用武器等级（每级+1.3，无上限）与品质（额外攻击百分比/固定攻击），
	 * 再结算条件增伤、自然之剑元素倍率、巨牛之剑翻倍概率与“元素祝福”附加元素攻击力。
	 */
	public static float modifyOutgoingDamage(ServerPlayer player, LivingEntity target, float amount, DamageSource source) {
		if (!(player.level() instanceof ServerLevel level) || target == null || target == player
				|| !(amount > 0.0F) || !Float.isFinite(amount)) {
			return amount;
		}
		ItemStack stack = player.getMainHandItem();
		if (!isMeleeWeapon(stack)) {
			return amount;
		}
		MeleeWeaponData data = MeleeWeaponData.get(stack);
		long now = level.getGameTime();
		int playerLevel = playerAozheLevel(player);
		if (!meetsLevelRequirement(data.level, playerLevel)) {
			warnLevelTooLow(player, data.level, playerLevel, now);
			return 0.0F;
		}
		// 新生成/已升级武器已将等级与品质写入原版 ATTACK_DAMAGE 面板属性，不再重复加成；
		// 兼容旧存档未刷新属性的武器：首次命中时补写属性，并在本次按旧公式补上等级/品质加成。
		boolean attributesApplied = hasAppliedAttributes(stack);
		if (!attributesApplied) {
			applyAttributes(stack);
		}
		double dmg = amount;
		if (!attributesApplied) {
			dmg += data.levelAttackBonus() + data.quality.flatAttack;
			dmg *= 1.0 + data.quality.attackPercent;
		}
		dmg *= 1.0 + MeleeAffixRuntime.conditionalBonusPercent(data, target, player, now) / 100.0;
		AozheElement weaponElement = null;
		if (stack.getItem() instanceof NatureSwordItem) {
			weaponElement = AozheElement.NATURE;
		} else if (!data.weaponElement.isEmpty()) {
			weaponElement = AozheElement.byId(data.weaponElement);
		}
		// 目标易伤：死神印记对全部伤害生效；暗影侵蚀仅对同元素伤害生效
		dmg *= MeleeAffixRuntime.incomingVulnMultiplier(target, data.allElements ? null : weaponElement, now);
		if (data.allElements) {
			// 测试剑：同时拥有全部15种元素攻击，按15种元素倍率的平均值作为整次攻击的元素倍率
			double sum = 0.0;
			for (AozheElement el : AozheElement.builtins()) {
				double one = ElementResistanceRegistry.modifyDamage(target, el, 1.0);
				one *= 1.0 + MeleeAffixRuntime.elementBonusPercent(player, data, el, now) / 100.0;
				sum += one;
			}
			dmg *= sum / AozheElement.builtins().size();
		}
		if (weaponElement != null) {
			// 自然之剑 / 原版武器随机元素替换：整次攻击按该元素抗性与克制缩放，并吃同元素词条加成
			double elementMult = ElementResistanceRegistry.modifyDamage(target, weaponElement, 1.0);
			elementMult *= 1.0 + MeleeAffixRuntime.elementBonusPercent(player, data, weaponElement, now) / 100.0;
			dmg *= elementMult;
		}
		if (stack.getItem() instanceof GiantBullSwordItem) {
			dmg *= GiantBullSwordItem.rollDamageMultiplier(player.getRandom());
		}
		if (data.blessingPercent > 0 && !data.blessingElement.isEmpty()) {
			AozheElement elem = AozheElement.byId(data.blessingElement);
			if (elem != null) {
				double elemField = ElementResistanceRegistry.modifyDamage(target, elem, 1.0);
				double elemBonus = 1.0 + MeleeAffixRuntime.elementBonusPercent(player, data, elem, now) / 100.0;
				dmg += dmg * (data.blessingPercent / 100.0) * elemField * elemBonus;
			}
		}
		if (!Double.isFinite(dmg) || dmg <= 0.0) {
			return 0.0F;
		}
		float result = (float) Math.min(Float.MAX_VALUE, dmg);
		float finalDamage = com.zeroday.aozhe.special.CustomSpecialAttributeRuntime.modifyOutgoing(player, target, source, result);
		com.zeroday.aozhe.api.AozheEventApi.fireMeleeHit(player, target, finalDamage);
		return finalDamage;
	}

	/** 测试命令专用：钻石剑，Lv.10 固定，传奇(RELIC)品质，全部200词条，全部15种元素攻击，附60%自然元素祝福。 */
	public static ItemStack createTestSword() {
		ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
		MeleeWeaponData data = new MeleeWeaponData();
		data.level = 10;
		data.quality = MeleeQuality.RELIC;
		data.affixes = new int[200];
		for (int i = 0; i < 200; i++) {
			data.affixes[i] = i + 1;
		}
		data.allElements = true;
		data.blessingPercent = 60;
		data.blessingElement = AozheElement.NATURE.path();
		data.save(stack);
		applyAttributes(stack);
		stack.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("特殊钻石剑").withStyle(net.minecraft.ChatFormatting.GOLD));
		return stack;
	}
}
