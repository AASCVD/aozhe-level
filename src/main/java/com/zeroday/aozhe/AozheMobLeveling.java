package com.zeroday.aozhe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 怪物等级：按到原点 (0,0) 的水平距离分梯度；等级写入实体 NBT（Attachment 持久化）。 */
public final class AozheMobLeveling {
	public static final Identifier MOB_HEALTH_MODIFIER_ID = AozheMod.id("mob_level_health");
	public static final Identifier MOB_ATTACK_MODIFIER_ID = AozheMod.id("mob_level_attack");

	private AozheMobLeveling() {
	}

	/** 解除原版 MAX_HEALTH(1024)/ATTACK_DAMAGE 属性上限，否则高等级血量会被原版钳制在 1024。 */
	public static void raiseAttributeCaps() {
		double cap = 1.0E12;
		if (Attributes.MAX_HEALTH.value() instanceof net.minecraft.world.entity.ai.attributes.RangedAttribute ranged) {
			((com.zeroday.aozhe.mixin.client.RangedAttributeAccessor) (Object) ranged).aozhe$setMaxValue(cap);
		}
		if (Attributes.ATTACK_DAMAGE.value() instanceof net.minecraft.world.entity.ai.attributes.RangedAttribute ranged) {
			((com.zeroday.aozhe.mixin.client.RangedAttributeAccessor) (Object) ranged).aozhe$setMaxValue(cap);
		}
	}

	public static boolean isBoss(EntityType<?> type) {
		if (com.zeroday.aozhe.api.AozheMobApi.isCustomBossType(type)) {
			return true;
		}
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
		return AozheConfig.get().boss.entityIds.contains(id);
	}

	public static int computeSpawnLevel(ServerLevel level, double x, double z, boolean boss, double random01) {
		AozheConfig cfg = AozheConfig.get();
		AozheConfig.MobLevelCfg ml = cfg.mobLevel;
		double distance = AozheMath.horizontalDistance(x, z, ml.originX, ml.originZ);
		int cap = AozheMath.mobLevelCap(distance, ml.stepDistance, ml.capPerStep);
		if (boss) {
			return Math.max(1, AozheMath.bossLevel(cap, cfg.boss.mode, cfg.boss.capMultiplier));
		}
		// 原点附近（cap=0）初始等级为 1 级，不再出现 Lv.0 怪物
		return Math.max(1, AozheMath.rollMobLevel(cap, ml.minRoll, ml.maxRoll, random01));
	}

	/** 给怪物分配等级并写入实体 NBT。 */
	public static int assignLevel(Mob mob, ServerLevel level) {
		boolean boss = isBoss(mob.getType());
		double roll = level.getRandom().nextDouble();
		int mobLevel = computeSpawnLevel(level, mob.getX(), mob.getZ(), boss, roll);
		mobLevel = Math.max(1, mobLevel + com.zeroday.aozhe.api.AozheMobApi.getLevelBonus(mob.getType()));
		AozheAttachments.setMobLevel(mob, mobLevel);
		double concentration = ArcaneConcentration.at(level, mob.getX(), mob.getZ());
		AozheAttachments.setMobConcentration(mob, concentration);
		applyStats(mob, mobLevel, concentration, true);
		return mobLevel;
	}

	public static int getOrAssignLevel(Mob mob, ServerLevel level) {
		Integer stored = AozheAttachments.mobLevel(mob);
		if (stored == null) {
			return assignLevel(mob, level);
		}
		ensureStats(mob, level, stored, false);
		return stored;
	}

	/** 确保怪物拥有奥法浓度快照（旧存档怪物缺失时按当前位置补算）并应用属性。 */
	public static void ensureStats(Mob mob, ServerLevel level, int mobLevel, boolean resetVitals) {
		Double concentration = AozheAttachments.mobConcentration(mob);
		if (concentration == null) {
			concentration = ArcaneConcentration.at(level, mob.getX(), mob.getZ());
			AozheAttachments.setMobConcentration(mob, concentration);
		}
		applyStats(mob, mobLevel, concentration, resetVitals);
	}

	/** 怪物法力上限：基础法力 + 等级 × 每级法力。 */
	public static double maxManaFor(int level) {
		AozheConfig.MobStatsCfg cfg = AozheConfig.get().mobStats;
		return Math.max(0.0, cfg.baseMana) + Math.max(0, level) * cfg.manaPerLevel;
	}

