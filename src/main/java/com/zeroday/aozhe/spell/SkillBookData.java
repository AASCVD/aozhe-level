package com.zeroday.aozhe.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** 技能书数据组件：对应法术 id 与品质。现有法术技能书默认普通品质。 */
public record SkillBookData(String spellId, String quality) {
	public SkillBookData {
		quality = WandQuality.byId(quality == null ? "common" : quality).id();
	}

	public WandQuality qualityEnum() {
		return WandQuality.byId(quality);
	}

	public static final Codec<SkillBookData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("spell").forGetter(SkillBookData::spellId),
			Codec.STRING.optionalFieldOf("quality", "common").forGetter(SkillBookData::quality)
	).apply(instance, SkillBookData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, SkillBookData> STREAM_CODEC = StreamCodec.of(
			(buf, value) -> {
				buf.writeUtf(value.spellId());
				buf.writeUtf(value.quality());
			},
			buf -> new SkillBookData(buf.readUtf(), buf.readUtf()));
}
