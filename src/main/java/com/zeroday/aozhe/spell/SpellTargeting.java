package com.zeroday.aozhe.spell;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * 法术目标判定统一入口：
 * - 玩家施放的法术（fromPlayer=true）：除施法者本人、创造/旁观玩家、盔甲架外的任何存活生物都可作为目标，
 *   不再要求实现原版 Enemy —— 因此中立生物（自然精灵）、其他模组实现 LivingEntity/Mob 的生物都能被打到；
 * - 生物施放的法术（fromPlayer=false）：沿用原规则，只打非创造玩家与村民（避免怪物法术互相误伤/拆家）。
 */
public final class SpellTargeting {
	private SpellTargeting() {
	}

	public static boolean isPlayerSpellTarget(UUID casterId, LivingEntity entity) {
		if (entity == null || !entity.isAlive() || entity.isRemoved() || entity.isSpectator()) {
			return false;
		}
		if (entity instanceof ArmorStand) {
			return false;
		}
		if (casterId != null && entity.getUUID().equals(casterId)) {
			return false;
		}
		if (entity instanceof Player player) {
			return !player.isCreative() && !player.isSpectator();
		}
		return true;
	}

	public static boolean isPlayerSpellTarget(Player caster, LivingEntity entity) {
		return caster != null && isPlayerSpellTarget(caster.getUUID(), entity);
	}

	/** 按施法者类型判定：玩家法术命中所有非友方限制外的存活生物；怪物法术只命中玩家/村民。 */
	public static boolean isValidSpellTarget(boolean fromPlayer, UUID casterId, LivingEntity entity) {
		if (entity == null || !entity.isAlive() || entity.isRemoved() || entity.isSpectator()) {
			return false;
		}
		if (fromPlayer) {
			return isPlayerSpellTarget(casterId, entity);
		}
		if (casterId != null && entity.getUUID().equals(casterId)) {
			return false;
		}
		if (entity instanceof Player player) {
			return !player.isCreative() && !player.isSpectator();
		}
		return entity instanceof AbstractVillager;
	}

	/** 自动索敌（如落冰）：排除盔甲架与村民；其余任何存活生物（含中立/模组生物）都是候选。 */
	public static boolean isAutoTargetCandidate(Player caster, LivingEntity entity) {
		return caster != null && isAutoTargetCandidate(caster.getUUID(), entity);
	}

	public static boolean isAutoTargetCandidate(UUID casterId, LivingEntity entity) {
		if (!isPlayerSpellTarget(casterId, entity)) {
			return false;
		}
		return !(entity instanceof AbstractVillager) && !(entity instanceof ArmorStand);
	}

	/** 自动索敌优先级：原版/模组敌对生物（实现 Enemy）优先，其次其他 Mob（含自然精灵等中立/模组生物），再次其他。 */
	public static int autoTargetPriority(LivingEntity entity) {
		if (entity instanceof Enemy) {
			return 0;
		}
		if (entity instanceof Mob) {
			return 1;
		}
		return 2;
	}
}