	/**
	 * 按怪物等级应用属性修饰符：
	 * 最大生命 = (基础生命 × (1 + 等级×healthBaseGrowthPerLevel) + 等级×healthPerLevel) × 浓度生命倍率；
	 * 攻击伤害 = (基础攻击 + 等级×attackPerLevel) × 浓度攻击倍率，且不超过最大生命的 60%（避免高等级互相秒杀）；
	 * 同时初始化/钳制法力。
	 * @param resetVitals true=新生成（生命与法力回满）；false=读档恢复（原本满血则维持满血，否则保留已保存生命并按新上限钳制）
	 */
	public static void applyStats(Mob mob, int level, double concentration, boolean resetVitals) {
		AozheConfig.MobStatsCfg cfg = AozheConfig.get().mobStats;
		int lvl = Math.max(0, level);
		double healthFactor = ArcaneConcentration.mobHealthFactor(concentration);
		double attackFactor = ArcaneConcentration.mobAttackFactor(concentration);
		float oldMaxHp = mob.getMaxHealth();
		float oldHp = mob.getHealth();
		double scaledHealth = 0.0;
		AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null) {
			double baseHealth = maxHealth.getBaseValue();
			// 基础生命参与成长：铁傀儡/冰魔（100）等基础高血量生物在高等级仍明显比僵尸（20）更肉
			double baseGrowth = cfg.healthBaseGrowthPerLevel > 0.0 && Double.isFinite(cfg.healthBaseGrowthPerLevel)
					? cfg.healthBaseGrowthPerLevel : 0.05;
			scaledHealth = (baseHealth * (1.0 + lvl * baseGrowth) + lvl * cfg.healthPerLevel) * healthFactor;
			maxHealth.addOrUpdateTransientModifier(new AttributeModifier(MOB_HEALTH_MODIFIER_ID, Math.max(0.0, scaledHealth - baseHealth), AttributeModifier.Operation.ADD_VALUE));
		} else {
			scaledHealth = oldMaxHp;
		}
		AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attack != null) {
			double baseAttack = attack.getBaseValue();
			double scaledAttack = (baseAttack + lvl * cfg.attackPerLevel) * attackFactor;
			// 攻击力最高为最大生命 60%：同等级至少需要 2 次攻击才能击杀，杜绝互相秒杀
			if (scaledHealth > 0.0) {
				scaledAttack = Math.min(scaledAttack, scaledHealth * 0.60);
			}
			attack.addOrUpdateTransientModifier(new AttributeModifier(MOB_ATTACK_MODIFIER_ID, Math.max(0.0, scaledAttack - baseAttack), AttributeModifier.Operation.ADD_VALUE));
			AozheAttachments.setMobAttackSync(mob, scaledAttack);
		} else {
			AozheAttachments.setMobAttackSync(mob, 0.0);
		}
		double maxMana = maxManaFor(lvl);
		Double currentMana = AozheAttachments.mobMana(mob);
		if (resetVitals || currentMana == null) {
			AozheAttachments.setMobMana(mob, maxMana);
		} else if (currentMana > maxMana) {
			AozheAttachments.setMobMana(mob, maxMana);
		}
		float maxHp = mob.getMaxHealth();
		if (resetVitals) {
			mob.setHealth(maxHp);
		} else if (oldMaxHp > 0.0F && oldHp >= oldMaxHp - 0.01F) {
			// 重新计算时上限提高：原本满血的怪物保持满血
			mob.setHealth(maxHp);
		} else if (mob.getHealth() > maxHp) {
			mob.setHealth(maxHp);
		}
	}

	/** 读取实体身上的怪物等级；没有记录返回 null。 */
	public static Integer getLevel(Entity entity) {
		if (entity instanceof Mob mob) {
			return AozheAttachments.mobLevel(mob);
		}
		return null;
	}

	/** 直接设置怪物等级并立即重算生命/攻击等属性（GM 调试命令用）。 */
	public static void setLevel(Mob mob, int newLevel) {
		int lvl = Math.max(0, newLevel);
		AozheAttachments.setMobLevel(mob, lvl);
		Double concentration = AozheAttachments.mobConcentration(mob);
		if (concentration == null) {
			if (mob.level() instanceof ServerLevel serverLevel) {
				concentration = ArcaneConcentration.at(serverLevel, mob.getX(), mob.getZ());
			} else {
				concentration = 50.0;
			}
			AozheAttachments.setMobConcentration(mob, concentration);
		}
		applyStats(mob, lvl, concentration, true);
	}

	/** 击杀怪物经验：基础值向下取整、最低 1；Boss 再乘 1 + 0.1 * Boss 等级 / 10。 */
	public static double computeKillXp(Mob mob, int mobLevel) {
		AozheConfig cfg = AozheConfig.get();
		double attack = 0.0;
		if (mob.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
			attack = mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
		}
		double base = AozheMath.mobKillXp(mob.getMaxHealth(), attack, mobLevel,
				cfg.mobXp.healthFactor, cfg.mobXp.attackFactor, cfg.mobXp.levelFactor, cfg.mobXp.minXp);
		if (isBoss(mob.getType())) {
			base *= AozheMath.bossXpMultiplier(mobLevel, cfg.boss.extraPerLevel, cfg.boss.levelDivisor);
		}
		return base;
	}

	public static double computeKillXp(LivingEntity entity, int mobLevel) {
		if (entity instanceof Mob mob) {
			return computeKillXp(mob, mobLevel);
		}
		return 0.0;
	}
}
