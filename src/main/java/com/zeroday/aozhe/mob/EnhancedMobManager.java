package com.zeroday.aozhe.mob;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheMobLeveling;
import com.zeroday.aozhe.item.SkillBookItem;
import com.zeroday.aozhe.spell.Spell;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.spell.SpellVisuals;
import com.zeroday.aozhe.spell.ThunderSpell;
import com.zeroday.aozhe.spell.PaladinShieldManager;
import com.zeroday.aozhe.spell.IceHammerManager;
import com.zeroday.aozhe.spell.VineFieldManager;
import com.zeroday.aozhe.spell.ThornsSkinManager;
import com.zeroday.aozhe.spell.WindStepManager;
import com.zeroday.aozhe.spell.FireOilManager;
import com.zeroday.aozhe.spell.StoneWallManager;
import com.zeroday.aozhe.spell.PurifySpell;
import com.zeroday.aozhe.spell.ShockArrowSpell;
import com.zeroday.aozhe.spell.FrostTrapManager;
import com.zeroday.aozhe.spell.ThunderSpearSpell;
import com.zeroday.aozhe.spell.MirrorShieldManager;
import com.zeroday.aozhe.spell.InsightEyeSpell;
import com.zeroday.aozhe.spell.FrostArmorManager;
import com.zeroday.aozhe.spell.ShadowStepSpell;
import com.zeroday.aozhe.spell.TauntBannerSpell;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandQuality;
import com.zeroday.aozhe.wand.WandService;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 强化怪物：野外生成时约 5% 的敌对非 Boss 怪物携带随机法杖与随机技能。
 * 法杖品质按掉落权重表；法杖等级在 [怪物等级-10, 怪物等级] 内随机，史诗及以上高品质强制等同怪物等级。
 * 会用剑刃攻击 20 格内的玩家或村民，低血且会复春时自愈。死亡掉落：法杖 0.2%，技能书 0.02%。
 */
public final class EnhancedMobManager {
	public static final double ENHANCED_SPAWN_CHANCE = 0.05;
	public static final double WAND_DROP_CHANCE = 0.002;
	public static final double SKILL_BOOK_DROP_CHANCE = 0.0002;
	private static final String BLADE_ID = "aozhe:blade";
	private static final String REJUVENATION_ID = "aozhe:rejuvenation";
	private static final String THUNDER_ID = "aozhe:thunder";
	private static final String PALADIN_ID = "aozhe:paladin_shield";
	private static final String ICE_HAMMER_ID = "aozhe:ice_hammer";
	private static final String VINES_ID = "aozhe:vines";
	private static final String THORNS_ID = "aozhe:thorns_skin";
	private static final String WIND_STEP_ID = "aozhe:wind_step";
	private static final String FIRE_OIL_ID = "aozhe:fire_oil";
	private static final String STONE_WALL_ID = "aozhe:stone_wall";
	private static final String PURIFY_ID = "aozhe:purify";
	private static final String SHOCK_ARROW_ID = "aozhe:shock_arrow";
	private static final String FROST_TRAP_ID = "aozhe:frost_trap";
	private static final String THUNDER_SPEAR_ID = "aozhe:thunder_spear";
	private static final String MIRROR_REFLECTION_ID = "aozhe:mirror_reflection";
	private static final String INSIGHT_EYE_ID = "aozhe:insight_eye";
	private static final String FROST_ARMOR_ID = "aozhe:frost_armor";
	private static final String SHADOW_STEP_ID = "aozhe:shadow_step";
	private static final String TAUNT_BANNER_ID = "aozhe:taunt_banner";
	public static final double THUNDER_CARRY_CHANCE = 0.0005;
	public static final double PALADIN_CARRY_CHANCE = 0.000005;
	public static final double ICE_HAMMER_CARRY_CHANCE = 0.00005;
	public static final double VINES_CARRY_CHANCE = 0.0008;
	public static final double THORNS_CARRY_CHANCE = 0.0007;
	public static final double WIND_STEP_CARRY_CHANCE = 0.0008;
	public static final double FIRE_OIL_CARRY_CHANCE = 0.0006;
	public static final double STONE_WALL_CARRY_CHANCE = 0.0005;
	public static final double PURIFY_CARRY_CHANCE = 0.0007;
	public static final double SHOCK_ARROW_CARRY_CHANCE = 0.00004;
	public static final double FROST_TRAP_CARRY_CHANCE = 0.00002;
	public static final double THUNDER_SPEAR_CARRY_CHANCE = 0.000001;
	public static final double MIRROR_REFLECTION_CARRY_CHANCE = 0.000008;
	public static final double INSIGHT_EYE_CARRY_CHANCE = 0.0005;
	public static final double FROST_ARMOR_CARRY_CHANCE = 0.000018;
	public static final double SHADOW_STEP_CARRY_CHANCE = 0.000009;
	public static final double TAUNT_BANNER_CARRY_CHANCE = 0.000012;
	private static final Map<UUID, Integer> CAST_COOLDOWNS = new HashMap<>();

