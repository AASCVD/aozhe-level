package com.zeroday.aozhe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.zeroday.aozhe.spell.LearnedSpell;

import java.util.HashMap;
import java.util.Map;

/** 每名玩家的奥者持久数据（服务端权威，经 Fabric Data Attachment 存入玩家 NBT）。 */
public final class AozhePlayerData {
	public int level;
	public double exp;
	public double mana;
	public int altarTier;
	public int orePityCounter;
	/** 是否已发放过新玩家奥者指南（一次性）。 */
	public boolean guideBookGiven;
	public final Map<String, PvpRecord> pvpHistory;
	/** 已学习法术：key 为法术 id 字符串，value 为等级与品质。 */
	public final Map<String, LearnedSpell> learnedSpells;
	/** 自由属性加点：key 为属性标识（health/strength/move_speed/mana/spell_damage），value 为投入点数。 */
	public final Map<String, Integer> attributePoints;
	/** 离线保存的法术冷却剩余 tick（key 为法术 id）；重新进入世界时恢复，离线期间暂停计时。 */
	public final Map<String, Long> spellCooldowns;

	public AozhePlayerData(int level, double exp, double mana, int altarTier, int orePityCounter, Map<String, PvpRecord> pvpHistory) {
		this(level, exp, mana, altarTier, orePityCounter, pvpHistory, Map.of(), Map.of());
	}

	public AozhePlayerData(int level, double exp, double mana, int altarTier, int orePityCounter, Map<String, PvpRecord> pvpHistory,
			Map<String, LearnedSpell> learnedSpells) {
		this(level, exp, mana, altarTier, orePityCounter, pvpHistory, learnedSpells, Map.of());
	}

	public AozhePlayerData(int level, double exp, double mana, int altarTier, int orePityCounter, Map<String, PvpRecord> pvpHistory,
			Map<String, LearnedSpell> learnedSpells, Map<String, Integer> attributePoints) {
		this(level, exp, mana, altarTier, orePityCounter, pvpHistory, learnedSpells, attributePoints, false);
	}

	public AozhePlayerData(int level, double exp, double mana, int altarTier, int orePityCounter, Map<String, PvpRecord> pvpHistory,
			Map<String, LearnedSpell> learnedSpells, Map<String, Integer> attributePoints, boolean guideBookGiven) {
		this.level = Math.max(0, level);
		this.exp = Math.max(0.0, exp);
		this.mana = Math.max(0.0, mana);
		this.altarTier = Math.max(0, altarTier);
		this.orePityCounter = Math.max(0, orePityCounter);
		this.pvpHistory = new HashMap<>(pvpHistory == null ? Map.of() : pvpHistory);
		this.learnedSpells = new HashMap<>(learnedSpells == null ? Map.of() : learnedSpells);
		this.guideBookGiven = guideBookGiven;
		this.spellCooldowns = new HashMap<>();
		this.attributePoints = new HashMap<>();
		if (attributePoints != null) {
			for (Map.Entry<String, Integer> entry : attributePoints.entrySet()) {
				if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0) {
					this.attributePoints.put(entry.getKey(), entry.getValue());
				}
			}
		}
	}

	public AozhePlayerData(int level, double exp, double mana, int altarTier, int orePityCounter, Map<String, PvpRecord> pvpHistory,
			Map<String, LearnedSpell> learnedSpells, Map<String, Integer> attributePoints, boolean guideBookGiven,
			Map<String, Long> spellCooldowns) {
		this(level, exp, mana, altarTier, orePityCounter, pvpHistory, learnedSpells, attributePoints, guideBookGiven);
		if (spellCooldowns != null) {
			for (Map.Entry<String, Long> entry : spellCooldowns.entrySet()) {
				if (entry.getKey() != null && !entry.getKey().isBlank() && entry.getValue() != null && entry.getValue() > 0L) {
					this.spellCooldowns.put(entry.getKey(), entry.getValue());
				}
			}
		}
	}

	/** 新玩家初始数据：等级为配置的 startingLevel，法力拉满。 */
	public static AozhePlayerData fresh() {
		AozheConfig cfg = AozheConfig.get();
		int level = Math.max(0, cfg.startingLevel);
		double mana = AozheLevelService.maxManaFor(level, 0);
		return new AozhePlayerData(level, 0.0, mana, 0, 0, Map.of(), Map.of(), Map.of());
	}

	public static final Codec<AozhePlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("level", 0).forGetter(data -> data.level),
			Codec.DOUBLE.optionalFieldOf("exp", 0.0).forGetter(data -> data.exp),
			Codec.DOUBLE.optionalFieldOf("mana", 0.0).forGetter(data -> data.mana),
			Codec.INT.optionalFieldOf("altar_tier", 0).forGetter(data -> data.altarTier),
			Codec.INT.optionalFieldOf("ore_pity", 0).forGetter(data -> data.orePityCounter),
			Codec.unboundedMap(Codec.STRING, PvpRecord.CODEC).optionalFieldOf("pvp_history", Map.<String, PvpRecord>of())
					.forGetter(data -> data.pvpHistory),
			Codec.unboundedMap(Codec.STRING, LearnedSpell.CODEC).optionalFieldOf("learned_spells", Map.<String, LearnedSpell>of())
					.forGetter(data -> data.learnedSpells),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("attribute_points", Map.<String, Integer>of())
					.forGetter(data -> data.attributePoints),
			Codec.BOOL.optionalFieldOf("guide_book_given", false).forGetter(data -> data.guideBookGiven),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("spell_cooldowns", Map.<String, Long>of())
					.forGetter(data -> data.spellCooldowns)
	).apply(instance, (level, exp, mana, altarTier, orePity, pvp, learned, attrs, guideBookGiven, spellCooldowns) ->
			new AozhePlayerData(level, exp, mana, altarTier, orePity, pvp, learned, attrs, guideBookGiven, spellCooldowns)));
}
