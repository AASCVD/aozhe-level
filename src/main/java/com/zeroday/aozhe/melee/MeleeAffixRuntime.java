package com.zeroday.aozhe.melee;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.element.ElementResistanceRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 近战词条运行时：概率/冷却、伤害与状态效果、持续状态、被动属性与击杀成长。 */
public final class MeleeAffixRuntime {
	private static final Identifier EARTH_RESIST_ID = AozheMod.id("melee_earth_knockback_resist");
	private static final Identifier WIND_SPEED_ID = AozheMod.id("melee_wind_attack_speed");
	private static final Identifier ARMOR_BREAK_ID = AozheMod.id("melee_affix_armor_break");
	private static final Map<UUID, Map<Integer, Long>> COOLDOWNS = new HashMap<>();
	private static final Map<UUID, Long> WET_UNTIL = new HashMap<>();
	private static final Map<UUID, VulnEntry> ELEMENT_VULN = new HashMap<>();
	private static final Map<UUID, VulnEntry> ALL_VULN = new HashMap<>();
	private static final Map<UUID, ThornsEntry> THORNS = new HashMap<>();
	private static final Map<UUID, ArmorDebuff> ARMOR_DEBUFFS = new HashMap<>();
	private static final Map<UUID, List<AbsorbGrant>> ABSORB_GRANTS = new HashMap<>();
	private static final Map<UUID, String> LAST_ELEMENT = new HashMap<>();
	private static final Map<UUID, Long> RESONANCE_UNTIL = new HashMap<>();
	private static final Map<UUID, Long> RESONANCE_CD = new HashMap<>();

	private MeleeAffixRuntime() {
	}

	private record VulnEntry(String element, double percent, long expire) {}
	private record ThornsEntry(double amount, long expire) {}
	private record ArmorDebuff(LivingEntity entity, AttributeModifier modifier, long expire) {}
	private record AbsorbGrant(double amount, long expire) {}