	private EnhancedMobManager() {
	}

	private static boolean hasHarmfulEffect(Mob mob) {
		for (net.minecraft.world.effect.MobEffectInstance instance : mob.getActiveEffects()) {
			if (instance.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) {
				return true;
			}
		}
		return false;
	}

	public static void tryEnhanceOnSpawn(Mob mob, ServerLevel level) {
		if (!canBeEnhanced(mob)) {
			return;
		}
		RandomSource random = mob.getRandom();
		if (random.nextDouble() >= ENHANCED_SPAWN_CHANCE) {
			return;
		}
		enhance(mob, level);
	}

	public static boolean canBeEnhanced(Mob mob) {
		return isAllowedMob(mob) && mob instanceof Enemy && !AozheMobLeveling.isBoss(mob.getType())
				&& !AozheAttachments.isEnhancedMob(mob)
				&& !(mob.getMainHandItem().getItem() instanceof WandItem);
	}

	/** 只有僵尸类与骷髅类可以持法杖；蜘蛛、苦力怕等其它怪物一律不强化。 */
	public static boolean isAllowedMob(Mob mob) {
		if (mob instanceof ZombieVillager || mob instanceof WitherSkeleton) {
			return false;
		}
		return mob instanceof Zombie || mob instanceof AbstractSkeleton;
	}

	/** 清理旧版本已经给蜘蛛等非僵尸/骷髅怪物装上的法杖。 */
	public static void sanitize(Mob mob) {
		if (!AozheAttachments.isEnhancedMob(mob) || isAllowedMob(mob)) {
			return;
		}
		if (mob.getMainHandItem().getItem() instanceof WandItem) {
			mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			mob.setDropChance(EquipmentSlot.MAINHAND, 0.02F);
		}
		AozheAttachments.setEnhancedMob(mob, false);
		CAST_COOLDOWNS.remove(mob.getUUID());
	}

