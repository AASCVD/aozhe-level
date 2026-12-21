package com.zeroday.aozhe;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Map;
import java.util.UUID;

/** 奥者等级核心服务：经验、升级、属性重算、法力、PvP 递减记录。 */
public final class AozheLevelService {
	public static final net.minecraft.resources.Identifier HEALTH_MODIFIER_ID = AozheMod.id("level_health");
	public static final net.minecraft.resources.Identifier ATTACK_MODIFIER_ID = AozheMod.id("level_attack");
	public static final net.minecraft.resources.Identifier MOVE_SPEED_MODIFIER_ID = AozheMod.id("attribute_move_speed");
	// 自由属性加点标识与每点效果
	public static final String ATTR_HEALTH = "health";
	public static final String ATTR_STRENGTH = "strength";
	public static final String ATTR_MOVE_SPEED = "move_speed";
	public static final String ATTR_MANA = "mana";
	public static final String ATTR_SPELL_DAMAGE = "spell_damage";
	public static final java.util.Set<String> ATTRIBUTE_KEYS = java.util.Set.of(
			ATTR_HEALTH, ATTR_STRENGTH, ATTR_MOVE_SPEED, ATTR_MANA, ATTR_SPELL_DAMAGE);
	public static final double HEALTH_PER_POINT = 2.0;
	public static final double STRENGTH_PER_POINT = 1.0;
	public static final double MOVE_SPEED_PER_POINT = 0.01;
	public static final double MANA_PER_POINT = 50.0;
	/** 法术伤害加点：每 1 点直接 +1 点固定法术伤害（不是百分比）。 */
	public static final double SPELL_DAMAGE_PER_POINT = 1.0;
	private static final int MAX_LEVEL_UPS_PER_CALL = 1_000_000;

	private AozheLevelService() {
	}

	public static AozhePlayerData data(ServerPlayer player) {
		return AozheAttachments.data(player);
	}

	public static double maxHealthBonus(AozhePlayerData data) {
		AozheConfig.CapCfg cfg = AozheConfig.get().health;
		return AozheMath.bonus(cfg.perLevel, cfg.initialCap, cfg.capPerTier, data.level, data.altarTier)
				+ allocatedHealthBonus(data);
	}

	public static double attackBonus(AozhePlayerData data) {
		AozheConfig.CapCfg cfg = AozheConfig.get().strength;
		return AozheMath.bonus(cfg.perLevel, cfg.initialCap, cfg.capPerTier, data.level, data.altarTier)
				+ allocatedStrengthBonus(data);
	}

	public static double maxManaBonus(AozhePlayerData data) {
		AozheConfig.CapCfg cfg = AozheConfig.get().mana;
		return AozheMath.bonus(cfg.perLevel, cfg.initialCap, cfg.capPerTier, data.level, data.altarTier)
				+ allocatedManaBonus(data);
	}

	public static double maxManaFor(int level, int altarTier) {
		AozheConfig cfg = AozheConfig.get();
		return Math.max(0.0, cfg.baseMana) + AozheMath.bonus(cfg.mana.perLevel, cfg.mana.initialCap, cfg.mana.capPerTier, level, altarTier);
	}

	public static double maxMana(AozhePlayerData data) {
		return maxManaFor(data.level, data.altarTier) + allocatedManaBonus(data);
	}

	// ---- 自由属性加点：每级获得 1 点（可用点数 = 等级 - 已分配点数） ----

	public static int pointsIn(AozhePlayerData data, String key) {
		return data == null || key == null ? 0 : Math.max(0, data.attributePoints.getOrDefault(key, 0));
	}

	public static int totalAllocatedPoints(AozhePlayerData data) {
		if (data == null) {
			return 0;
		}
		int sum = 0;
		for (String key : ATTRIBUTE_KEYS) {
			sum += pointsIn(data, key);
		}
		return sum;
	}

	public static int availableAttributePoints(AozhePlayerData data) {
		return data == null ? 0 : Math.max(0, data.level - totalAllocatedPoints(data));
	}

	public static double allocatedHealthBonus(AozhePlayerData data) {
		return pointsIn(data, ATTR_HEALTH) * HEALTH_PER_POINT;
	}

	public static double allocatedStrengthBonus(AozhePlayerData data) {
		return pointsIn(data, ATTR_STRENGTH) * STRENGTH_PER_POINT;
	}

	public static double allocatedMoveSpeedBonus(AozhePlayerData data) {
		return pointsIn(data, ATTR_MOVE_SPEED) * MOVE_SPEED_PER_POINT;
	}

