package com.zeroday.aozhe.wand;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * 法杖实例数据（ItemStack 组件 aozhe:wand_data）。
 * 等级 1 起无限；法术槽 = min(10, 3 + floor((等级-1) × 3 × 0.5%))（每级“法术槽 +0.5%”按基础 3 槽的 0.5% 理解）；
 * 法术强度每级 +0.1%（上限 70%）；法术法力消耗每级 +1.1%（上限 60%），仅当法杖拥有该属性时生效。
 */
public record WandData(
		int quality,
		int level,
		boolean hasSpellPower,
		double spellPowerBase,
		boolean hasManaCostReduction,
		double manaCostReductionBase,
		List<WandSpecialAttr> specialAttrs,
		List<String> installedSpells) {
	public static final double SPELL_POWER_CAP = 70.0;
	public static final double MANA_COST_REDUCTION_CAP = 60.0;
	public static final int SLOT_CAP = 10;
	public static final int BASE_SLOTS = 3;
	public static final double SPELL_POWER_BASE = 0.98;
	public static final double MANA_COST_BASE = 1.6;
	public static final double SPELL_POWER_PER_LEVEL = 0.1;
	public static final double MANA_COST_PER_LEVEL = 1.1;
	public static final double SLOT_GROWTH_PER_LEVEL = 0.005;

	public WandData {
		quality = Math.max(0, Math.min(WandQuality.values().length - 1, quality));
		level = Math.max(1, level);
		specialAttrs = specialAttrs == null ? List.of() : List.copyOf(specialAttrs);
		List<String> spells = new ArrayList<>();
		if (installedSpells != null) {
			for (String s : installedSpells) {
				spells.add(s == null ? "" : s);
			}
		}
		installedSpells = List.copyOf(spells);
	}

	public static WandData defaultData() {
		return new WandData(0, 1, false, SPELL_POWER_BASE, false, MANA_COST_BASE, List.of(), List.of("", "", ""));
	}

	public WandQuality qualityEnum() {
		return WandQuality.byIndex(quality);
	}

	public int slotCount() {
		int extra = (int) Math.floor((Math.max(1, level) - 1) * SLOT_GROWTH_PER_LEVEL * BASE_SLOTS + 1.0E-9);
		return Math.max(BASE_SLOTS, Math.min(SLOT_CAP, BASE_SLOTS + extra));
	}

	/** 当前法术强度百分比（含等级成长，上限 70%）。 */
	public double spellPowerPercent() {
		if (!hasSpellPower) {
			return 0.0;
		}
		return Math.min(SPELL_POWER_CAP, spellPowerBase + (level - 1) * SPELL_POWER_PER_LEVEL);
	}

	/** 当前法术法力消耗降低百分比（正数表示降低，上限 60%）。 */
	public double manaCostReductionPercent() {
		if (!hasManaCostReduction) {
			return 0.0;
		}
		return Math.min(MANA_COST_REDUCTION_CAP, manaCostReductionBase + (level - 1) * MANA_COST_PER_LEVEL);
	}

	public double special(String id) {
		double sum = 0.0;
		for (WandSpecialAttr attr : specialAttrs) {
			if (attr.id().equals(id)) {
				sum += attr.value();
			}
		}
		return sum;
	}

	public String installedAt(int slot) {
		if (slot < 0 || slot >= installedSpells.size()) {
			return "";
		}
		return installedSpells.get(slot);
	}

	public WandData withLevel(int newLevel) {
		return new WandData(quality, Math.max(1, newLevel), hasSpellPower, spellPowerBase, hasManaCostReduction, manaCostReductionBase, specialAttrs, installedSpells);
	}

	public WandData withInstalledSpell(int slot, String spellId) {
		List<String> spells = new ArrayList<>(installedSpells);
		int slots = slotCount();
		while (spells.size() < slots) {
			spells.add("");
		}
		if (slot >= 0 && slot < slots) {
			spells.set(slot, spellId == null ? "" : spellId);
		}
		return new WandData(quality, level, hasSpellPower, spellPowerBase, hasManaCostReduction, manaCostReductionBase, specialAttrs, spells);
	}

	public static final Codec<WandData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("quality", 0).forGetter(WandData::quality),
			Codec.INT.optionalFieldOf("level", 1).forGetter(WandData::level),
			Codec.BOOL.optionalFieldOf("has_spell_power", false).forGetter(WandData::hasSpellPower),
			Codec.DOUBLE.optionalFieldOf("spell_power_base", SPELL_POWER_BASE).forGetter(WandData::spellPowerBase),
			Codec.BOOL.optionalFieldOf("has_mana_cost", false).forGetter(WandData::hasManaCostReduction),
			Codec.DOUBLE.optionalFieldOf("mana_cost_base", MANA_COST_BASE).forGetter(WandData::manaCostReductionBase),
			WandSpecialAttr.CODEC.listOf().optionalFieldOf("special_attrs", List.of()).forGetter(WandData::specialAttrs),
			Codec.STRING.listOf().optionalFieldOf("installed_spells", List.<String>of()).forGetter(WandData::installedSpells)
	).apply(instance, WandData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, WandData> STREAM_CODEC = StreamCodec.of(
			(buf, data) -> {
				buf.writeVarInt(data.quality());
				buf.writeVarInt(data.level());
				buf.writeBoolean(data.hasSpellPower());
				buf.writeDouble(data.spellPowerBase());
				buf.writeBoolean(data.hasManaCostReduction());
				buf.writeDouble(data.manaCostReductionBase());
				buf.writeVarInt(data.specialAttrs().size());
				for (WandSpecialAttr attr : data.specialAttrs()) {
					buf.writeUtf(attr.id());
					buf.writeDouble(attr.value());
				}
				buf.writeVarInt(data.installedSpells().size());
				for (String spell : data.installedSpells()) {
					buf.writeUtf(spell == null ? "" : spell);
				}
			},
			buf -> {
				int quality = buf.readVarInt();
				int level = buf.readVarInt();
				boolean hasSpellPower = buf.readBoolean();
				double spellPowerBase = buf.readDouble();
				boolean hasManaCost = buf.readBoolean();
				double manaCostBase = buf.readDouble();
				// 测试法杖/完整图鉴法杖可含全部200条特殊属性；解码上限必须覆盖写入数量，
				// 否则截断读取会残留字节，导致客户端 container_set_slot 包解码失败断线。
				int attrCount = Math.max(0, Math.min(512, buf.readVarInt()));
				List<WandSpecialAttr> attrs = new ArrayList<>();
				for (int i = 0; i < attrCount; i++) {
					attrs.add(new WandSpecialAttr(buf.readUtf(), buf.readDouble()));
				}
				int spellCount = Math.max(0, Math.min(16, buf.readVarInt()));
				List<String> spells = new ArrayList<>();
				for (int i = 0; i < spellCount; i++) {
					spells.add(buf.readUtf());
				}
				return new WandData(quality, level, hasSpellPower, spellPowerBase, hasManaCost, manaCostBase, attrs, spells);
			});
}