	/** 立即强化指定怪物：装备随机法杖（等级/品质按规则）与随机技能。 */
	public static boolean enhance(Mob mob, ServerLevel level) {
		if (!canBeEnhanced(mob)) {
			return false;
		}
		RandomSource random = mob.getRandom();
		int mobLevel = Math.max(1, AozheMobLeveling.getOrAssignLevel(mob, level));
		WandQuality quality = WandQuality.rollWeighted(random);
		int wandLevel;
		if (quality.tier() >= WandQuality.EPIC.tier()) {
			wandLevel = mobLevel;
		} else {
			int minLevel = Math.max(1, mobLevel - 10);
			wandLevel = minLevel + random.nextInt(Math.max(1, mobLevel - minLevel + 1));
		}
		// 强化怪物手持法杖池：常规法杖 wand_01~20 与特殊法杖【极冰法杖】；极冰法杖占 1%（独立判定）
		boolean specialIceWand = random.nextDouble() < 0.01;
		ItemStack wandStack;
		if (specialIceWand) {
			wandStack = WandService.createIceWand(quality, wandLevel, random);
		} else {
			int kind = 1 + random.nextInt(20);
			wandStack = WandService.createStack(kind, quality, wandLevel, random);
		}
		WandData data = WandComponents.getOrDefault(wandStack);
		List<Spell> spells = new ArrayList<>(SpellRegistry.all());
		spells.removeIf(spell -> !spell.canBeMobCarried());
		if (!spells.isEmpty()) {
			int slots = data.slotCount();
			int installCount = Math.min(slots, 1 + random.nextInt(3));
			for (int i = 0; i < installCount; i++) {
				Spell spell = spells.get(random.nextInt(spells.size()));
				data = data.withInstalledSpell(i, spell.id().toString());
			}
			boolean hasBlade = false;
			for (int i = 0; i < data.slotCount(); i++) {
				if (BLADE_ID.equals(data.installedAt(i))) {
					hasBlade = true;
					break;
				}
			}
			if (!hasBlade) {
				data = data.withInstalledSpell(0, BLADE_ID);
			}
			// 爆雷：强化怪携带概率 0.05%
			if (random.nextDouble() < THUNDER_CARRY_CHANCE) {
				int thunderSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(thunderSlot, THUNDER_ID);
			}
			// 圣骑士盾：强化怪携带概率 0.0005%
			if (random.nextDouble() < PALADIN_CARRY_CHANCE) {
				int paladinSlot = data.slotCount() > 2 ? data.slotCount() - 2 : (data.slotCount() > 1 ? 1 : 0);
				data = data.withInstalledSpell(paladinSlot, PALADIN_ID);
			}
			// 冰锤：强化怪携带概率 0.005%
			if (random.nextDouble() < ICE_HAMMER_CARRY_CHANCE) {
				int iceSlot = data.slotCount() > 2 ? data.slotCount() - 1 : (data.slotCount() > 1 ? 1 : 0);
				data = data.withInstalledSpell(iceSlot, ICE_HAMMER_ID);
			}
			// 缠藤：强化怪携带概率 0.08%
			if (random.nextDouble() < VINES_CARRY_CHANCE) {
				int vineSlot = data.slotCount() > 2 ? data.slotCount() - 1 : (data.slotCount() > 1 ? 1 : 0);
				data = data.withInstalledSpell(vineSlot, VINES_ID);
			}
			// 荆棘皮：强化怪携带概率 0.07%
			if (random.nextDouble() < THORNS_CARRY_CHANCE) {
				int thornsSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(thornsSlot, THORNS_ID);
			}
			// 疾风步：强化怪携带概率 0.08%
			if (random.nextDouble() < WIND_STEP_CARRY_CHANCE) {
				int windSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(windSlot, WIND_STEP_ID);
			}
			// 火油瓶：强化怪携带概率 0.06%
			if (random.nextDouble() < FIRE_OIL_CARRY_CHANCE) {
				int fireSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(fireSlot, FIRE_OIL_ID);
			}
			// 石墙：强化怪携带概率 0.05%
			if (random.nextDouble() < STONE_WALL_CARRY_CHANCE) {
				int wallSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(wallSlot, STONE_WALL_ID);
			}
			// 净化：强化怪携带概率 0.07%
			if (random.nextDouble() < PURIFY_CARRY_CHANCE) {
				int purifySlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(purifySlot, PURIFY_ID);
			}
			// 震荡箭：强化怪携带概率 0.004%
			if (random.nextDouble() < SHOCK_ARROW_CARRY_CHANCE) {
				int arrowSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(arrowSlot, SHOCK_ARROW_ID);
			}
			// 冰霜陷阱：强化怪携带概率 0.002%
			if (random.nextDouble() < FROST_TRAP_CARRY_CHANCE) {
				int trapSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(trapSlot, FROST_TRAP_ID);
			}
			// 雷矛：强化怪携带概率 0.0001%
			if (random.nextDouble() < THUNDER_SPEAR_CARRY_CHANCE) {
				int spearSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(spearSlot, THUNDER_SPEAR_ID);
			}
			// 镜面反射：强化怪携带概率 0.0008%
			if (random.nextDouble() < MIRROR_REFLECTION_CARRY_CHANCE) {
				int mirrorSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(mirrorSlot, MIRROR_REFLECTION_ID);
			}
			// 洞察之眼：强化怪携带概率 0.05%
			if (random.nextDouble() < INSIGHT_EYE_CARRY_CHANCE) {
				int eyeSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(eyeSlot, INSIGHT_EYE_ID);
			}
			// 寒霜护甲：强化怪携带概率 0.0018%
			if (random.nextDouble() < FROST_ARMOR_CARRY_CHANCE) {
				int armorSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(armorSlot, FROST_ARMOR_ID);
			}
			// 暗影步：强化怪携带概率 0.0009%
			if (random.nextDouble() < SHADOW_STEP_CARRY_CHANCE) {
				int stepSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(stepSlot, SHADOW_STEP_ID);
			}
			// 嘲讽旗：强化怪携带概率 0.0012%
			if (random.nextDouble() < TAUNT_BANNER_CARRY_CHANCE) {
				int bannerSlot = data.slotCount() > 1 ? data.slotCount() - 1 : 0;
				data = data.withInstalledSpell(bannerSlot, TAUNT_BANNER_ID);
			}
		}
		WandComponents.set(wandStack, data);
		mob.setItemSlot(EquipmentSlot.MAINHAND, wandStack);
		mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
		mob.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
		AozheAttachments.setEnhancedMob(mob, true);
		return true;
	}