	public static double allocatedManaBonus(AozhePlayerData data) {
		return pointsIn(data, ATTR_MANA) * MANA_PER_POINT;
	}

	public static double spellDamageBonusFlat(AozhePlayerData data) {
		return pointsIn(data, ATTR_SPELL_DAMAGE) * SPELL_DAMAGE_PER_POINT;
	}

	/** 分配 1 点属性点；非法 key 或没有可用点数返回 false。 */
	public static boolean allocateAttribute(ServerPlayer player, String key) {
		if (key == null || !ATTRIBUTE_KEYS.contains(key)) {
			return false;
		}
		AozhePlayerData data = data(player);
		if (availableAttributePoints(data) <= 0) {
			return false;
		}
		data.attributePoints.merge(key, 1, Integer::sum);
		AozheAttachments.setData(player, data);
		applyAttributes(player);
		sync(player);
		return true;
	}

	/** 清空全部自由加点并返还属性点。 */
	public static void resetAttributes(ServerPlayer player) {
		AozhePlayerData data = data(player);
		if (data.attributePoints.isEmpty()) {
			return;
		}
		data.attributePoints.clear();
		AozheAttachments.setData(player, data);
		applyAttributes(player);
		sync(player);
	}

	public static double expToNext(int level) {
		return AozheConfig.curve().expToNext(level);
	}

