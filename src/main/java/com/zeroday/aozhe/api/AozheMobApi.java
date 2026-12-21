package com.zeroday.aozhe.api;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 怪物等级/Boss/击杀经验扩展 API。 */
public final class AozheMobApi {
	private static final Set<EntityType<?>> CUSTOM_BOSSES = ConcurrentHashMap.newKeySet();
	private static final Map<EntityType<?>, Double> XP_MULTIPLIERS = new ConcurrentHashMap<>();
	private static final Map<EntityType<?>, Integer> LEVEL_BONUSES = new ConcurrentHashMap<>();

	private AozheMobApi() {}

	public static void registerBossType(EntityType<?> type) {
		if (type != null) CUSTOM_BOSSES.add(type);
	}
	public static boolean unregisterBossType(EntityType<?> type) {
		return type != null && CUSTOM_BOSSES.remove(type);
	}
	public static boolean isCustomBossType(EntityType<?> type) {
		return type != null && CUSTOM_BOSSES.contains(type);
	}
	public static Set<EntityType<?>> getCustomBossTypes() {
		return Collections.unmodifiableSet(CUSTOM_BOSSES);
	}
	/** 该实体类型击杀经验倍率（默认1.0）。 */
	public static void setKillXpMultiplier(EntityType<?> type, double multiplier) {
		if (type != null && Double.isFinite(multiplier) && multiplier >= 0.0) XP_MULTIPLIERS.put(type, multiplier);
	}
	public static double getKillXpMultiplier(EntityType<?> type) {
		return type == null ? 1.0 : XP_MULTIPLIERS.getOrDefault(type, 1.0);
	}
	/** 该实体类型刷新等级固定加成（默认0）。 */
	public static void setLevelBonus(EntityType<?> type, int bonus) {
		if (type != null) LEVEL_BONUSES.put(type, bonus);
	}
	public static int getLevelBonus(EntityType<?> type) {
		return type == null ? 0 : LEVEL_BONUSES.getOrDefault(type, 0);
	}
	public static int getMobLevel(Mob mob) {
		return mob == null ? 0 : com.zeroday.aozhe.AozheMobLeveling.getOrAssignLevel(mob, (net.minecraft.server.level.ServerLevel) mob.level());
	}
	public static void setMobLevel(Mob mob, int level) {
		if (mob != null) com.zeroday.aozhe.AozheMobLeveling.setLevel(mob, Math.max(1, level));
	}
}
