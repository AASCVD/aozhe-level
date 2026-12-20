package com.zeroday.aozhe;

import com.zeroday.aozhe.spell.LearnedSpell;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.LinkedHashMap;
import java.util.Map;

/** 服务端 -> 客户端同步的轻量快照（等级/经验/法力/祭坛阶数/加成/已学习法术/属性加点）。 */
public record AozheSyncData(
		int level,
		double exp,
		double expToNext,
		double mana,
		double maxMana,
		int altarTier,
		double healthBonus,
		double attackBonus,
		int orePity,
		Map<String, LearnedSpell> learnedSpells,
		Map<String, Integer> attributePoints) {
	public AozheSyncData(int level, double exp, double expToNext, double mana, double maxMana, int altarTier,
			double healthBonus, double attackBonus, int orePity) {
		this(level, exp, expToNext, mana, maxMana, altarTier, healthBonus, attackBonus, orePity, Map.of(), Map.of());
	}

	public AozheSyncData(int level, double exp, double expToNext, double mana, double maxMana, int altarTier,
			double healthBonus, double attackBonus, int orePity, Map<String, LearnedSpell> learnedSpells) {
		this(level, exp, expToNext, mana, maxMana, altarTier, healthBonus, attackBonus, orePity, learnedSpells, Map.of());
	}

	public AozheSyncData {
		learnedSpells = Map.copyOf(learnedSpells == null ? Map.of() : learnedSpells);
		attributePoints = Map.copyOf(attributePoints == null ? Map.of() : attributePoints);
	}

	public static final AozheSyncData EMPTY = new AozheSyncData(0, 0.0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, 0, Map.of(), Map.of());

	public static final StreamCodec<RegistryFriendlyByteBuf, AozheSyncData> STREAM_CODEC = StreamCodec.of(
			(buf, value) -> {
				buf.writeVarInt(value.level());
				buf.writeDouble(value.exp());
				buf.writeDouble(value.expToNext());
				buf.writeDouble(value.mana());
				buf.writeDouble(value.maxMana());
				buf.writeVarInt(value.altarTier());
				buf.writeDouble(value.healthBonus());
				buf.writeDouble(value.attackBonus());
				buf.writeVarInt(value.orePity());
				buf.writeVarInt(value.learnedSpells().size());
				for (Map.Entry<String, LearnedSpell> entry : value.learnedSpells().entrySet()) {
					buf.writeUtf(entry.getKey());
					buf.writeVarInt(entry.getValue().level());
					buf.writeUtf(entry.getValue().quality());
				}
				buf.writeVarInt(value.attributePoints().size());
				for (Map.Entry<String, Integer> entry : value.attributePoints().entrySet()) {
					buf.writeUtf(entry.getKey());
					buf.writeVarInt(entry.getValue());
				}
			},
			buf -> {
				int level = buf.readVarInt();
				double exp = buf.readDouble();
				double expToNext = buf.readDouble();
				double mana = buf.readDouble();
				double maxMana = buf.readDouble();
				int altarTier = buf.readVarInt();
				double healthBonus = buf.readDouble();
				double attackBonus = buf.readDouble();
				int orePity = buf.readVarInt();
				int count = Math.max(0, Math.min(64, buf.readVarInt()));
				Map<String, LearnedSpell> learned = new LinkedHashMap<>();
				for (int i = 0; i < count; i++) {
					String id = buf.readUtf();
					int lvl = buf.readVarInt();
					String quality = buf.readUtf();
					learned.put(id, new LearnedSpell(lvl, quality));
				}
				int attrCount = Math.max(0, Math.min(32, buf.readVarInt()));
				Map<String, Integer> attrs = new LinkedHashMap<>();
				for (int i = 0; i < attrCount; i++) {
					String key = buf.readUtf();
					int points = buf.readVarInt();
					attrs.put(key, points);
				}
				return new AozheSyncData(level, exp, expToNext, mana, maxMana, altarTier, healthBonus, attackBonus,
						orePity, learned, attrs);
			});
}