	/** 重算属性修饰符并钳制生命/法力。 */
	public static void applyAttributes(ServerPlayer player) {
		AozhePlayerData data = data(player);
		float oldMaxHp = player.getMaxHealth();
		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null) {
			// 永久修饰符会随玩家NBT保存并在读档时先于Health加载，避免退出重进时原版20血上限钳制后又被差额补满
			maxHealth.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_MODIFIER_ID, maxHealthBonus(data), AttributeModifier.Operation.ADD_VALUE));
		}
		AttributeInstance attack = player.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attack != null) {
			attack.addOrReplacePermanentModifier(new AttributeModifier(ATTACK_MODIFIER_ID, attackBonus(data), AttributeModifier.Operation.ADD_VALUE));
		}
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			double moveBonus = allocatedMoveSpeedBonus(data);
			if (moveBonus > 0.0) {
				speed.addOrReplacePermanentModifier(new AttributeModifier(MOVE_SPEED_MODIFIER_ID, moveBonus,
						AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			} else {
				speed.removeModifier(MOVE_SPEED_MODIFIER_ID);
			}
		}
		double maxMana = maxMana(data);
		if (data.mana > maxMana) {
			data.mana = maxMana;
		}
		if (data.mana < 0.0) {
			data.mana = 0.0;
		}
		float maxHp = player.getMaxHealth();
		// 只钳制超上限生命，不再按上限差额自动补血；否则退出重进/重算属性会把血补满，形成免费回满
		if (player.getHealth() > maxHp) {
			player.setHealth(maxHp);
		}
	}

	/**
	 * 自愈：检查奥者生命修饰符是否存在且数值正确，不一致则重算。
	 * 用于死亡重生/维度切换后原版重置属性导致加成丢失的情况。
	 */
	public static void ensureAttributes(ServerPlayer player) {
		AozhePlayerData data = data(player);
		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth == null) {
			return;
		}
		double expected = maxHealthBonus(data);
		AttributeModifier current = maxHealth.getModifier(HEALTH_MODIFIER_ID);
		if (current == null || Math.abs(current.amount() - expected) > 1.0E-6) {
			applyAttributes(player);
		}
	}

	/** 推送同步快照到客户端（Attachment 自动同步）。 */
	public static void sync(ServerPlayer player) {
		AozhePlayerData data = data(player);
		AozheSyncData next = new AozheSyncData(
				data.level,
				data.exp,
				expToNext(data.level),
				data.mana,
				maxMana(data),
				data.altarTier,
				maxHealthBonus(data),
				attackBonus(data),
				data.orePityCounter,
				data.learnedSpells,
				data.attributePoints);
		// 数据没变时不重复 setAttached，避免无意义的网络包与客户端对象分配
		if (next.equals(AozheAttachments.synced(player))) {
			return;
		}
		AozheAttachments.setSync(player, next);
	}

	public static void initializePlayer(ServerPlayer player) {
		AozhePlayerData data = data(player);
		boolean changed = false;
		for (java.util.Map.Entry<String, com.zeroday.aozhe.spell.LearnedSpell> entry : data.learnedSpells.entrySet()) {
			com.zeroday.aozhe.wand.WandQuality max = com.zeroday.aozhe.spell.SpellRegistry.maxQuality(entry.getKey());
			int maxLevel = com.zeroday.aozhe.spell.SpellRegistry.maxLevel(entry.getKey());
			com.zeroday.aozhe.spell.LearnedSpell learned = entry.getValue();
			if (!learned.quality().equals(max.id()) || learned.level() > maxLevel) {
				if (!learned.quality().equals(max.id())) {
					learned = learned.withQuality(max);
				}
				if (learned.level() > maxLevel) {
					learned = learned.withLevel(maxLevel);
				}
				entry.setValue(learned);
				changed = true;
			}
		}
		if (changed) {
			AozheAttachments.setData(player, data);
		}
		applyAttributes(player);
		sync(player);
		// 新玩家（含旧存档首次更新到本版本）自动发放一本奥者指南，仅一次
		if (!data.guideBookGiven) {
			data.guideBookGiven = true;
			AozheAttachments.setData(player, data);
			net.minecraft.world.item.ItemStack guide = new net.minecraft.world.item.ItemStack(
					com.zeroday.aozhe.registry.AozheItems.GUIDE_BOOK);
			if (!player.getInventory().add(guide)) {
				player.drop(guide, false, net.minecraft.util.Prediction.SERVER_ONLY);
			}
			player.sendSystemMessage(Component.translatable("message.aozhe.guide.granted"));
		}
		com.zeroday.aozhe.spell.ArcaneFlightManager.grantIfEligible(player);
	}

	/** 增加经验并处理连续升级。 */
	public static void addExp(ServerPlayer player, double amount) {
		if (!(amount > 0.0) || !Double.isFinite(amount)) {
			return;
		}
		AozhePlayerData data = data(player);
		int oldLevel = data.level;
		data.exp += amount;
		int gained = 0;
		while (gained < MAX_LEVEL_UPS_PER_CALL) {
			double need = expToNext(data.level);
			if (!(need > 0.0) || data.exp < need) {
				break;
			}
			data.exp -= need;
			data.level++;
			gained++;
		}
		if (gained > 0) {
			applyAttributes(player);
			player.sendSystemMessage(Component.translatable("message.aozhe.level_up", data.level));
			com.zeroday.aozhe.spell.ArcaneFlightManager.grantIfEligible(player);
			com.zeroday.aozhe.api.AozheEventApi.fireLevelUp(player, oldLevel, data.level);
		}
		sync(player);
	}

	public static void setLevel(ServerPlayer player, int level) {
		AozhePlayerData data = data(player);
		int oldLevel = data.level;
		data.level = Math.max(0, level);
		// 管理员直接设等级时同步归零经验并把法力补满，避免高等级仍残留低等级经验/空法力
		data.exp = 0.0;
		data.mana = maxMana(data);
		AozheAttachments.setData(player, data);
		applyAttributes(player);
		player.setHealth(player.getMaxHealth());
		sync(player);
		com.zeroday.aozhe.spell.ArcaneFlightManager.grantIfEligible(player);
		com.zeroday.aozhe.api.AozheEventApi.fireLevelUp(player, oldLevel, data.level);
	}

	public static void addLevels(ServerPlayer player, int delta) {
		AozhePlayerData data = data(player);
		int oldLevel = data.level;
		data.level = Math.max(0, data.level + delta);
		if (delta > 0) {
			data.exp = 0.0;
			data.mana = maxMana(data);
		} else if (data.exp > expToNext(data.level)) {
			data.exp = 0.0;
		}
		AozheAttachments.setData(player, data);
		applyAttributes(player);
		if (delta > 0) {
			player.setHealth(player.getMaxHealth());
		}
		sync(player);
		com.zeroday.aozhe.spell.ArcaneFlightManager.grantIfEligible(player);
		com.zeroday.aozhe.api.AozheEventApi.fireLevelUp(player, oldLevel, data.level);
	}

	public static void setAltarTier(ServerPlayer player, int tier) {
		AozhePlayerData data = data(player);
		data.altarTier = Math.max(0, tier);
		applyAttributes(player);
		sync(player);
	}

	public static void setMana(ServerPlayer player, double mana) {
		AozhePlayerData data = data(player);
		double max = maxMana(data);
		data.mana = Math.max(0.0, Math.min(max, mana));
		sync(player);
	}

	public static void addMana(ServerPlayer player, double delta) {
		AozhePlayerData data = data(player);
		setMana(player, data.mana + delta);
	}

	public static boolean consumeMana(ServerPlayer player, double amount) {
		if (!(amount >= 0.0)) {
			return false;
		}
		AozhePlayerData data = data(player);
		if (data.mana + 1.0e-9 < amount) {
			return false;
		}
		double max = maxMana(data);
		data.mana = Math.max(0.0, Math.min(max, data.mana - amount));
		sync(player);
		return true;
	}

	/**
	 * 计算本次 PvP 击杀的经验倍率并记入击杀者的历史。
	 * 同一击杀者在窗口（默认 30 分钟）内重复击杀同一受害者：倍率按 decay 递减，最低 minMultiplier（默认 5%）。
	 */
	public static double pvpXpMultiplier(ServerPlayer killer, UUID victimId, long nowMillis) {
		AozheConfig.PvpCfg cfg = AozheConfig.get().pvp;
		AozhePlayerData data = data(killer);
		long windowMillis = (long) (cfg.repeatWindowMinutes * 60_000.0);
		String key = victimId.toString();
		PvpRecord record = data.pvpHistory.get(key);
		int prior = 0;
		if (record != null && nowMillis >= record.lastKillMillis() && nowMillis - record.lastKillMillis() <= windowMillis) {
			prior = Math.max(0, record.killsInWindow());
		}
		double multiplier = AozheMath.pvpMultiplier(prior, cfg.repeatDecay, cfg.minMultiplier);
		data.pvpHistory.put(key, new PvpRecord(nowMillis, prior + 1));
		if (data.pvpHistory.size() > 256) {
			data.pvpHistory.entrySet().removeIf(entry -> nowMillis - entry.getValue().lastKillMillis() > windowMillis);
		}
		return multiplier;
	}

	public static void clearPvpHistory(AozhePlayerData data) {
		data.pvpHistory.clear();
	}

	public static void setOrePity(ServerPlayer player, int value) {
		AozhePlayerData data = data(player);
		data.orePityCounter = Math.max(0, value);
		sync(player);
	}

	// ---- 已学习法术 / 技能书 ----

	public static boolean hasLearnedSpell(ServerPlayer player, String spellId) {
		return data(player).learnedSpells.containsKey(spellId);
	}

	/** 法术实际生效等级：不能超过玩家当前等级（玩家 0 级时按 1 级处理）。 */
	public static int effectiveSpellLevel(ServerPlayer player, com.zeroday.aozhe.spell.LearnedSpell learned) {
		if (learned == null) {
			return 1;
		}
		int playerLevel = data(player).level;
		return Math.max(1, Math.min(learned.level(), Math.max(1, playerLevel)));
	}

	public static com.zeroday.aozhe.spell.LearnedSpell getLearnedSpell(ServerPlayer player, String spellId) {
		AozhePlayerData data = data(player);
		com.zeroday.aozhe.spell.LearnedSpell learned = data.learnedSpells.get(spellId);
		if (learned != null) {
			com.zeroday.aozhe.wand.WandQuality max = com.zeroday.aozhe.spell.SpellRegistry.maxQuality(spellId);
			int maxLevel = com.zeroday.aozhe.spell.SpellRegistry.maxLevel(spellId);
			com.zeroday.aozhe.spell.LearnedSpell fixed = learned;
			if (!learned.quality().equals(max.id())) {
				fixed = fixed.withQuality(max);
			}
			if (fixed.level() > maxLevel) {
				fixed = fixed.withLevel(maxLevel);
			}
			if (!fixed.equals(learned)) {
				learned = fixed;
				data.learnedSpells.put(spellId, learned);
				AozheAttachments.setData(player, data);
			}
		}
		return learned;
	}

	public static boolean learnSpell(ServerPlayer player, String spellId, com.zeroday.aozhe.wand.WandQuality quality) {
		AozhePlayerData data = data(player);
		if (data.learnedSpells.containsKey(spellId)) {
			return false;
		}
		com.zeroday.aozhe.wand.WandQuality max = com.zeroday.aozhe.spell.SpellRegistry.maxQuality(spellId);
		data.learnedSpells.put(spellId, new com.zeroday.aozhe.spell.LearnedSpell(1, max.id()));
		AozheAttachments.setData(player, data);
		sync(player);
		return true;
	}

	public static void setLearnedSpell(ServerPlayer player, String spellId, com.zeroday.aozhe.spell.LearnedSpell learned) {
		AozhePlayerData data = data(player);
		data.learnedSpells.put(spellId, learned);
		AozheAttachments.setData(player, data);
		sync(player);
	}
}
