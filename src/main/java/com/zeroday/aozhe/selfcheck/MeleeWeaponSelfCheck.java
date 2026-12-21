package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.item.GiantBullSwordItem;
import com.zeroday.aozhe.item.NatureSwordItem;
import com.zeroday.aozhe.melee.MeleeAffix;
import com.zeroday.aozhe.melee.MeleeAffixes;
import com.zeroday.aozhe.melee.MeleeQuality;
import com.zeroday.aozhe.melee.MeleeWeaponData;
import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import com.zeroday.aozhe.melee.MeleeUpgradeService;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheBlocks;
import com.zeroday.aozhe.registry.AozheMenus;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.UUID;

/** 近战武器等级/品质/200词条静态自检。 */
public final class MeleeWeaponSelfCheck {
	private MeleeWeaponSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 1.0E-6;
	}

	public static AozheSelfCheck.Result run(CommandSourceStack source) {
		List<String> failures = new ArrayList<>();
		int[] total = {0};
		// 词条表完整性
		Set<Integer> ids = new HashSet<>();
		boolean allValid = MeleeAffixes.ALL.size() == 200;
		for (MeleeAffix a : MeleeAffixes.ALL) {
			ids.add(a.id);
			if (a.id < 1 || a.id > 200 || a.tier < 1 || a.tier > 5 || a.op == null || MeleeAffixes.byId(a.id) != a) {
				allValid = false;
			}
		}
		check(failures, total, allValid && ids.size() == 200, "melee affix table must contain unique ids 1..200 with tier/op, got " + MeleeAffixes.ALL.size());

		// 品质概率、加成与词条数量
		double sum = 0.0;
		for (MeleeQuality q : MeleeQuality.values()) {
			sum += q.dropChancePercent;
		}
		check(failures, total, near(sum, 100.0) && near(MeleeQuality.COMMON.dropChancePercent, 75.4478)
						&& near(MeleeQuality.UNCOMMON.dropChancePercent, 15.0) && near(MeleeQuality.SUPERIOR.dropChancePercent, 5.0)
						&& near(MeleeQuality.RARE.dropChancePercent, 3.0) && near(MeleeQuality.EPIC.dropChancePercent, 1.5)
						&& near(MeleeQuality.LEGENDARY.dropChancePercent, 0.05) && near(MeleeQuality.MYTHIC.dropChancePercent, 0.002)
						&& near(MeleeQuality.RELIC.dropChancePercent, 0.0002),
				"quality probabilities must sum to 100 and match 75.4478/15/5/3/1.5/0.05/0.002/0.0002");
		check(failures, total, MeleeQuality.fromRoll(0.0) == MeleeQuality.COMMON
						&& MeleeQuality.fromRoll(75.4477) == MeleeQuality.COMMON
						&& MeleeQuality.fromRoll(75.4478) == MeleeQuality.UNCOMMON
						&& MeleeQuality.fromRoll(90.4478) == MeleeQuality.SUPERIOR
						&& MeleeQuality.fromRoll(95.4478) == MeleeQuality.RARE
						&& MeleeQuality.fromRoll(98.4478) == MeleeQuality.EPIC
						&& MeleeQuality.fromRoll(99.9478) == MeleeQuality.LEGENDARY
						&& MeleeQuality.fromRoll(99.9978) == MeleeQuality.MYTHIC
						&& MeleeQuality.fromRoll(99.9998) == MeleeQuality.RELIC
						&& MeleeQuality.fromRoll(99.99999) == MeleeQuality.RELIC,
				"quality cumulative roll boundaries must match official drop probabilities");
		check(failures, total, near(MeleeQuality.COMMON.attackPercent, 0.0) && near(MeleeQuality.UNCOMMON.attackPercent, 0.10)
						&& MeleeQuality.UNCOMMON.minAffixes == 0 && MeleeQuality.UNCOMMON.maxAffixes == 2
						&& near(MeleeQuality.SUPERIOR.attackPercent, 0.15) && MeleeQuality.SUPERIOR.maxAffixes == 3
						&& near(MeleeQuality.RARE.attackPercent, 0.20) && near(MeleeQuality.RARE.flatAttack, 0.0)
						&& MeleeQuality.RARE.minAffixes == 1 && MeleeQuality.RARE.maxAffixes == 5 && MeleeQuality.RARE.blessingPercent() == 10
						&& near(MeleeQuality.RARE.blessingChance, 0.00005)
						&& near(MeleeQuality.EPIC.attackPercent, 0.30) && near(MeleeQuality.EPIC.flatAttack, 20.0)
						&& MeleeQuality.EPIC.minAffixes == 2 && MeleeQuality.EPIC.maxAffixes == 6 && MeleeQuality.EPIC.blessingPercent() == 20
						&& near(MeleeQuality.EPIC.blessingChance, 0.00015)
						&& near(MeleeQuality.LEGENDARY.attackPercent, 0.40) && near(MeleeQuality.LEGENDARY.flatAttack, 40.0)
						&& MeleeQuality.LEGENDARY.minAffixes == 3 && MeleeQuality.LEGENDARY.maxAffixes == 8 && MeleeQuality.LEGENDARY.blessingPercent() == 30
						&& near(MeleeQuality.LEGENDARY.blessingChance, 0.00115)
						&& near(MeleeQuality.MYTHIC.attackPercent, 0.50) && near(MeleeQuality.MYTHIC.flatAttack, 50.0)
						&& MeleeQuality.MYTHIC.minAffixes == 3 && MeleeQuality.MYTHIC.maxAffixes == 10 && MeleeQuality.MYTHIC.blessingPercent() == 40
						&& near(MeleeQuality.MYTHIC.blessingChance, 0.01115)
						&& near(MeleeQuality.RELIC.attackPercent, 0.60) && near(MeleeQuality.RELIC.flatAttack, 60.0)
						&& MeleeQuality.RELIC.minAffixes == 3 && MeleeQuality.RELIC.maxAffixes == 12 && MeleeQuality.RELIC.blessingPercent() == 60
						&& near(MeleeQuality.RELIC.blessingChance, 0.05115),
				"quality attack bonus/flat/affix ranges/blessing percent & chance must match specification");

		// 适用武器范围
		Item[] melee = {Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD,
				Items.NETHERITE_SWORD, Items.WOODEN_AXE, Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE,
				Items.MACE, Items.TRIDENT, AozheItems.NATURE_SWORD, AozheItems.GIANT_BULL_SWORD};
		boolean allMelee = true;
		for (Item item : melee) {
			if (!MeleeWeaponSystem.isMeleeWeapon(new ItemStack(item))) {
				allMelee = false;
			}
		}
		check(failures, total, allMelee && !MeleeWeaponSystem.isMeleeWeapon(new ItemStack(Items.BOW))
						&& !MeleeWeaponSystem.isMeleeWeapon(new ItemStack(Items.APPLE)),
				"melee scope must include all vanilla swords/axes/mace/trident + nature sword + giant bull sword, excluding bow/food");

		// 外部模组武器注册API：注册判定器后自动识别并初始化等级/品质/词条/面板属性
		net.minecraft.resources.Identifier externalId = com.zeroday.aozhe.AozheMod.id("selftest_external_weapon");
		ItemStack externalWeapon = new ItemStack(Items.STICK);
		boolean externalBefore = MeleeWeaponSystem.isMeleeWeapon(externalWeapon);
		com.zeroday.aozhe.api.AozheWeaponApi.registerMeleeWeapon(externalId, s -> s.is(Items.STICK));
		boolean externalRegistered = MeleeWeaponSystem.isMeleeWeapon(externalWeapon)
				&& com.zeroday.aozhe.api.AozheWeaponApi.getRegisteredMeleeWeaponIds().contains(externalId);
		MeleeWeaponData externalData = com.zeroday.aozhe.api.AozheWeaponApi.initializeMelee(externalWeapon,
				RandomSource.create(424242L), 20, null);
		boolean externalInitialized = MeleeWeaponSystem.isInitialized(externalWeapon)
				&& MeleeWeaponSystem.hasAppliedAttributes(externalWeapon) && externalData.level >= 1;
		com.zeroday.aozhe.api.AozheWeaponApi.unregisterMeleeWeapon(externalId);
		check(failures, total, !externalBefore && externalRegistered && externalInitialized
						&& !MeleeWeaponSystem.isMeleeWeapon(externalWeapon),
				"external mod weapon registry: predicate -> recognized/initialized/attributes applied, unregister restores");
		// 外部自定义特殊属性API：注册回调、附着数值、读取/移除
		net.minecraft.resources.Identifier customAttrId = com.zeroday.aozhe.AozheMod.id("selftest_custom_special");
		com.zeroday.aozhe.api.CustomSpecialAttribute customAttr = new com.zeroday.aozhe.api.CustomSpecialAttribute() {
			@Override
			public float modifyIncomingDamage(net.minecraft.server.level.ServerPlayer p, ItemStack s, double v,
					net.minecraft.world.damagesource.DamageSource src, float amt) {
				return amt * (float) v;
			}
		};
		com.zeroday.aozhe.api.AozheWeaponApi.registerSpecialAttribute(customAttrId, customAttr);
		ItemStack customStack = new ItemStack(Items.STICK);
		com.zeroday.aozhe.api.AozheWeaponApi.addSpecialAttribute(customStack, customAttrId, 0.5);
		java.util.Map<net.minecraft.resources.Identifier, Double> attached = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(customStack);
		boolean customOk = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(customAttrId) == customAttr
				&& near(attached.getOrDefault(customAttrId, -1.0), 0.5)
				&& near(customAttr.modifyIncomingDamage(null, customStack, 0.5, null, 100.0F), 50.0);
		com.zeroday.aozhe.api.AozheWeaponApi.removeSpecialAttribute(customStack, customAttrId);
		customOk &= com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(customStack).isEmpty()
				&& com.zeroday.aozhe.api.AozheWeaponApi.unregisterSpecialAttribute(customAttrId);
		check(failures, total, customOk,
				"external custom special attribute registry: register -> attach value -> read -> callback -> remove -> unregister");
		// 自定义词条池 / 怪物扩展API
		net.minecraft.resources.Identifier affixId = com.zeroday.aozhe.AozheMod.id("selftest_pool_affix");
		com.zeroday.aozhe.api.AozheWeaponApi.registerCustomAffix(com.zeroday.aozhe.api.AozheWeaponApi.AffixPool.MELEE,
				affixId, 1.0E9, 0, 7.5, customAttr);
		ItemStack affixStack = new ItemStack(Items.STICK);
		com.zeroday.aozhe.api.AozheWeaponApi.rollCustomAffixes(affixStack,
				com.zeroday.aozhe.api.AozheWeaponApi.AffixPool.MELEE, 7, RandomSource.create(7L));
		boolean affixOk = near(com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(affixStack)
				.getOrDefault(affixId, -1.0), 7.5)
				&& com.zeroday.aozhe.api.AozheWeaponApi.unregisterCustomAffix(
						com.zeroday.aozhe.api.AozheWeaponApi.AffixPool.MELEE, affixId);
		com.zeroday.aozhe.api.AozheMobApi.registerBossType(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON);
		boolean bossOk = com.zeroday.aozhe.AozheMobLeveling.isBoss(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON);
		com.zeroday.aozhe.api.AozheMobApi.setKillXpMultiplier(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON, 2.5);
		bossOk &= near(com.zeroday.aozhe.api.AozheMobApi.getKillXpMultiplier(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON), 2.5);
		com.zeroday.aozhe.api.AozheMobApi.setKillXpMultiplier(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON, 1.0);
		com.zeroday.aozhe.api.AozheMobApi.unregisterBossType(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON);
		check(failures, total, affixOk && bossOk,
				"custom affix pool roll + mob boss/xp multiplier extension APIs");

		// 等级：每级+1.3、无上限
		MeleeWeaponData data = new MeleeWeaponData();
		check(failures, total, near(MeleeWeaponData.ATTACK_PER_LEVEL, 1.3) && near(data.levelAttackBonus(), 0.0),
				"level 1 base weapon bonus must be 0 at 1.3 per level");
		data.level = 2;
		double lv2 = data.levelAttackBonus();
		data.level = 1000;
		double lv1000 = data.levelAttackBonus();
		check(failures, total, near(lv2, 1.3) && near(lv1000, 1.3 * 999.0),
				"melee level bonus must be 1.3*(level-1) with no level cap");

		// 掉落/合成等级规则：高品质强制同步，其余同步或-5
		RandomSource random = RandomSource.create(12345L);
		boolean syncRules = true;
		for (MeleeQuality q : MeleeQuality.values()) {
			for (int i = 0; i < 40; i++) {
				int lv = MeleeWeaponSystem.rollLevel(q, 20, random);
				if (q.isHighQuality() && lv != 20) {
					syncRules = false;
				}
				if (!q.isHighQuality() && lv != 20 && lv != 15) {
					syncRules = false;
				}
			}
		}
		check(failures, total, syncRules && MeleeQuality.RARE.isHighQuality() && MeleeQuality.SUPERIOR.isHighQuality() == false,
				"drop/craft level: RARE+ must sync source level; lower qualities sync or source-5");

		// 随机生成 + 数据持久化往返
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		MeleeWeaponData rolled = MeleeWeaponSystem.rollAndSave(sword, RandomSource.create(987654321L), 30, null);
		MeleeWeaponData loaded = MeleeWeaponData.get(sword);
		boolean roundTrip = MeleeWeaponSystem.isInitialized(sword) && loaded.level == rolled.level && loaded.quality == rolled.quality
				&& loaded.affixes.length == rolled.affixes.length && loaded.blessingPercent == rolled.blessingPercent
				&& loaded.blessingElement.equals(rolled.blessingElement);
		boolean countOk = loaded.affixes.length >= loaded.quality.minAffixes && loaded.affixes.length <= loaded.quality.maxAffixes;
		boolean levelOk = loaded.quality.isHighQuality() ? loaded.level == 30 : (loaded.level == 30 || loaded.level == 25);
		boolean blessingOk = loaded.blessingPercent == 0
				|| (loaded.blessingPercent == loaded.quality.blessingPercent() && !loaded.blessingElement.isEmpty());
		check(failures, total, roundTrip && countOk && levelOk && blessingOk,
				"rolled weapon data must round-trip with valid level range, affix count and blessing (roundTrip=" + roundTrip
						+ " count=" + loaded.affixes.length + " level=" + loaded.level + " quality=" + loaded.quality + " blessing=" + loaded.blessingPercent + ")");
		check(failures, total, near(MeleeQuality.RARE.elementChance, 0.005) && near(MeleeQuality.EPIC.elementChance, 0.01)
						&& near(MeleeQuality.LEGENDARY.elementChance, 0.015) && near(MeleeQuality.MYTHIC.elementChance, 0.02)
						&& near(MeleeQuality.RELIC.elementChance, 0.03) && MeleeQuality.COMMON.elementChance == 0.0
						&& MeleeQuality.UNCOMMON.elementChance == 0.0 && MeleeQuality.SUPERIOR.elementChance == 0.0,
				"vanilla weapon innate element chance must be RARE 0.5% / EPIC 1% / LEGENDARY 1.5% / MYTHIC 2% / RELIC 3%, lower qualities 0");
		check(failures, total, MeleeWeaponSystem.shouldGrantInnateElement(MeleeQuality.RARE, 0.004999)
						&& !MeleeWeaponSystem.shouldGrantInnateElement(MeleeQuality.RARE, 0.005)
						&& MeleeWeaponSystem.canGainInnateElement(new ItemStack(Items.IRON_SWORD))
						&& MeleeWeaponSystem.canGainInnateElement(new ItemStack(Items.DIAMOND_AXE))
						&& !MeleeWeaponSystem.canGainInnateElement(new ItemStack(AozheItems.NATURE_SWORD))
						&& !MeleeWeaponSystem.canGainInnateElement(new ItemStack(AozheItems.GIANT_BULL_SWORD)),
				"innate elemental replacement must apply only to vanilla weapons at RARE+ thresholds, not mod swords");
		check(failures, total, AozheBlocks.MELEE_UPGRADE_TABLE != null && AozheItems.MELEE_UPGRADE_TABLE != null
						&& AozheMenus.MELEE_UPGRADE_TABLE != null,
				"melee upgrade table block/item/menu must be registered");
		check(failures, total, MeleeUpgradeService.stonesNeeded(1) == 1 && MeleeUpgradeService.stonesNeeded(5) == 1
						&& MeleeUpgradeService.stonesNeeded(6) == 2 && MeleeUpgradeService.stonesNeeded(10) == 2
						&& MeleeUpgradeService.stonesNeeded(11) == 3 && near(MeleeUpgradeService.nextLevelBonus(1), 1.3)
						&& near(MeleeUpgradeService.nextLevelBonus(5), 6.5),
				"melee upgrade table cost +1 level per click, stonesNeeded=1+(level-1)/5, next bonus=(level)*1.3");
		check(failures, total, MeleeWeaponSystem.meetsLevelRequirement(10, 13)
						&& MeleeWeaponSystem.meetsLevelRequirement(10, 10)
						&& !MeleeWeaponSystem.meetsLevelRequirement(10, 9)
						&& MeleeWeaponSystem.meetsLevelRequirement(1, 0)
						&& !MeleeWeaponSystem.meetsLevelRequirement(2, 0),
				"weapon level requirement: weapon.level must be <= player level (player level 0 allows Lv.1 base weapons)");
		ItemStack testSword = MeleeWeaponSystem.createTestSword();
		MeleeWeaponData testData = MeleeWeaponData.get(testSword);
		boolean allIds = testData.affixes.length == 200;
		for (int i = 0; i < testData.affixes.length; i++) {
			if (testData.affixes[i] != i + 1) {
				allIds = false;
			}
		}
		boolean testName = testSword.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME) != null
				&& "特殊钻石剑".equals(testSword.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME).getString());
		check(failures, total, testSword.is(Items.DIAMOND_SWORD) && testName && testData.level == 10
						&& testData.quality == MeleeQuality.RELIC && testData.allElements && allIds
						&& testData.blessingPercent == 60 && "nature".equals(testData.blessingElement),
				"/aozhe testsword must give special diamond sword Lv.10 RELIC with all 200 affixes and all 15 elements");
		var testMods = testSword.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		double testShownAttack = testMods == null ? 0.0 : 1.0 + testMods.compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
		long mainhandAttackEntries = testMods == null ? 0 : testMods.modifiers().stream()
				.filter(e -> e.attribute().value() == Attributes.ATTACK_DAMAGE.value() && e.slot() == net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
				.count();
		check(failures, total, near(testShownAttack, (7.0 + 11.7 + 60.0) * 1.6) && mainhandAttackEntries == 1
						&& MeleeWeaponSystem.hasAppliedAttributes(testSword),
				"test sword attribute panel must show single attack damage 125.92 = (7+11.7+60)*1.6, got " + testShownAttack
						+ " entries=" + mainhandAttackEntries);
		check(failures, total, com.zeroday.aozhe.entity.AozheTestDummyEntities.TEST_DUMMY != null
						&& com.zeroday.aozhe.entity.AozheTestDummyEntities.TEST_DUMMY_SPAWN_EGG != null
						&& near(com.zeroday.aozhe.entity.TestDummyEntity.MAX_HEALTH, 100000.0),
				"/aozhe testdummy entity + spawn egg registered with 100000 HP training dummy");
		ItemStack testWandStack = com.zeroday.aozhe.wand.WandService.createTestWand();
		com.zeroday.aozhe.wand.WandData testWandData = com.zeroday.aozhe.wand.WandComponents.get(testWandStack);
		java.util.Set<String> wandAttrIds = new java.util.HashSet<>();
		if (testWandData != null) {
			for (com.zeroday.aozhe.wand.WandSpecialAttr attr : testWandData.specialAttrs()) {
				wandAttrIds.add(attr.id());
			}
		}
		boolean wandAttrsOk = testWandData != null && com.zeroday.aozhe.wand.WandSpecialAttr.POOL.length == 200
				&& testWandData.specialAttrs().size() == 200 && wandAttrIds.size() == 200;
		for (String id : com.zeroday.aozhe.wand.WandSpecialAttr.POOL) {
			if (!wandAttrIds.contains(id)) {
				wandAttrsOk = false;
			}
			if (com.zeroday.aozhe.wand.WandSpecialAttr.defaultValue(id) <= 0.0) {
				wandAttrsOk = false;
			}
		}
		// 扩展族上限：全200词条测试法杖也只能取各族上限，不能无限叠加超模
		if (testWandData != null) {
			double[][] caps = {{0, 7.5}, {1, 7.5}, {2, 9.0}, {3, 7.5}, {4, 6.0}, {5, 7.5},
					{6, 10.5}, {7, 12.0}, {8, 9.0}, {9, 7.5}, {10, 1.2}, {11, 7.2}};
			for (double[] pair : caps) {
				String fam = com.zeroday.aozhe.wand.WandSpecialAttr.EXT_FAMILIES[(int) pair[0]];
				double got = com.zeroday.aozhe.spell.SpecialAttrEngine.extendedValue(testWandData, fam);
				if (Math.abs(got - pair[1]) > 1.0E-6) {
					wandAttrsOk = false;
				}
			}
		}
		boolean testWandName = testWandStack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME) != null
				&& "特殊法杖".equals(testWandStack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME).getString());
		check(failures, total, testWandData != null && testWandName && testWandData.quality() == 7 && testWandData.level() == 700
						&& testWandData.slotCount() == 10 && testWandData.installedSpells().size() == 10
						&& testWandData.hasSpellPower() && testWandData.hasManaCostReduction() && wandAttrsOk,
				"/aozhe testwand must give Lv.700 TRANSCENDENT special wand with 10 slots and all 200 special attributes (23 base + 177 extended, family caps enforced)");
		ItemStack plainSword = new ItemStack(Items.IRON_SWORD);
		boolean glintSword = Boolean.TRUE.equals(testSword.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE));
		boolean glintWand = Boolean.TRUE.equals(testWandStack.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE));
		boolean glintPlain = Boolean.TRUE.equals(plainSword.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE));
		check(failures, total, glintSword && glintWand && !glintPlain
						&& com.zeroday.aozhe.item.QualityGlint.shouldGlint(testSword)
						&& com.zeroday.aozhe.item.QualityGlint.shouldGlint(testWandStack)
						&& !com.zeroday.aozhe.item.QualityGlint.shouldGlint(plainSword),
				"quality glint: non-common melee weapons and wands set ENCHANTMENT_GLINT_OVERRIDE, common/plain items untouched");
		// 装备品质/等级/32词条：传奇Lv30全族满阶钻石胸甲属性精确校验
		ItemStack testArmor = new ItemStack(Items.DIAMOND_CHESTPLATE);
		com.zeroday.aozhe.armor.ArmorQualitySystem.Data armorData = new com.zeroday.aozhe.armor.ArmorQualitySystem.Data();
		armorData.quality = com.zeroday.aozhe.armor.ArmorQualitySystem.ArmorQuality.RELIC;
		armorData.level = 30;
		armorData.affixes = new int[]{5, 10, 15, 20, 24, 28, 32};
		com.zeroday.aozhe.armor.ArmorQualitySystem.save(testArmor, armorData);
		com.zeroday.aozhe.armor.ArmorQualitySystem.applyAttributes(testArmor);
		var armorMods = testArmor.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		double armorVal = armorMods == null ? -1 : armorMods.compute(Attributes.ARMOR, 0.0, EquipmentSlot.CHEST);
		double toughVal = armorMods == null ? -1 : armorMods.compute(Attributes.ARMOR_TOUGHNESS, 0.0, EquipmentSlot.CHEST);
		double healthVal = armorMods == null ? -1 : armorMods.compute(Attributes.MAX_HEALTH, 0.0, EquipmentSlot.CHEST);
		double kbVal = armorMods == null ? -1 : armorMods.compute(Attributes.KNOCKBACK_RESISTANCE, 0.0, EquipmentSlot.CHEST);
		double pieceDr = com.zeroday.aozhe.armor.ArmorQualitySystem.pieceDamageReductionPercent(
				com.zeroday.aozhe.armor.ArmorQualitySystem.ArmorQuality.RELIC, 30);
		boolean armorCapsOk = com.zeroday.aozhe.armor.ArmorQualitySystem.STAT_AFFIX_COUNT == 32
				&& com.zeroday.aozhe.armor.ArmorQualitySystem.SPECIALS.size() == 24
				&& com.zeroday.aozhe.armor.ArmorQualitySystem.AFFIX_COUNT == 56
				&& com.zeroday.aozhe.armor.ArmorQualitySystem.AFFIXES.size() == 56
				&& pieceDr > 21.7 && pieceDr < 21.8
				&& pieceDr * 4.0 > com.zeroday.aozhe.armor.ArmorQualitySystem.DAMAGE_REDUCTION_CAP_PERCENT;
		for (int f = 0; f < com.zeroday.aozhe.armor.ArmorQualitySystem.FAMILIES.length; f++) {
			String fam = com.zeroday.aozhe.armor.ArmorQualitySystem.FAMILIES[f];
			double got = com.zeroday.aozhe.armor.ArmorQualitySystem.affixValue(armorData, fam);
			if (Math.abs(got - com.zeroday.aozhe.armor.ArmorQualitySystem.FAMILY_CAP[f]) > 1.0E-6) {
				armorCapsOk = false;
			}
		}
		double lv30ArmorBonus = com.zeroday.aozhe.armor.ArmorQualitySystem.levelArmorBonus(30);
		double lv30ToughBonus = com.zeroday.aozhe.armor.ArmorQualitySystem.levelToughnessBonus(30);
		boolean armorUnlimited = com.zeroday.aozhe.armor.ArmorQualitySystem.levelArmorBonus(100000) > lv30ArmorBonus
				&& com.zeroday.aozhe.armor.ArmorQualitySystem.levelArmorBonus(100000) < 6.0001
				&& com.zeroday.aozhe.armor.ArmorQualitySystem.levelArmorBonus(31) > lv30ArmorBonus;
		int baseChestDurability = new ItemStack(Items.DIAMOND_CHESTPLATE).getMaxDamage();
		int expectedDurability = (int) Math.round((baseChestDurability + 2800) * (1.0 + 0.001 * 29));
		boolean durabilityOk = testArmor.getMaxDamage() == expectedDurability && baseChestDurability > 0
				&& expectedDurability > Math.round(baseChestDurability * 1.029);
		check(failures, total, armorCapsOk && armorUnlimited && durabilityOk && near(armorVal, 8.0 * 1.2 + lv30ArmorBonus + 0.5)
						&& near(toughVal, 2.0 + 1.6 + lv30ToughBonus + 0.3) && near(healthVal, 1.0)
						&& near(kbVal, 0.075) && Boolean.TRUE.equals(testArmor.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE)),
				"armor quality system: 56 affixes (32 stats/7 families + 16 trigger specials + 8 tradeoff specials), RELIC Lv30 caps, diamond chest armor=" + armorVal
						+ " tough=" + toughVal + " health=" + healthVal + " kb=" + kbVal + " durability=" + testArmor.getMaxDamage());
		ItemStack testArmorPiece = com.zeroday.aozhe.armor.ArmorQualitySystem.createTestArmor(new ItemStack(Items.DIAMOND_BOOTS));
		var testArmorData = com.zeroday.aozhe.armor.ArmorQualitySystem.get(testArmorPiece);
		check(failures, total, testArmorData.quality == com.zeroday.aozhe.armor.ArmorQualitySystem.ArmorQuality.RELIC
						&& testArmorData.level == 30 && testArmorData.affixes.length == 56
						&& testArmorPiece.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME) != null
						&& testArmorPiece.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME).getString().equals("特殊钻石靴子"),
				"/aozhe testarmor piece: RELIC Lv30 all 56 affixes + golden name 特殊钻石靴子");
		// 大数值负作用词条：重甲契约(第17特殊=49号) 护甲+3 移速-6%
		ItemStack tradeArmor = new ItemStack(Items.DIAMOND_CHESTPLATE);
		com.zeroday.aozhe.armor.ArmorQualitySystem.Data tradeData = new com.zeroday.aozhe.armor.ArmorQualitySystem.Data();
		tradeData.affixes = new int[]{49};
		com.zeroday.aozhe.armor.ArmorQualitySystem.save(tradeArmor, tradeData);
		com.zeroday.aozhe.armor.ArmorQualitySystem.applyAttributes(tradeArmor);
		var tradeMods = tradeArmor.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		double tradeArmorVal = tradeMods == null ? -1 : tradeMods.compute(Attributes.ARMOR, 0.0, EquipmentSlot.CHEST);
		double tradeSpeedVal = tradeMods == null ? -1 : tradeMods.compute(Attributes.MOVEMENT_SPEED, 1.0, EquipmentSlot.CHEST);
		check(failures, total, near(tradeArmorVal, 11.0) && near(tradeSpeedVal, 0.94),
				"tradeoff armor affix heavy_plate: armor 8+3=11 (" + tradeArmorVal + "), move speed x0.94 (" + tradeSpeedVal + ")");
		// 四部位护甲修饰符ID必须互不相同，否则穿戴/脱下会互相覆盖导致整套护甲值消失
		java.util.Set<net.minecraft.resources.Identifier> armorModIds = new java.util.HashSet<>();
		double fullSetArmor = 0.0;
		double fullSetBaseArmor = 0.0;
		Object[][] armorPieces = {
				{Items.DIAMOND_HELMET, EquipmentSlot.HEAD}, {Items.DIAMOND_CHESTPLATE, EquipmentSlot.CHEST},
				{Items.DIAMOND_LEGGINGS, EquipmentSlot.LEGS}, {Items.DIAMOND_BOOTS, EquipmentSlot.FEET}};
		for (Object[] pair : armorPieces) {
			net.minecraft.world.item.Item item = (net.minecraft.world.item.Item) pair[0];
			EquipmentSlot eqSlot = (EquipmentSlot) pair[1];
			ItemStack worn = com.zeroday.aozhe.armor.ArmorQualitySystem.createTestArmor(new ItemStack(item));
			var mods = worn.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
			if (mods != null) {
				fullSetArmor += mods.compute(Attributes.ARMOR, 0.0, eqSlot);
				for (var entry : mods.modifiers()) {
					if (entry.attribute().value() == Attributes.ARMOR.value()) {
						armorModIds.add(entry.modifier().id());
					}
				}
			}
			ItemStack plain = new ItemStack(item);
			var plainMods = plain.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
			if (plainMods != null) {
				fullSetBaseArmor += plainMods.compute(Attributes.ARMOR, 0.0, eqSlot);
			}
		}
		double expectedFullSetArmor = fullSetBaseArmor * 1.2 + 4.0 * (lv30ArmorBonus + 0.5);
		check(failures, total, armorModIds.size() == 4 && near(fullSetArmor, expectedFullSetArmor) && fullSetArmor < 30.0,
				"four armor pieces need unique modifier IDs and full relic Lv30 set armor stays below vanilla cap30: ids="
						+ armorModIds.size() + " armor=" + fullSetArmor);
		int[] groupCounts = new int[16];
		for (int id = 1; id <= 200; id++) {
			groupCounts[id <= 195 ? (id - 1) / 13 : 15]++;
		}
		boolean groupsOk = groupCounts[15] == 5;
		for (int i = 0; i < 15; i++) {
			if (groupCounts[i] != 13) {
				groupsOk = false;
			}
		}
		boolean descriptionsOk = true;
		for (MeleeAffix def : MeleeAffixes.ALL) {
			String desc = com.zeroday.aozhe.melee.MeleeAffixText.describe(def);
			if (desc == null || desc.isBlank() || desc.contains("null")) {
				descriptionsOk = false;
			}
		}
		check(failures, total, groupsOk && descriptionsOk,
				"affix tooltip grouping must be 15 elements x13 + universal 5 by ID ranges, and all 200 guide descriptions nonblank");
		if (source != null && source.getLevel() instanceof ServerLevel level) {
			// 测试假人 + 特殊钻石剑：一次性触发全部15元素与200词条，验证不递归、不异常且假人实际掉血
			ServerPlayer tester = new ServerPlayer(level.getServer(), level,
					new GameProfile(UUID.randomUUID(), "melee_tester"), ClientInformation.createDefault());
			var testerData = com.zeroday.aozhe.AozheLevelService.data(tester);
			testerData.level = 15;
			com.zeroday.aozhe.AozheAttachments.setData(tester, testerData);
			tester.setItemSlot(EquipmentSlot.MAINHAND, testSword);
			BlockPos spawn = level.getRespawnData().pos();
			level.getChunkAt(spawn);
			com.zeroday.aozhe.entity.TestDummyEntity dummy = new com.zeroday.aozhe.entity.TestDummyEntity(
					com.zeroday.aozhe.entity.AozheTestDummyEntities.TEST_DUMMY, level);
			// 放在已加载的出生点区块内，保证范围词条的 getEntitiesOfClass 能查询到假人
			dummy.setPos(spawn.getX() + 2.5, spawn.getY() + 1.0, spawn.getZ() + 2.5);
			boolean added = level.addFreshEntity(dummy);
			float before = dummy.getHealth();
			var damageSource = level.damageSources().playerAttack(tester);
			float baseAttack = (float) (1.0 + testMods.compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND));
			float boosted = MeleeWeaponSystem.modifyOutgoingDamage(tester, dummy, baseAttack, damageSource);
			com.zeroday.aozhe.melee.MeleeAffixRuntime.onHit(tester, dummy, testSword, boosted, damageSource);
			float after = dummy.getHealth();
			check(failures, total, added && Float.isFinite(boosted) && boosted > baseAttack && after < before && after > 0.0F,
					"testsword + dummy: boosted damage finite/>panel(" + baseAttack + ") (" + boosted + ") and dummy took damage (" + before + "->" + after
							+ ") without recursive explosion, added=" + added);
			// 逐条强制执行所有主动命中类词条，确保200条中没有“空实现/未处理op”的词条
			long auditNow = level.getGameTime();
			int activeAudited = 0;
			List<String> notEffective = new ArrayList<>();
			dummy.setHealth(dummy.getMaxHealth());
			dummy.setInvulnerableTime(0);
			dummy.damageCooldownTime = 0;
			float probeBefore = dummy.getHealth();
			boolean probeOk = com.zeroday.aozhe.melee.MeleeAffixRuntime.dealElementDamage(tester, dummy,
					com.zeroday.aozhe.api.AozheElement.NATURE, 1.0, damageSource);
			float probeAfter = dummy.getHealth();
			dummy.setHealth(dummy.getMaxHealth());
			dummy.setInvulnerableTime(0);
			dummy.damageCooldownTime = 0;
			for (MeleeAffix def : MeleeAffixes.ALL) {
				switch (def.op) {
					case LIFESTEAL, ELEMENT_BONUS, CONDITION_DAMAGE, KILL_HEAL, KILL_ABSORB, KILL_SPEED,
							KILL_XP, KILL_EXTRA_LOOT, KILL_AOE, ELEMENT_COOLDOWN, ELEMENT_RESONANCE,
							ELEMENT_SHIELD, KNOCKBACK_RESIST, ATTACK_SPEED, MICRO_BOLT -> {
						continue;
					}
					default -> {
					}
				}
				if (def.undeadOnly) {
					continue;
				}
				activeAudited++;
				// 每条词条前回满假人生命，避免累计伤害提前击杀假人导致后续词条误判为空实现
				if (!dummy.isAlive()) {
					break;
				}
				dummy.setHealth(dummy.getMaxHealth());
				dummy.setInvulnerableTime(0);
				dummy.damageCooldownTime = 0;
				float auditHealthBefore = dummy.getHealth();
				boolean auditOk = com.zeroday.aozhe.melee.MeleeAffixRuntime.debugExecuteOnHit(tester, dummy, testSword, damageSource, level, def, auditNow);
				if (!auditOk) {
					notEffective.add(def.id + ":" + def.op + "(h=" + auditHealthBefore + "->" + dummy.getHealth()
							+ ",alive=" + dummy.isAlive() + ",invuln=" + dummy.getInvulnerableTime() + ")");
				}
			}
			check(failures, total, activeAudited > 100 && notEffective.isEmpty(),
					"all active on-hit affixes must execute effectively, audited=" + activeAudited
							+ " probe=" + probeOk + "(" + probeBefore + "->" + probeAfter + ") failed=" + notEffective);
			dummy.discard();
		}
		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
