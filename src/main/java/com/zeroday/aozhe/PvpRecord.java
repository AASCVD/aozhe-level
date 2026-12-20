package com.zeroday.aozhe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** 击杀者在重复击杀窗口内对某一受害者的记录。 */
public record PvpRecord(long lastKillMillis, int killsInWindow) {
	public static final Codec<PvpRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.optionalFieldOf("last_kill_ms", 0L).forGetter(PvpRecord::lastKillMillis),
			Codec.INT.optionalFieldOf("kills", 0).forGetter(PvpRecord::killsInWindow)
	).apply(instance, PvpRecord::new));
}
