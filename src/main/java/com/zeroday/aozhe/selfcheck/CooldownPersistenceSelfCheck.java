package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.AozhePlayerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 法术冷却持久化自检：剩余 tick 写入玩家数据、旧存档缺字段兼容与 NBT 编解码往返。 */
public final class CooldownPersistenceSelfCheck {
	private CooldownPersistenceSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	public static AozheSelfCheck.Result run() {
		List<String> failures = new ArrayList<>();
		int[] total = {0};

		Map<String, Long> saved = new LinkedHashMap<>();
		saved.put("aozhe:holy_cannon", 24000L);
		saved.put("aozhe:repair_wand", 0L); // invalid zero must be dropped
		saved.put("", 500L); // blank id dropped
		saved.put("aozhe:negative", -20L); // negative dropped
		AozhePlayerData data = new AozhePlayerData(15, 12.0, 100.0, 1, 0, Map.of(), Map.of(), Map.of(), true, saved);
		check(failures, total, data.spellCooldowns.size() == 1 && data.spellCooldowns.getOrDefault("aozhe:holy_cannon", 0L) == 24000L,
				"player data must keep positive cooldown remaining ticks and filter invalid entries");
		check(failures, total, data.spellCooldowns.getOrDefault("aozhe:repair_wand", -1L) == -1L,
				"zero cooldown entries must not be stored");

		// 旧存档无 spell_cooldowns 字段：默认空 map，不影响加载。
		AozhePlayerData fresh = new AozhePlayerData(3, 0.0, 50.0, 0, 0, Map.of());
		check(failures, total, fresh.spellCooldowns.isEmpty(), "existing constructors/old data default to empty cooldown map");

		try {
			var encoded = AozhePlayerData.CODEC.encodeStart(NbtOps.INSTANCE, data);
			check(failures, total, encoded.result().isPresent(), "player data codec must encode cooldown snapshot");
			Tag encodedTag = encoded.result().orElse(null);
			if (encodedTag != null) {
				var decoded = AozhePlayerData.CODEC.parse(NbtOps.INSTANCE, encodedTag);
				AozhePlayerData roundtrip = decoded.result().orElse(null);
				check(failures, total, roundtrip != null
								&& roundtrip.spellCooldowns.getOrDefault("aozhe:holy_cannon", 0L) == 24000L
								&& roundtrip.level == 15 && roundtrip.guideBookGiven,
						"cooldown remaining ticks must survive NBT encode/decode roundtrip alongside other player data");
				if (encodedTag instanceof CompoundTag compound) {
					CompoundTag oldSave = compound.copy();
					oldSave.remove("spell_cooldowns");
					AozhePlayerData oldDecoded = AozhePlayerData.CODEC.parse(NbtOps.INSTANCE, oldSave).result().orElse(null);
					check(failures, total, oldDecoded != null && oldDecoded.spellCooldowns.isEmpty(),
							"old player saves without spell_cooldowns must load with an empty cooldown map");
				} else {
					check(failures, total, false, "encoded player data must be a compound tag");
				}
			}
		} catch (RuntimeException ex) {
			check(failures, total, false, "cooldown codec roundtrip threw: " + ex.getClass().getSimpleName());
		}

		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
