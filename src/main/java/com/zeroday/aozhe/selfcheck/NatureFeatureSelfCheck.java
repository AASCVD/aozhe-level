package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.entity.AozheIceDemonEntities;
import com.zeroday.aozhe.entity.AozheNatureEntities;
import com.zeroday.aozhe.entity.IceDemonEntity;
import com.zeroday.aozhe.entity.NatureSpiritEntity;
import com.zeroday.aozhe.element.ElementOpposition;
import com.zeroday.aozhe.element.ElementRegistry;
import com.zeroday.aozhe.element.ElementResistanceRegistry;
import com.zeroday.aozhe.item.GreenRadianceArmor;
import com.zeroday.aozhe.item.NatureSwordItem;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheWands;
import com.zeroday.aozhe.spell.CastRuntime;
import com.zeroday.aozhe.spell.NatureBurstSpell;
import com.zeroday.aozhe.spell.NatureOrbManager;
import com.zeroday.aozhe.spell.Spell;
import com.zeroday.aozhe.spell.SpellService;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandQuality;
import com.zeroday.aozhe.wand.WandService;
import com.zeroday.aozhe.wand.WandSpecialAttr;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 自然精灵/自然法杖/自然爆/自然之剑/绿芒套装运行时自检（由 aozhe selftest 调用）。 */
public final class NatureFeatureSelfCheck {
	private NatureFeatureSelfCheck() {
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
		// 法杖/词条
		check(failures, total, AozheWands.NATURE_WAND_KIND == 22 && AozheWands.all().size() == 22, "nature wand kind should be 22 with 22 registered wands");
		check(failures, total, AozheWands.get(22).kind() == 22 && AozheWands.get(22) == AozheWands.get(AozheWands.NATURE_WAND_KIND), "nature wand item registered at kind 22");
		check(failures, total, near(WandSpecialAttr.defaultValue(WandSpecialAttr.NATURE_BLESSING), 20.0), "nature blessing default should be 20");
		check(failures, total, near(WandSpecialAttr.NATURE_BLESSING_FIRE_HELL_MULTIPLIER, 0.5), "nature blessing fire/hell multiplier should be 0.5");
		boolean everyQualityHasBlessing = true;
		for (WandQuality quality : WandQuality.values()) {
			ItemStack wand = WandService.createNatureWand(quality, 1, RandomSource.create(42L + quality.ordinal()));
			com.zeroday.aozhe.wand.WandData data = WandComponents.get(wand);
			double blessing = data == null ? -1.0 : data.special(WandSpecialAttr.NATURE_BLESSING);
			if (data == null || data.qualityEnum() != quality || !near(blessing, 20.0) || wand.getItem() != AozheWands.get(22)
					|| !NatureBurstSpell.ID.toString().equals(data.installedAt(0))) {
				everyQualityHasBlessing = false;
			}
		}
		check(failures, total, everyQualityHasBlessing, "nature wand of every quality must carry Nature's Blessing 20");
		check(failures, total, near(WandComponents.getOrDefault(new ItemStack(AozheWands.get(22))).special(WandSpecialAttr.NATURE_BLESSING), 20.0), "default/give nature wand must carry Nature's Blessing 20");
		check(failures, total, NatureBurstSpell.ID.toString().equals(WandComponents.getOrDefault(new ItemStack(AozheWands.get(22))).installedAt(0)), "default/give nature wand should have Nature Burst installed in slot 0");

		// 绿芒套装
		check(failures, total, GreenRadianceArmor.HELMET_BLESSING_BONUS == 5 && GreenRadianceArmor.CHESTPLATE_BLESSING_BONUS == 6
				&& GreenRadianceArmor.LEGGINGS_BLESSING_BONUS == 2 && GreenRadianceArmor.BOOTS_BLESSING_BONUS == 2, "green radiance blessing bonuses 5/6/2/2");
		check(failures, total, near(GreenRadianceArmor.HELMET_BLESSING_BONUS + GreenRadianceArmor.CHESTPLATE_BLESSING_BONUS
				+ GreenRadianceArmor.LEGGINGS_BLESSING_BONUS + GreenRadianceArmor.BOOTS_BLESSING_BONUS, 15.0), "green radiance full nature blessing bonus sums to 15 points");
		check(failures, total, near(GreenRadianceArmor.FULL_SET_NATURE_POWER, 0.10), "green radiance full set nature power should be 10%");
		check(failures, total, AozheItems.GREEN_RADIANCE_HELMET != null && AozheItems.GREEN_RADIANCE_CHESTPLATE != null
				&& AozheItems.GREEN_RADIANCE_LEGGINGS != null && AozheItems.GREEN_RADIANCE_BOOTS != null, "green radiance four pieces registered");
		ItemStack helmet = new ItemStack(AozheItems.GREEN_RADIANCE_HELMET);
		ItemStack chest = new ItemStack(AozheItems.GREEN_RADIANCE_CHESTPLATE);
		ItemStack legs = new ItemStack(AozheItems.GREEN_RADIANCE_LEGGINGS);
		ItemStack boots = new ItemStack(AozheItems.GREEN_RADIANCE_BOOTS);
		check(failures, total, helmet.getMaxDamage() == 940 && chest.getMaxDamage() == 1200 && legs.getMaxDamage() == 955 && boots.getMaxDamage() == 850, "green radiance durabilities 940/1200/955/850");
		check(failures, total, near(GreenRadianceArmor.blessingBonusFor(helmet), 5) && near(GreenRadianceArmor.blessingBonusFor(chest), 6)
				&& near(GreenRadianceArmor.blessingBonusFor(legs), 2) && near(GreenRadianceArmor.blessingBonusFor(boots), 2), "green radiance per-piece blessing bonus lookup");
		Equippable hEq = helmet.get(DataComponents.EQUIPPABLE);
		Equippable cEq = chest.get(DataComponents.EQUIPPABLE);
		Equippable lEq = legs.get(DataComponents.EQUIPPABLE);
		Equippable bEq = boots.get(DataComponents.EQUIPPABLE);
		check(failures, total, hEq != null && hEq.slot() == EquipmentSlot.HEAD && cEq != null && cEq.slot() == EquipmentSlot.CHEST
				&& lEq != null && lEq.slot() == EquipmentSlot.LEGS && bEq != null && bEq.slot() == EquipmentSlot.FEET, "green radiance equippable slots head/chest/legs/feet");
		double totalArmor = 0.0;
		for (ItemStack piece : List.of(helmet, chest, legs, boots)) {
			var mods = piece.get(DataComponents.ATTRIBUTE_MODIFIERS);
			if (mods != null) {
				totalArmor += mods.compute(Attributes.ARMOR, 0.0, EquipmentSlot.HEAD) + mods.compute(Attributes.ARMOR, 0.0, EquipmentSlot.CHEST)
						+ mods.compute(Attributes.ARMOR, 0.0, EquipmentSlot.LEGS) + mods.compute(Attributes.ARMOR, 0.0, EquipmentSlot.FEET);
			}
		}
		// compute for each slot group only matches its group; sum across pieces should be 4 per matching slot
		check(failures, total, near(totalArmor, 4.0), "green radiance full set armor points should total 4, got " + totalArmor);

		// 自然之剑
		ItemStack sword = new ItemStack(AozheItems.NATURE_SWORD);
		check(failures, total, sword.getMaxDamage() == 870, "nature sword durability should be 870");
		check(failures, total, near(NatureSwordItem.NATURE_DAMAGE, 6.0) && near(NatureSwordItem.HEAL_CHANCE, 0.0005) && near(NatureSwordItem.HEAL_RATIO, 0.10), "nature sword 6 damage / 0.05% heal 10%");
		var swordMods = sword.get(DataComponents.ATTRIBUTE_MODIFIERS);
		double swordDamageMod = swordMods == null ? 0.0 : swordMods.compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
		double swordSpeedMod = swordMods == null ? 0.0 : swordMods.compute(Attributes.ATTACK_SPEED, 0.0, EquipmentSlot.MAINHAND);
		check(failures, total, near(swordDamageMod, 5.0) && near(1.0 + swordDamageMod, 6.0) && near(swordSpeedMod, -2.4),
				"nature sword must set total vanilla ATTACK_DAMAGE to 6 (modifier +5 over player base 1) and keep vanilla sword attack speed (-2.4 -> 1.6/s), got modifier="
						+ swordDamageMod + " speed=" + swordSpeedMod);
		check(failures, total, AozheItems.NATURE_CORE != null, "nature core registered");

		// 自然爆
		NatureBurstSpell burst = (NatureBurstSpell) SpellRegistry.get(NatureBurstSpell.ID);
		check(failures, total, burst != null && near(burst.baseManaCost(), 33.0) && near(burst.baseChantTicks(), 10.0)
				&& near(burst.baseCooldownTicks(), 60.0) && burst.maxLevel() == Spell.INFINITE_LEVEL, "nature burst 0.5s / mana 33 / cooldown 3s / infinite levels");
		check(failures, total, near(NatureBurstSpell.BASE_DAMAGE, 15.0) && near(NatureBurstSpell.DAMAGE_CAP, 15_000_000_000.0)
				&& near(NatureBurstSpell.RANGE, 10.0) && near(NatureBurstSpell.RADIUS, 3.0), "nature burst 15 damage / 3 radius / 10 range / 15B cap");
		check(failures, total, near(NatureBurstSpell.computeDamage(0.0, null), 15.0), "nature burst base damage should be 15");
		CastRuntime huge = new CastRuntime(NatureBurstSpell.ID, "aozhe:nature", null, Set.of(), 1.0E20, 1.0, 1.0, 1.0, 1.0, 1.0, false, 0.0F, false, false, 0.0);
		check(failures, total, near(NatureBurstSpell.computeDamage(0.0, huge), 15_000_000_000.0), "nature burst damage must cap at 15 billion");
		check(failures, total, ElementRegistry.getSpellElement(NatureBurstSpell.ID) == AozheElement.NATURE, "nature burst classified as nature element");
		check(failures, total, SpellService.natureCoresNeeded(NatureBurstSpell.ID) == 1 && SpellService.iceCoresNeeded(NatureBurstSpell.ID) == 0, "nature burst upgrade requires 1 nature core");
		check(failures, total, SpellService.natureCoresNeeded(com.zeroday.aozhe.spell.RejuvenationSpell.ID) == 1, "existing nature spells also require nature core for upgrades");

		// 自然精灵数值/抗性/克制
		check(failures, total, near(NatureSpiritEntity.MAX_HEALTH, 60.0) && near(NatureOrbManager.SPIRIT_ORB_DAMAGE, 6.0)
				&& near(NatureOrbManager.SPIRIT_ORB_RADIUS, 1.5) && NatureOrbManager.SPIRIT_ATTACK_COOLDOWN_TICKS == 40, "nature spirit 60 HP / 6 damage / 2s cooldown");
		check(failures, total, near(NatureSpiritEntity.NATURE_CORE_DROP_CHANCE, 0.005) && near(NatureSpiritEntity.NATURE_WAND_DROP_CHANCE, 0.00005)
				&& near(NatureSpiritEntity.GREEN_RADIANCE_DROP_CHANCE, 0.00005) && near(NatureSpiritEntity.NATURE_SWORD_DROP_CHANCE, 0.00005), "nature spirit drop chances 0.5% / 0.005% x3");
		check(failures, total, ElementRegistry.getDefaultEntityElement(AozheNatureEntities.NATURE_SPIRIT) == AozheElement.NATURE, "nature spirit default element nature");
		check(failures, total, ElementOpposition.multiplier(AozheElement.FIRE, AozheElement.METAL) > 1.49 && ElementOpposition.multiplier(AozheElement.METAL, AozheElement.FIRE) < 0.76, "opposition table sanity fire vs metal");
		if (source.getLevel() instanceof ServerLevel level) {
			NatureSpiritEntity spirit = new NatureSpiritEntity(AozheNatureEntities.NATURE_SPIRIT, level);
			var maxHealth = spirit.getAttribute(Attributes.MAX_HEALTH);
			check(failures, total, maxHealth != null && near(maxHealth.getValue(), 60.0), "nature spirit attribute max health should be 60");
			check(failures, total, near(ElementResistanceRegistry.getResistance(spirit, AozheElement.NATURE), 90.0)
					&& near(ElementResistanceRegistry.getResistance(spirit, AozheElement.ICE), -30.0)
					&& near(ElementResistanceRegistry.getResistance(spirit, AozheElement.FIRE), -80.0)
					&& near(ElementResistanceRegistry.getResistance(spirit, AozheElement.HELL), -80.0), "nature spirit resistances nature 90 / ice -30 / fire -80 / hell -80");
			check(failures, total, near(ElementResistanceRegistry.modifyDamage(spirit, AozheElement.NATURE, 6.0), 0.6)
					&& near(ElementResistanceRegistry.modifyDamage(spirit, AozheElement.ICE, 10.0), 13.0)
					&& near(ElementResistanceRegistry.modifyDamage(spirit, AozheElement.FIRE, 10.0), 18.0)
					&& near(ElementResistanceRegistry.modifyDamage(spirit, AozheElement.HELL, 10.0), 18.0), "nature spirit effective damage: nature 10% / ice 130% / fire 180% / hell 180%");
			IceDemonEntity iceDemon = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			check(failures, total, near(ElementResistanceRegistry.getResistance(iceDemon, AozheElement.FIRE), -70.0)
					&& near(ElementResistanceRegistry.getResistance(iceDemon, AozheElement.HELL), -70.0), "ice demon fire/hell resistance -70% preserved");
			check(failures, total, near(ElementResistanceRegistry.modifyDamage(iceDemon, AozheElement.FIRE, 10.0), 17.0)
					&& near(ElementResistanceRegistry.modifyDamage(iceDemon, AozheElement.HELL, 10.0), 17.0), "ice demon effective fire 1.70x / hell 1.70x (fire does not counter ice in table)");
			// 被攻击反击：首次受击生成 1 枚追踪绿球；2 秒冷却内再次受击不生成
			NatureSpiritEntity reactive = new NatureSpiritEntity(AozheNatureEntities.NATURE_SPIRIT, level);
			net.minecraft.world.phys.Vec3 reactivePos = source.getPosition();
			if (source.getPlayer() == null) {
				// 专用服务器控制台原点不一定是已加载区块；测试实体放在世界出生点（spawn chunks）。
				net.minecraft.core.BlockPos spawn = level.getRespawnData().pos();
				reactivePos = new net.minecraft.world.phys.Vec3(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
			}
			reactive.setPos(reactivePos.x, reactivePos.y, reactivePos.z);
			IceDemonEntity attacker = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			attacker.setPos(reactive.getX() + 3.0, reactive.getY(), reactive.getZ());
			int before = NatureOrbManager.activeOrbCount();
			boolean firstHurt = reactive.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F);
			int afterFirst = NatureOrbManager.activeOrbCount();
			boolean orbIsNatureVfx = false;
			for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
				if (e instanceof com.zeroday.aozhe.entity.SpellVfxEntity vfx && vfx.getType() == com.zeroday.aozhe.entity.SpellVfxEntities.NATURE_ORB_VFX && vfx.syncedVfxStyle() == 0) {
					orbIsNatureVfx = true;
					break;
				}
			}
			NatureOrbManager.clearAll();
			check(failures, total, firstHurt && afterFirst - before == 1 && orbIsNatureVfx, "hurt nature spirit should launch exactly one green orb VFX (before=" + before + " after=" + afterFirst + ")");
			// 回归：自然爆小球爆炸命中自然精灵 → 精灵受击反击立刻生成新球，旧实现迭代 ORBS 时 add 触发 ConcurrentModificationException 导致服务端崩溃。
			NatureOrbManager.clearAll();
			net.minecraft.core.BlockPos spawnPos = level.getRespawnData().pos();
			level.getChunkAt(spawnPos);
			double sx = spawnPos.getX() + 0.5;
			double sy = spawnPos.getY() + 1.0;
			double sz = spawnPos.getZ() + 0.5;
			NatureSpiritEntity burstTarget = new NatureSpiritEntity(AozheNatureEntities.NATURE_SPIRIT, level);
			burstTarget.setPos(sx, sy, sz);
			boolean burstTargetAdded = level.addFreshEntity(burstTarget);
			net.minecraft.server.level.ServerPlayer fakeCaster = new net.minecraft.server.level.ServerPlayer(level.getServer(), level,
					new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "aozhe_selftest"),
					net.minecraft.server.level.ClientInformation.createDefault());
			int orbsBeforeBurst = NatureOrbManager.activeOrbCount();
			NatureOrbManager.spawnPlayerOrb(level, fakeCaster, new net.minecraft.world.phys.Vec3(sx - 0.5, sy + 0.5, sz),
					new net.minecraft.world.phys.Vec3(1.0, 0.0, 0.0), 15.0, null);
			RuntimeException burstError = null;
			try {
				NatureOrbManager.tick(level.getServer());
			} catch (RuntimeException ex) {
				burstError = ex;
			}
			int orbsAfterBurst = NatureOrbManager.activeOrbCount();
			check(failures, total, burstError == null && burstTargetAdded && orbsBeforeBurst == 0 && orbsAfterBurst >= 1,
					"nature burst hitting nature spirit must not crash when spirit counterattack spawns a new orb (error=" + burstError + " orbs=" + orbsAfterBurst + ")");
			NatureOrbManager.clearAll();
			burstTarget.discard();
			check(failures, total, reactive.getMaxHealth() == 60.0F, "instantiated nature spirit max health should be 60");
			// 目标判定：玩家法术不再要求 Enemy；中立自然精灵可被自动索敌与范围法术命中
			com.zeroday.aozhe.spell.SpellTargeting.isPlayerSpellTarget(source.getPlayer() == null ? null : source.getPlayer().getUUID(), reactive);
			check(failures, total, com.zeroday.aozhe.spell.SpellTargeting.isPlayerSpellTarget((java.util.UUID) null, reactive), "player spell targeting must accept neutral Nature Spirit");
			IceDemonEntity casterDummy = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			casterDummy.setPos(0.0, 64.0, 0.0);
			NatureSpiritEntity nearNeutral = new NatureSpiritEntity(AozheNatureEntities.NATURE_SPIRIT, level);
			nearNeutral.setPos(3.0, 64.0, 0.0);
			IceDemonEntity farHostile = new IceDemonEntity(AozheIceDemonEntities.ICE_DEMON, level);
			farHostile.setPos(8.0, 64.0, 0.0);
			check(failures, total, com.zeroday.aozhe.spell.FallingIceSpell.pickTarget(casterDummy, List.of(farHostile, nearNeutral)) == farHostile, "falling ice auto target should prefer Enemy when present");
			check(failures, total, com.zeroday.aozhe.spell.FallingIceSpell.pickTarget(casterDummy, List.of(nearNeutral)) == nearNeutral, "falling ice must target neutral Nature Spirit when no Enemy is present");
			check(failures, total, com.zeroday.aozhe.spell.FallingIceSpell.pickTarget(nearNeutral, List.of(nearNeutral, farHostile)) == farHostile, "falling ice must never target the caster");
		}
		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