	private static boolean undead(LivingEntity target) {
		return target.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD);
	}

	private static boolean isBoss(LivingEntity target) {
		return target instanceof WitherBoss || target instanceof EnderDragon;
	}

	private static boolean isWet(LivingEntity target, long now) {
		Long until = WET_UNTIL.get(target.getUUID());
		return until != null && now < until;
	}

	private static boolean conditionMatches(LivingEntity target, String condition, ServerPlayer attacker, long now) {
		return switch (condition) {
			case "slowed" -> target.hasEffect(MobEffects.SLOWNESS);
			case "burning" -> target.getRemainingFireTicks() > 0;
			case "wet" -> isWet(target, now);
			case "undead" -> undead(target);
			case "poisoned" -> target.hasEffect(MobEffects.POISON);
			case "armored" -> target.getAttributeValue(Attributes.ARMOR) > 0.0;
			case "low_hp_hell" -> attacker.getHealth() < attacker.getMaxHealth() * 0.3F;
			default -> false;
		};
	}

	/** 条件增伤（“对减速/燃烧/潮湿/亡灵/中毒/护甲目标+4%”），用于主攻击与元素伤害。 */
	public static double conditionalBonusPercent(MeleeWeaponData data, LivingEntity target, ServerPlayer attacker, long now) {
		double bonus = 0.0;
		for (int id : data.affixes) {
			MeleeAffix def = MeleeAffixes.byId(id);
			if (def != null && def.op == MeleeAffix.Op.CONDITION_DAMAGE && !"low_hp_hell".equals(def.condition)
					&& conditionMatches(target, def.condition, attacker, now)) {
				bonus += def.conditionPercent;
			}
		}
		return bonus;
	}

	/** 某元素伤害加成（百分比）：亲和/祝福/之怒 + 装备通用元素词条 + 地狱契约 + 元素共鸣buff。 */
	public static double elementBonusPercent(ServerPlayer attacker, MeleeWeaponData data, AozheElement element, long now) {
		double bonus = 0.0;
		for (int id : data.affixes) {
			MeleeAffix def = MeleeAffixes.byId(id);
			if (def == null) {
				continue;
			}
			if (def.op == MeleeAffix.Op.ELEMENT_BONUS
					&& (def.element == null || def.element == element)) {
				bonus += def.percent;
			}
			if (def.op == MeleeAffix.Op.CONDITION_DAMAGE && "low_hp_hell".equals(def.condition)
					&& element == AozheElement.HELL && attacker.getHealth() < attacker.getMaxHealth() * 0.3F) {
				bonus += def.conditionPercent;
			}
		}
		Long res = RESONANCE_UNTIL.get(attacker.getUUID());
		if (res != null && now < res) {
			bonus += 3.0;
		}
		return bonus;
	}

	public static double incomingVulnMultiplier(LivingEntity target, AozheElement element, long now) {
		double bonus = 0.0;
		VulnEntry all = ALL_VULN.get(target.getUUID());
		if (all != null && now < all.expire()) {
			bonus += all.percent();
		}
		VulnEntry specific = ELEMENT_VULN.get(target.getUUID());
		if (specific != null && now < specific.expire() && element != null && element.path().equals(specific.element())) {
			bonus += specific.percent();
		}
		return 1.0 + bonus / 100.0;
	}

	private static boolean cooldownReady(ServerPlayer player, MeleeAffix def, long now) {
		Map<Integer, Long> map = COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
		Long until = map.get(def.id);
		return until == null || now >= until;
	}

	private static void setCooldown(ServerPlayer player, MeleeAffix def, MeleeWeaponData data, long now) {
		double ticks = def.cooldownTicks();
		if (data.hasAffix(197)) {
			ticks *= 0.95;
		}
		COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).put(def.id, now + (long) Math.ceil(ticks));
	}

	private static void onElementTriggered(ServerPlayer player, MeleeWeaponData data, AozheElement elem, long now) {
		if (elem == null) {
			return;
		}
		UUID pid = player.getUUID();
		if (data.hasAffix(198)) {
			Long cd = RESONANCE_CD.get(pid);
			String last = LAST_ELEMENT.get(pid);
			if ((cd == null || now >= cd) && last != null && !last.equals(elem.path())) {
				RESONANCE_UNTIL.put(pid, now + 100);
				RESONANCE_CD.put(pid, now + 200);
			}
			LAST_ELEMENT.put(pid, elem.path());
		}
		MeleeAffix shield = MeleeAffixes.byId(199);
		if (data.hasAffix(199) && shield != null && cooldownReady(player, shield, now)) {
			setCooldown(player, shield, data, now);
			grantAbsorption(player, 2.0, 60);
		}
	}

	public static void grantAbsorption(ServerPlayer player, double amount, int ticks) {
		if (player == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), (float) amount));
		ABSORB_GRANTS.computeIfAbsent(player.getUUID(), k -> new ArrayList<>())
				.add(new AbsorbGrant(amount, level.getGameTime() + Math.max(1, ticks)));
	}

	public static void applyArmorBreak(LivingEntity target, double amount, int ticks, ServerLevel level) {
		if (target == null || amount <= 0 || ticks <= 0) {
			return;
		}
		AttributeInstance armor = target.getAttribute(Attributes.ARMOR);
		if (armor == null) {
			return;
		}
		ArmorDebuff old = ARMOR_DEBUFFS.remove(target.getUUID());
		if (old != null) {
			AttributeInstance inst = old.entity().getAttribute(Attributes.ARMOR);
			if (inst != null) {
				inst.removeModifier(old.modifier());
			}
		}
		AttributeModifier modifier = new AttributeModifier(ARMOR_BREAK_ID, -amount, AttributeModifier.Operation.ADD_VALUE);
		armor.addOrUpdateTransientModifier(modifier);
		ARMOR_DEBUFFS.put(target.getUUID(), new ArmorDebuff(target, modifier, level.getGameTime() + ticks));
	}

	private static void applyRootOrBossSlow(LivingEntity target, MeleeAffix def) {
		if (def.rootTicks > 0) {
			if (isBoss(target)) {
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Math.max(def.bossTicks, def.rootTicks), 1));
			} else {
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, def.rootTicks, 6));
			}
		}
		if (def.slowTicks > 0) {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, def.slowTicks, def.slowAmp));
		}
	}

	private static void applyCommonDebuffs(ServerPlayer player, MeleeWeaponData data, LivingEntity target, MeleeAffix def, long now) {
		if (def.slowTicks > 0) {
			applyRootOrBossSlow(target, def);
		}
		if (def.igniteTicks > 0) {
			target.igniteForTicks(def.igniteTicks);
		}
		if (def.poisonTicks > 0 && !def.pull) {
			if (def.element == AozheElement.POISON) {
				target.addEffect(new MobEffectInstance(MobEffects.POISON, def.poisonTicks, 0));
			} else {
				target.addEffect(new MobEffectInstance(MobEffects.WITHER, Math.max(def.witherTicks, def.poisonTicks), 0));
			}
		}
		if (def.witherTicks > 0) {
			target.addEffect(new MobEffectInstance(MobEffects.WITHER, def.witherTicks, 0));
		}
		if (def.blindTicks > 0) {
			target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, def.blindTicks, 0));
		}
		if (def.armorBreak > 0 && target.level() instanceof ServerLevel level) {
			applyArmorBreak(target, def.armorBreak, Math.max(def.ticks, 40), level);
		}
	}

	/** 元素附加伤害统一结算：目标元素抗性/克制、装备元素加成、易伤、共鸣均参与，只产生一次魔法伤害。 */
	public static boolean dealElementDamage(ServerPlayer attacker, LivingEntity target, AozheElement element, double baseDamage, DamageSource source) {
		if (attacker == null || target == null || !(target.level() instanceof ServerLevel level) || !target.isAlive() || baseDamage <= 0) {
			return false;
		}
		ItemStack stack = attacker.getMainHandItem();
		MeleeWeaponData data = MeleeWeaponData.get(stack);
		long now = level.getGameTime();
		double scaled = ElementResistanceRegistry.modifyDamage(target, element, baseDamage);
		scaled *= 1.0 + (elementBonusPercent(attacker, data, element, now)
				+ conditionalBonusPercent(data, target, attacker, now)) / 100.0;
		scaled *= incomingVulnMultiplier(target, element, now);
		if (!(scaled > 0.0) || !Double.isFinite(scaled)) {
			return false;
		}
		// 词条附加元素伤害发生在主攻击的 AFTER_DAMAGE 中，需临时清空受击无敌帧，避免被同一次攻击的 i-frames 吞掉。
		int savedInvulnerable = target.getInvulnerableTime();
		int savedDamageCooldown = target.damageCooldownTime;
		target.setInvulnerableTime(0);
		target.damageCooldownTime = 0;
		boolean hurt = target.hurtServer(level, level.damageSources().indirectMagic(attacker, attacker), (float) scaled);
		if (!hurt) {
			target.setInvulnerableTime(savedInvulnerable);
			target.damageCooldownTime = savedDamageCooldown;
		}
		if (hurt) {
			level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
					4, 0.25, 0.25, 0.25, 0.02);
			onElementTriggered(attacker, data, element, now);
		}
		return hurt;
	}

	private static void knockback(LivingEntity target, Vec3 from, double blocks, ServerPlayer attacker, DamageSource source) {
		Vec3 dir = target.position().subtract(from).multiply(1.0, 0.0, 1.0);
		if (dir.lengthSqr() < 1.0E-6) {
			return;
		}
		dir = dir.normalize();
		target.knockback(Math.max(0.12, blocks), dir.x, dir.z, source, 0.0F);
	}

	private static void pullToward(LivingEntity target, Vec3 center, ServerPlayer attacker, DamageSource source, double strength) {
		Vec3 dir = center.subtract(target.position()).multiply(1.0, 0.0, 1.0);
		if (dir.lengthSqr() < 1.0E-6) {
			return;
		}
		dir = dir.normalize();
		target.knockback(strength, -dir.x, -dir.z, source, 0.0F);
	}

	public static void onHit(ServerPlayer player, LivingEntity target, ItemStack stack, float finalDamage, DamageSource source) {
		if (!(player.level() instanceof ServerLevel level) || target == null || !target.isAlive()) {
			return;
		}
		MeleeWeaponData data = MeleeWeaponData.get(stack);
		long now = level.getGameTime();
		if (!MeleeWeaponSystem.meetsLevelRequirement(data.level, MeleeWeaponSystem.playerAozheLevel(player))) {
			return;
		}
		if (data.allElements) {
			// 测试剑：一次主命中视为同时触发全部15种元素，用于一次性检验元素共鸣/导管/护盾等联动。
			for (AozheElement el : AozheElement.builtins()) {
				onElementTriggered(player, data, el, now);
			}
		}
		// 被动：吸血
		for (int id : data.affixes) {
			MeleeAffix def = MeleeAffixes.byId(id);
			if (def != null && def.op == MeleeAffix.Op.LIFESTEAL) {
				double heal = Math.min(def.amount, Math.max(0.0F, finalDamage) * def.percent);
				if (heal > 0.0) {
					player.heal((float) heal);
				}
			}
		}
		// 亲和附带元素微弹
		for (int id : data.affixes) {
			MeleeAffix def = MeleeAffixes.byId(id);
			if (def != null && def.op == MeleeAffix.Op.ELEMENT_BONUS && def.flag && def.element != null) {
				dealElementDamage(player, target, def.element, 1.0, source);
			}
		}
		for (int id : data.affixes) {
			MeleeAffix def = MeleeAffixes.byId(id);
			if (def == null || def.op == MeleeAffix.Op.LIFESTEAL || def.op == MeleeAffix.Op.ELEMENT_BONUS
					|| def.op == MeleeAffix.Op.CONDITION_DAMAGE || def.op == MeleeAffix.Op.KILL_HEAL
					|| def.op == MeleeAffix.Op.KILL_ABSORB || def.op == MeleeAffix.Op.KILL_SPEED
					|| def.op == MeleeAffix.Op.KILL_XP || def.op == MeleeAffix.Op.KILL_EXTRA_LOOT
					|| def.op == MeleeAffix.Op.KILL_AOE || def.op == MeleeAffix.Op.ELEMENT_COOLDOWN
					|| def.op == MeleeAffix.Op.ELEMENT_RESONANCE || def.op == MeleeAffix.Op.ELEMENT_SHIELD
					|| def.op == MeleeAffix.Op.KNOCKBACK_RESIST || def.op == MeleeAffix.Op.ATTACK_SPEED) {
				continue;
			}
			if (def.op == MeleeAffix.Op.DEAL_DAMAGE && def.undeadOnly && !undead(target)) {
				continue;
			}
			if (def.chance < 1.0 && player.getRandom().nextDouble() >= def.chance) {
				continue;
			}
			if (!cooldownReady(player, def, now)) {
				continue;
			}
			boolean offCooldown = def.cooldownTicks() > 0;
			boolean triggered = executeOnHit(player, data, target, def, source, level, now);
			if (triggered) {
				if (offCooldown) {
					setCooldown(player, def, data, now);
				}
				if (def.element != null) {
					onElementTriggered(player, data, def.element, now);
				}
			}
		}
	}

	private static boolean executeOnHit(ServerPlayer player, MeleeWeaponData data, LivingEntity target, MeleeAffix def,
			DamageSource source, ServerLevel level, long now) {
		switch (def.op) {
			case DEAL_DAMAGE -> {
				boolean hurt = dealElementDamage(player, target, def.element, def.damage, source);
				if (def.bonusUndead > 0 && undead(target)) {
					dealElementDamage(player, target, def.element, def.bonusUndead, source);
				}
				if (hurt) {
					applyCommonDebuffs(player, data, target, def, now);
					if (def.reflectAmount > 0) {
						THORNS.put(player.getUUID(), new ThornsEntry(def.reflectAmount, now + Math.max(20, def.ticks)));
					}
					if (def.heal > 0) {
						player.heal((float) def.heal);
					}
					if (def.absorb > 0) {
						grantAbsorption(player, def.absorb, Math.max(20, def.absorbTicks));
					}
					if (!target.isAlive()) {
						if (def.flag && def.element == AozheElement.DEATH) {
							player.heal(3.0F);
						}
						if (def.flag && def.element == AozheElement.METAL && player.connection != null) {
							player.giveExperiencePoints(Math.max(1, (int) def.amount));
						}
					}
				}
				return hurt;
			}
			case SLOW_TARGET -> {
				applyRootOrBossSlow(target, def);
				return true;
			}
			case IGNITE_TARGET -> {
				target.igniteForTicks(Math.max(20, def.igniteTicks));
				return true;
			}
			case BLIND_TARGET -> {
				target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, Math.max(10, def.blindTicks), 0));
				return true;
			}
			case WITHER_TARGET -> {
				int ticks = Math.max(def.poisonTicks, 10);
				if (def.element == AozheElement.POISON) {
					target.addEffect(new MobEffectInstance(MobEffects.POISON, ticks, 0));
				} else {
					target.addEffect(new MobEffectInstance(MobEffects.WITHER, ticks, 0));
				}
				return true;
			}
			case WET_TARGET -> {
				WET_UNTIL.put(target.getUUID(), now + Math.max(20, def.ticks));
				if (def.slowTicks > 0) {
					target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, def.slowTicks, 0));
				}
				level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.6F, 1.4F);
				return true;
			}
			case ABSORB_SELF -> {
				grantAbsorption(player, def.absorb, def.absorbTicks);
				return true;
			}
			case HEAL_SELF -> {
				player.heal((float) (def.heal > 0 ? def.heal : def.amount));
				return true;
			}
			case SPEED_SELF -> {
				if (player.connection != null) {
					player.addEffect(new MobEffectInstance(MobEffects.SPEED, Math.max(20, def.ticks), 0));
				}
				return true;
			}
			case XP_SELF -> {
				boolean hurt = def.damage > 0 && dealElementDamage(player, target, def.element != null ? def.element : AozheElement.METAL, def.damage, source);
				if (player.connection != null) {
					player.giveExperiencePoints(Math.max(1, (int) def.amount));
				}
				return hurt || def.damage <= 0;
			}
			case KNOCKBACK_TARGET -> {
				knockback(target, player.position(), def.knockback, player, source);
				return true;
			}
			case ARMOR_BREAK -> {
				applyArmorBreak(target, def.armorBreak, Math.max(def.ticks, 20), level);
				return true;
			}
			case AOE_DAMAGE -> {
				List<LivingEntity> targets = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
						target.getBoundingBox().inflate(def.radius), e -> e.isAlive() && e != player
								&& !(e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator()))));
				targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(target)));
				if (def.maxTargets > 0 && targets.size() > def.maxTargets) {
					targets = targets.subList(0, def.maxTargets);
				}
				boolean any = false;
				for (LivingEntity e : targets) {
					if (dealElementDamage(player, e, def.element, def.damage, source)) {
						any = true;
						applyCommonDebuffs(player, data, e, def, now);
						if (def.rootTicks > 0) {
							applyRootOrBossSlow(e, def);
						}
						if (def.knockback > 0) {
							knockback(e, target.position(), def.knockback, player, source);
						}
						if (def.pull) {
							pullToward(e, player.position(), player, source, 0.45);
						}
					}
				}
				if (any) {
					level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 0.5, target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
					if (def.heal > 0) {
						player.heal((float) def.heal);
					}
					if (def.absorb > 0) {
						grantAbsorption(player, def.absorb, Math.max(20, def.absorbTicks));
					}
				}
				return any;
			}
			case ELEMENT_VULN -> {
				ELEMENT_VULN.put(target.getUUID(), new VulnEntry(def.element != null ? def.element.path() : "", def.percent, now + Math.max(20, def.ticks)));
				return true;
			}
			case ALL_VULN -> {
				boolean hurt = def.damage > 0 && dealElementDamage(player, target, def.element, def.damage, source);
				ALL_VULN.put(target.getUUID(), new VulnEntry("", def.percent, now + Math.max(20, def.ticks)));
				return hurt || def.damage <= 0;
			}
			case RANDOM_T3 -> {
				List<AozheElement> elems = AozheElement.builtins();
				AozheElement randomElem = elems.get(player.getRandom().nextInt(elems.size()));
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(def.radius),
						e -> e.isAlive() && e != player)) {
					dealElementDamage(player, e, randomElem, Math.min(def.amount, def.damage), source);
				}
				level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 0.8, target.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	/** 击杀成长与击杀类词条。 */
	public static void onKill(LivingEntity victim, DamageSource source, ServerLevel level) {
		if (!(source.getEntity() instanceof ServerPlayer player) || player == victim) {
			return;
		}
		ItemStack stack = player.getMainHandItem();
		if (!MeleeWeaponSystem.isMeleeWeapon(stack)) {
			return;
		}
		MeleeWeaponData data = MeleeWeaponData.get(stack);
		long now = level.getGameTime();
		if (!MeleeWeaponSystem.meetsLevelRequirement(data.level, MeleeWeaponSystem.playerAozheLevel(player))) {
			return;
		}
		for (int id : data.affixes) {
			MeleeAffix def = MeleeAffixes.byId(id);
			if (def == null || !(def.op == MeleeAffix.Op.KILL_HEAL || def.op == MeleeAffix.Op.KILL_ABSORB
					|| def.op == MeleeAffix.Op.KILL_SPEED || def.op == MeleeAffix.Op.KILL_XP
					|| def.op == MeleeAffix.Op.KILL_EXTRA_LOOT || def.op == MeleeAffix.Op.KILL_AOE)) {
				continue;
			}
			if (player.getRandom().nextDouble() >= def.chance || !cooldownReady(player, def, now)) {
				continue;
			}
			boolean triggered = switch (def.op) {
				case KILL_HEAL -> { player.heal((float) def.heal); yield true; }
				case KILL_ABSORB -> { grantAbsorption(player, def.absorb, Math.max(20, def.absorbTicks)); yield true; }
				case KILL_SPEED -> {
					if (player.connection != null) {
						player.addEffect(new MobEffectInstance(MobEffects.SPEED, Math.max(20, def.ticks), 0));
					}
					yield true;
				}
				case KILL_XP -> {
					if (player.connection != null) {
						player.giveExperiencePoints(Math.max(1, (int) def.amount));
					}
					yield true;
				}
				case KILL_EXTRA_LOOT -> {
					ItemStack bonus = new ItemStack(switch (player.getRandom().nextInt(5)) {
						case 0 -> Items.GOLD_NUGGET;
						case 1 -> Items.IRON_NUGGET;
						case 2 -> Items.ARROW;
						case 3 -> Items.BREAD;
						default -> Items.EXPERIENCE_BOTTLE;
					});
					level.addFreshEntity(new ItemEntity(level, victim.getX(), victim.getY() + 0.3, victim.getZ(), bonus));
					yield true;
				}
				case KILL_AOE -> {
					boolean any = false;
					for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(def.radius),
							e -> e.isAlive() && e != player && e != victim)) {
						if (dealElementDamage(player, e, def.element, def.damage, source)) {
							any = true;
						}
					}
					level.sendParticles(ParticleTypes.EXPLOSION, victim.getX(), victim.getY() + 0.4, victim.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
					yield any || true;
				}
				default -> false;
			};
			if (triggered) {
				setCooldown(player, def, data, now);
				if (def.element != null) {
					onElementTriggered(player, data, def.element, now);
				}
			}
		}
		// 武器等级不再通过击杀自动成长；必须放入近战武器升级台消耗材料升级。
	}

	/** 荆棘术：玩家持有的临时反伤buff在受击后对攻击者造成自然伤害。 */
	public static void onPlayerHurt(LivingEntity victim, DamageSource source, ServerLevel level) {
		if (!(victim instanceof ServerPlayer player)) {
			return;
		}
		long now = level.getGameTime();
		ThornsEntry thorns = THORNS.get(player.getUUID());
		if (thorns == null || now >= thorns.expire()) {
			return;
		}
		if (source.getEntity() instanceof LivingEntity attacker && attacker != player && attacker.isAlive()) {
			double scaled = ElementResistanceRegistry.modifyDamage(attacker, AozheElement.NATURE, thorns.amount());
			if (scaled > 0) {
				attacker.hurtServer(level, level.damageSources().indirectMagic(player, player), (float) scaled);
			}
		}
	}

	/** 自检专用：绕过概率/冷却直接执行一次 on-hit 词条效果，用于验证所有主动词条路径可用。 */
	public static boolean debugExecuteOnHit(ServerPlayer player, LivingEntity target, ItemStack stack, DamageSource source,
			ServerLevel level, MeleeAffix def, long now) {
		return executeOnHit(player, MeleeWeaponData.get(stack), target, def, source, level, now);
	}

	/** 服务端每tick：清理过期的护甲削减/吸收/状态，并同步“土·稳固/风·疾风”持有被动。 */
	public static void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		long now = server.overworld() != null ? server.overworld().getGameTime() : server.getTickCount();
		for (UUID id : new ArrayList<>(ARMOR_DEBUFFS.keySet())) {
			ArmorDebuff debuff = ARMOR_DEBUFFS.get(id);
			if (debuff == null) {
				continue;
			}
			if (now >= debuff.expire() || debuff.entity().isRemoved()) {
				AttributeInstance armor = debuff.entity().getAttribute(Attributes.ARMOR);
				if (armor != null) {
					armor.removeModifier(debuff.modifier());
				}
				ARMOR_DEBUFFS.remove(id);
			}
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			// 旧存档近战武器自动补写面板属性（每20t检查一次，避免自定义攻击修饰符ID遗留成蓝色额外词条）
			if (now % 20 == 0) {
				com.zeroday.aozhe.special.CustomSpecialAttributeRuntime.onPlayerTick(player);
				for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
					ItemStack invStack = player.getInventory().getItem(i);
					if (MeleeWeaponSystem.isMeleeWeapon(invStack) && !MeleeWeaponSystem.isInitialized(invStack)) {
						// 外部模组已注册近战武器（或旧存档未初始化武器）获得时自动接入等级/品质/词条体系
						int lvl = Math.max(1, com.zeroday.aozhe.AozheLevelService.data(player).level);
						MeleeWeaponSystem.rollAndSave(invStack, player.getRandom(), lvl, MeleeWeaponSystem.nativeElement(invStack));
						player.getInventory().setChanged();
					}
					if (MeleeWeaponSystem.isMeleeWeapon(invStack) && MeleeWeaponSystem.isInitialized(invStack)
							&& !MeleeWeaponSystem.hasAppliedAttributes(invStack)) {
						MeleeWeaponSystem.applyAttributes(invStack);
						player.getInventory().setChanged();
					}
					if (com.zeroday.aozhe.item.QualityGlint.refresh(invStack)) {
						player.getInventory().setChanged();
					}
					if (com.zeroday.aozhe.armor.ArmorQualitySystem.isArmor(invStack)
							&& !com.zeroday.aozhe.armor.ArmorQualitySystem.isInitialized(invStack)) {
						com.zeroday.aozhe.armor.ArmorQualitySystem.initializeIfMissing(player, invStack);
						player.getInventory().setChanged();
					}
					if (com.zeroday.aozhe.armor.ArmorQualitySystem.isArmor(invStack)
							&& com.zeroday.aozhe.armor.ArmorQualitySystem.isInitialized(invStack)) {
						// 旧存档/升级后刷新盔甲属性、耐久与词条加值（新平衡数值对旧装备同样生效）
						boolean durChanged = com.zeroday.aozhe.armor.ArmorQualitySystem.applyDurability(invStack);
						var beforeMods = invStack.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
						com.zeroday.aozhe.armor.ArmorQualitySystem.applyAttributes(invStack);
						var afterMods = invStack.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
						if (durChanged || !java.util.Objects.equals(beforeMods, afterMods)) {
							player.getInventory().setChanged();
						}
					}
				}
			}
			List<AbsorbGrant> grants = ABSORB_GRANTS.get(player.getUUID());
			if (grants != null) {
				float subtract = 0.0F;
				for (AbsorbGrant grant : new ArrayList<>(grants)) {
					if (now >= grant.expire()) {
						subtract += (float) grant.amount();
						grants.remove(grant);
					}
				}
				if (subtract > 0.0F && player.getAbsorptionAmount() > 0.0F) {
					player.setAbsorptionAmount(Math.max(0.0F, player.getAbsorptionAmount() - subtract));
				}
			}
			ItemStack stack = player.getMainHandItem();
			MeleeWeaponData data = MeleeWeaponSystem.isMeleeWeapon(stack) ? MeleeWeaponData.get(stack) : new MeleeWeaponData();
			applyHeldPassive(player, Attributes.KNOCKBACK_RESISTANCE, EARTH_RESIST_ID,
					hasOp(data, MeleeAffix.Op.KNOCKBACK_RESIST) ? 0.05 : 0.0, AttributeModifier.Operation.ADD_VALUE);
			applyHeldPassive(player, Attributes.ATTACK_SPEED, WIND_SPEED_ID,
					hasOp(data, MeleeAffix.Op.ATTACK_SPEED) ? 0.04 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		}
	}

	private static boolean hasOp(MeleeWeaponData data, MeleeAffix.Op op) {
		for (int id : data.affixes) {
			MeleeAffix def = MeleeAffixes.byId(id);
			if (def != null && def.op == op) {
				return true;
			}
		}
		return false;
	}

	private static void applyHeldPassive(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			Identifier modifierId, double amount, AttributeModifier.Operation operation) {
		AttributeInstance inst = player.getAttribute(attribute);
		if (inst == null) {
			return;
		}
		if (amount > 0.0) {
			inst.addOrUpdateTransientModifier(new AttributeModifier(modifierId, amount, operation));
		} else {
			inst.removeModifier(modifierId);
		}
	}
}
