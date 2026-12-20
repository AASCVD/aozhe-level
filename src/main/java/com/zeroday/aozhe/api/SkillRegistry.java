package com.zeroday.aozhe.api;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.AozhePlayerData;
import com.zeroday.aozhe.skill.ArcaneBoltSkill;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 技能注册表与统一施放入口（冷却检查、法力检查、扣费、异常隔离）。 */
public final class SkillRegistry {
	private static final Map<Identifier, Skill> SKILLS = new LinkedHashMap<>();
	private static final Map<UUID, Map<Identifier, Long>> COOLDOWNS = new ConcurrentHashMap<>();

	private SkillRegistry() {
	}

	public static synchronized void register(Skill skill) {
		if (skill == null || skill.id() == null) {
			throw new IllegalArgumentException("skill and skill id must not be null");
		}
		Skill previous = SKILLS.put(skill.id(), skill);
		if (previous != null) {
			AozheMod.LOGGER.warn("Skill {} registered twice; the later registration wins", skill.id());
		}
	}

	public static synchronized Skill get(Identifier id) {
		return SKILLS.get(id);
	}

	public static synchronized Collection<Skill> all() {
		return Collections.unmodifiableCollection(new LinkedHashMap<>(SKILLS).values());
	}

	public static void bootstrap() {
		register(new ArcaneBoltSkill());
	}

	public static boolean isOnCooldown(ServerPlayer player, Skill skill, long gameTime) {
		Map<Identifier, Long> map = COOLDOWNS.get(player.getUUID());
		if (map == null) {
			return false;
		}
		Long until = map.get(skill.id());
		return until != null && gameTime < until;
	}

	/** 主要施放入口：校验 → 执行 → 成功则扣法力并写冷却。 */
	public static SkillCastResult cast(Identifier skillId, ServerPlayer player) {
		Skill skill = get(skillId);
		if (skill == null) {
			return SkillCastResult.UNKNOWN_SKILL;
		}
		long now = player.level().getGameTime();
		if (isOnCooldown(player, skill, now)) {
			return SkillCastResult.ON_COOLDOWN;
		}
		AozhePlayerData data = AozheLevelService.data(player);
		if (skill.manaCost() > 0.0 && data.mana + 1.0E-9 < skill.manaCost()) {
			return SkillCastResult.NO_MANA;
		}
		SkillCastResult result;
		try {
			result = skill.cast(new SkillContext(player));
		} catch (RuntimeException ex) {
			AozheMod.LOGGER.error("Skill {} threw while casting for {}: {}", skillId, player.getScoreboardName(), ex.toString());
			result = SkillCastResult.FAILED;
		}
		if (result == null) {
			result = SkillCastResult.FAILED;
		}
		if (result == SkillCastResult.SUCCESS) {
			if (skill.manaCost() > 0.0) {
				AozheLevelService.consumeMana(player, skill.manaCost());
			}
			if (skill.cooldownTicks() > 0) {
				COOLDOWNS.computeIfAbsent(player.getUUID(), key -> new ConcurrentHashMap<>())
						.put(skillId, now + skill.cooldownTicks());
			}
		}
		return result;
	}

	public static void clearCooldowns(UUID playerId) {
		COOLDOWNS.remove(playerId);
	}
}