	public static int forceEnhance(ServerLevel level, Player source, double radius) {
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, source.getBoundingBox().inflate(radius), EnhancedMobManager::canBeEnhanced);
		int count = 0;
		for (Mob mob : mobs) {
			if (enhance(mob, level)) {
				count++;
			}
		}
		return count;
	}

	public static void tick(MinecraftServer server) {
		if (!CAST_COOLDOWNS.isEmpty()) {
			CAST_COOLDOWNS.entrySet().removeIf(entry -> entry.getValue() <= 1);
			for (Map.Entry<UUID, Integer> entry : CAST_COOLDOWNS.entrySet()) {
				entry.setValue(entry.getValue() - 1);
			}
		}
		Set<UUID> seen = new HashSet<>();
		for (ServerLevel level : server.getAllLevels()) {
			for (ServerPlayer player : level.players()) {
				if (!player.isAlive()) {
					continue;
				}
				// 观察者即使在创造/旁观模式，也要驱动其附近的强化怪（目标筛选会排除创造/旁观玩家）
				List<Mob> mobs = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(24.0),
						mob -> mob.isAlive() && mob.getMainHandItem().getItem() instanceof WandItem);
				for (Mob mob : mobs) {
					if (!seen.add(mob.getUUID()) || !AozheAttachments.isEnhancedMob(mob)) {
						continue;
					}
					tickMob(level, mob);
				}
			}
		}
	}

	private static void tickMob(ServerLevel level, Mob mob) {
		if (!isAllowedMob(mob)) {
			AozheAttachments.setEnhancedMob(mob, false);
			CAST_COOLDOWNS.remove(mob.getUUID());
			return;
		}
		if (CAST_COOLDOWNS.getOrDefault(mob.getUUID(), 0) > 0) {
			return;
		}
		if (com.zeroday.aozhe.spell.FlashTrapManager.isBlinded(mob)) {
			return;
		}
		ItemStack wandStack = mob.getMainHandItem();
		if (!(wandStack.getItem() instanceof WandItem)) {
			return;
		}
		WandData data = WandComponents.getOrDefault(wandStack);
		List<String> installed = new ArrayList<>();
		for (int i = 0; i < data.slotCount(); i++) {
			String raw = data.installedAt(i);
			if (raw != null && !raw.isEmpty()) {
				installed.add(raw);
			}
		}
		if (installed.isEmpty()) {
			return;
		}
		int mobLevel = Math.max(1, AozheMobLeveling.getOrAssignLevel(mob, level));
		if (installed.contains(PALADIN_ID) && !PaladinShieldManager.isActive(mob) && mob.getRandom().nextBoolean()) {
			PaladinShieldManager.activate(mob, PaladinShieldManager.DURATION_TICKS, PaladinShieldManager.DEATH_BLOCKS);
			CAST_COOLDOWNS.put(mob.getUUID(), 700 + mob.getRandom().nextInt(200));
			return;
		}
		if (mob.getHealth() < mob.getMaxHealth() * 0.6F && installed.contains(REJUVENATION_ID)) {
			mob.heal((float) (mob.getMaxHealth() * 0.12));
			SpellVisuals.healMob(level, mob);
			CAST_COOLDOWNS.put(mob.getUUID(), 80);
			return;
		}
		LivingEntity target = findTarget(level, mob, 20.0);
		if (target == null) {
			return;
		}
		boolean canThunder = installed.contains(THUNDER_ID) && mob.distanceToSqr(target) <= ThunderSpell.RANGE * ThunderSpell.RANGE;
		if (canThunder && (!installed.contains(BLADE_ID) || mob.getRandom().nextBoolean())) {
			castMobThunder(level, mob, target, mobLevel, data);
			CAST_COOLDOWNS.put(mob.getUUID(), 110 + mob.getRandom().nextInt(40));
			return;
		}
		if (installed.contains(ICE_HAMMER_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			IceHammerManager.cast(mob);
			CAST_COOLDOWNS.put(mob.getUUID(), 900 + mob.getRandom().nextInt(300));
			return;
		}
		if (installed.contains(VINES_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			double perTick = Math.min(VineFieldManager.PER_TICK_DAMAGE_CAP, 1.0 + mobLevel * 0.06 + data.level() * 0.01);
			VineFieldManager.cast(mob, VineFieldManager.BASE_SLOW_PERCENT, perTick);
			CAST_COOLDOWNS.put(mob.getUUID(), 280 + mob.getRandom().nextInt(120));
			return;
		}
		if (installed.contains(THORNS_ID) && !ThornsSkinManager.isActive(mob) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			ThornsSkinManager.activate(mob, ThornsSkinManager.BASE_REFLECT_PERCENT, ThornsSkinManager.DURATION_TICKS);
			CAST_COOLDOWNS.put(mob.getUUID(), 300 + mob.getRandom().nextInt(150));
			return;
		}
		if (installed.contains(WIND_STEP_ID) && !WindStepManager.isActive(mob) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			WindStepManager.activate(mob, WindStepManager.BASE_SPEED_PERCENT, WindStepManager.DURATION_TICKS);
			CAST_COOLDOWNS.put(mob.getUUID(), 300 + mob.getRandom().nextInt(150));
			return;
		}
		if (installed.contains(FIRE_OIL_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			Vec3 aim = target.position().subtract(mob.position());
			double perTick = Math.min(FireOilManager.PER_TICK_DAMAGE_CAP, 3.0 * (1.0 + mobLevel * 0.06 + data.level() * 0.01));
			FireOilManager.cast(mob, aim, perTick);
			CAST_COOLDOWNS.put(mob.getUUID(), 400 + mob.getRandom().nextInt(200));
			return;
		}
		if (installed.contains(STONE_WALL_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			StoneWallManager.cast(mob, StoneWallManager.BASE_DURATION_TICKS);
			CAST_COOLDOWNS.put(mob.getUUID(), 700 + mob.getRandom().nextInt(400));
			return;
		}
		if (installed.contains(PURIFY_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0
				&& (mob.getHealth() < mob.getMaxHealth() || hasHarmfulEffect(mob))) {
			PurifySpell.applyToLiving(mob, PurifySpell.BASE_HEAL_PERCENT, PurifySpell.BASE_CLEAR);
			if (mob.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
				com.zeroday.aozhe.spell.SpellVisuals.healMob(serverLevel, mob);
			}
			CAST_COOLDOWNS.put(mob.getUUID(), 300 + mob.getRandom().nextInt(200));
			return;
		}
		if (installed.contains(SHOCK_ARROW_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			net.minecraft.world.phys.Vec3 eye = mob.getEyePosition();
			net.minecraft.world.phys.Vec3 dir = target.getEyePosition().subtract(eye);
			if (dir.lengthSqr() > 1.0E-6) {
				dir = dir.normalize();
				double arrowDamage = Math.min(ShockArrowSpell.DAMAGE_CAP, 80.0 * (1.0 + mobLevel * 0.05 + data.level() * 0.02));
				com.zeroday.aozhe.spell.SpellVisuals.shockArrowCastForMob(level, mob, eye.add(dir.scale(1.2)), dir, arrowDamage, 1.0);
				CAST_COOLDOWNS.put(mob.getUUID(), 240 + mob.getRandom().nextInt(160));
			}
			return;
		}
		if (installed.contains(FROST_TRAP_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			FrostTrapManager.place(mob);
			CAST_COOLDOWNS.put(mob.getUUID(), 1200 + mob.getRandom().nextInt(600));
			return;
		}
		if (installed.contains(THUNDER_SPEAR_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			net.minecraft.world.phys.Vec3 eye = mob.getEyePosition();
			net.minecraft.world.phys.Vec3 dir = target.getEyePosition().subtract(eye);
			if (dir.lengthSqr() > 1.0E-6) {
				dir = dir.normalize();
				double scale = 1.0 + mobLevel * 0.05 + data.level() * 0.02;
				double spearDamage = ThunderSpearSpell.BASE_SPEAR_DAMAGE * scale;
				double chainDamage = ThunderSpearSpell.BASE_CHAIN_DAMAGE * scale;
				com.zeroday.aozhe.spell.SpellVisuals.thunderSpearCastForMob(level, mob, eye.add(dir.scale(1.2)), dir,
						spearDamage, chainDamage, 1.0);
				CAST_COOLDOWNS.put(mob.getUUID(), 1800 + mob.getRandom().nextInt(600));
			}
			return;
		}
		if (installed.contains(MIRROR_REFLECTION_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0
				&& !MirrorShieldManager.hasShield(mob)) {
			MirrorShieldManager.activate(mob, MirrorShieldManager.DURATION_TICKS);
			CAST_COOLDOWNS.put(mob.getUUID(), 1800 + mob.getRandom().nextInt(600));
			return;
		}
		if (installed.contains(INSIGHT_EYE_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			com.zeroday.aozhe.spell.SpellVisuals.insightEye(level, mob.getEyePosition());
			CAST_COOLDOWNS.put(mob.getUUID(), 600 + mob.getRandom().nextInt(300));
			return;
		}
		if (installed.contains(FROST_ARMOR_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0
				&& !FrostArmorManager.hasArmor(mob)) {
			FrostArmorManager.activate(mob, FrostArmorManager.DURATION_TICKS);
			CAST_COOLDOWNS.put(mob.getUUID(), 1200 + mob.getRandom().nextInt(600));
			return;
		}
		if (installed.contains(SHADOW_STEP_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			net.minecraft.world.phys.Vec3 dir = target.position().subtract(mob.position());
			if (ShadowStepSpell.castForMob(mob, dir.x, dir.z)) {
				CAST_COOLDOWNS.put(mob.getUUID(), 1800 + mob.getRandom().nextInt(600));
			}
			return;
		}
		if (installed.contains(TAUNT_BANNER_ID) && mob.distanceToSqr(target) <= 400.0 && mob.getRandom().nextInt(3) == 0) {
			double bannerDamage = TauntBannerSpell.BASE_BREAK_DAMAGE * (1.0 + mobLevel * 0.05 + data.level() * 0.02);
			TauntBannerSpell.place(mob, mob, false, bannerDamage);
			CAST_COOLDOWNS.put(mob.getUUID(), 1200 + mob.getRandom().nextInt(600));
			return;
		}
		if (!installed.contains(BLADE_ID)) {
			return;
		}
		Vec3 eye = mob.getEyePosition();
		Vec3 aim = target.getEyePosition().subtract(eye);
		if (aim.lengthSqr() < 1.0E-6) {
			return;
		}
		Vec3 dir = aim.normalize();
		double damage = Math.min(5000.0, 4.0 + mobLevel * 1.0 + data.level() * 0.5);
		double speedMultiplier = 1.0 + Math.min(0.5, data.level() * 0.005);
		SpellVisuals.bladeCastForMob(level, mob, eye.add(dir.scale(1.2)), dir, damage, speedMultiplier);
		int baseCooldown = 50 + mob.getRandom().nextInt(30);
		// 法杖等级越高施法越快一点
		int cooldown = Math.max(30, (int) Math.round(baseCooldown * (1.0 - Math.min(0.35, data.level() * 0.004))));
		CAST_COOLDOWNS.put(mob.getUUID(), cooldown);
	}

	/** 副手/主手都不能选；优先最近的玩家或村民，排除创造与旁观玩家。 */
	private static LivingEntity findTarget(ServerLevel level, Mob mob, double radius) {
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(radius),
				entity -> entity != mob && entity.isAlive() && !entity.isSpectator() && isValidSpellTarget(mob, entity));
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity candidate : candidates) {
			if (candidate == mob.getVehicle() || mob.isPassengerOfSameVehicle(candidate)) {
				continue;
			}
			double dist = candidate.distanceToSqr(mob);
			if (dist < bestDist) {
				bestDist = dist;
				best = candidate;
			}
		}
		return best;
	}

	private static boolean isValidSpellTarget(Mob mob, LivingEntity entity) {
		if (entity instanceof ServerPlayer player) {
			return !player.isCreative() && !player.isSpectator();
		}
		// 只有僵尸会主动用法杖攻击村民；骷髅只攻击玩家
		return mob instanceof Zombie && entity instanceof AbstractVillager;
	}

	/** 强化怪施放爆雷：前方扇形 10 格内玩家（僵尸额外含村民）受雷伤害 + 落地小范围爆炸。 */
	private static void castMobThunder(ServerLevel level, Mob mob, LivingEntity aim, int mobLevel, WandData data) {
		Vec3 eye = mob.getEyePosition();
		Vec3 toAim = aim.position().subtract(mob.position());
		Vec3 forward = new Vec3(toAim.x, 0.0, toAim.z);
		if (forward.lengthSqr() < 1.0E-6) {
			return;
		}
		forward = forward.normalize();
		double cosHalf = Math.cos(Math.toRadians(ThunderSpell.HALF_ANGLE_DEGREES));
		double scale = 1.0 + mobLevel * 0.06 + data.level() * 0.01;
		double thunderDamage = Math.min(ThunderSpell.DAMAGE_CAP, 20.0 * scale);
		double explosionDamage = Math.min(ThunderSpell.DAMAGE_CAP, 15.0 * scale);
		DamageSource thunderSource = level.damageSources().indirectMagic(mob, mob);
		DamageSource explosionSource = level.damageSources().explosion(mob, mob);
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(ThunderSpell.RANGE + 1.0),
				entity -> entity != mob && entity.isAlive() && !entity.isSpectator() && isValidMobThunderTarget(mob, entity));
		List<LivingEntity> primary = new ArrayList<>();
		for (LivingEntity entity : candidates) {
			double dx = entity.getX() - mob.getX();
			double dz = entity.getZ() - mob.getZ();
			if (Math.abs(entity.getY() - mob.getY()) > 10.0) {
				continue;
			}
			double horizontal = Math.sqrt(dx * dx + dz * dz);
			if (horizontal > ThunderSpell.RANGE) {
				continue;
			}
			if (horizontal < 0.05 || (dx * forward.x + dz * forward.z) / horizontal >= cosHalf) {
				primary.add(entity);
			}
		}
		for (LivingEntity entity : primary) {
			entity.hurtServer(level, thunderSource, (float) thunderDamage);
			SpellVisuals.bladeHit(level, entity.position().add(0.0, 0.8, 0.0));
			SpellVisuals.thunderStrike(level, entity.position());
			level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.7F, 1.0F);
		}
		Set<UUID> exploded = new HashSet<>();
		for (LivingEntity center : primary) {
			List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class,
					center.getBoundingBox().inflate(ThunderSpell.EXPLOSION_RADIUS),
					entity -> entity != mob && entity.isAlive() && !entity.isSpectator()
							&& isValidMobThunderTarget(mob, entity)
							&& entity.distanceToSqr(center) <= ThunderSpell.EXPLOSION_RADIUS * ThunderSpell.EXPLOSION_RADIUS);
			for (LivingEntity entity : nearby) {
				if (exploded.add(entity.getUUID())) {
					entity.hurtServer(level, explosionSource, (float) explosionDamage);
					SpellVisuals.bladeHit(level, entity.position().add(0.0, 0.5, 0.0));
				}
			}
		}
		level.playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 0.85F, 1.0F);
	}

	private static boolean isValidMobThunderTarget(Mob mob, LivingEntity entity) {
		if (entity instanceof ServerPlayer player) {
			return !player.isCreative() && !player.isSpectator();
		}
		return mob instanceof Zombie && entity instanceof AbstractVillager;
	}

	public static void onDeath(LivingEntity entity, ServerLevel level) {
		if (!(entity instanceof Mob mob)) {
			return;
		}
		CAST_COOLDOWNS.remove(mob.getUUID());
		boolean enhanced = AozheAttachments.isEnhancedMob(mob);
		ItemStack wandStack = mob.getMainHandItem();
		boolean hasWand = wandStack.getItem() instanceof WandItem;
		if (!enhanced && !hasWand) {
			return;
		}
		RandomSource random = mob.getRandom();
		if (hasWand && random.nextDouble() < WAND_DROP_CHANCE) {
			ItemStack droppedWand = wandStack.copy();
			// 特殊法杖【极冰法杖】掉落时保证带有落冰槽位与冰冰冰词条
			if (droppedWand.getItem() instanceof WandItem wandItem
					&& wandItem.kind() == com.zeroday.aozhe.registry.AozheWands.ICE_WAND_KIND) {
				WandData wd = WandComponents.getOrDefault(droppedWand);
				boolean hasFallingIce = false;
				for (int i = 0; i < wd.slotCount(); i++) {
					if (com.zeroday.aozhe.spell.FallingIceSpell.ID.toString().equals(wd.installedAt(i))) {
						hasFallingIce = true;
						break;
					}
				}
				if (!hasFallingIce) {
					wd = wd.withInstalledSpell(Math.max(0, wd.slotCount() - 1),
							com.zeroday.aozhe.spell.FallingIceSpell.ID.toString());
					WandComponents.set(droppedWand, wd);
				}
			}
			drop(level, mob, droppedWand);
		}
		if (random.nextDouble() < SKILL_BOOK_DROP_CHANCE) {
			List<Spell> spells = new ArrayList<>(SpellRegistry.all());
			spells.removeIf(spell -> spell.id().equals(com.zeroday.aozhe.spell.FlashTrapSpell.ID)
					|| spell.id().equals(com.zeroday.aozhe.spell.HolyCannonSpell.ID)
					|| spell.id().equals(com.zeroday.aozhe.spell.HolyBlessingSpell.ID)
					|| !spell.canBeMobCarried());
			if (!spells.isEmpty()) {
				Spell spell = spells.get(random.nextInt(spells.size()));
				WandQuality quality = SpellRegistry.maxQuality(spell.id());
				drop(level, mob, SkillBookItem.createStack(spell.id(), quality));
			}
		}
		// 稀有·傻瓜蛋：怪物携带概率 0.005%
		if (random.nextDouble() < 0.00005) {
			drop(level, mob, SkillBookItem.createStack(com.zeroday.aozhe.spell.FlashTrapSpell.ID, WandQuality.RARE));
		}
	}

	private static void drop(ServerLevel level, Mob mob, ItemStack stack) {
		ItemEntity item = new ItemEntity(level, mob.getX(), mob.getY() + 0.5, mob.getZ(), stack);
		item.setDefaultPickUpDelay();
		level.addFreshEntity(item);
	}
}
