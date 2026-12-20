package com.zeroday.aozhe.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** 玩家已学习法术：等级与品质。品质越高效果倍率越高；等级在奥秘台消耗技能书/奥石/法力提升。 */
public record LearnedSpell(int level, String quality) {
	/** 数据安全上限；各法术真正的上限由 Spell.maxLevel() 按效果封顶等级决定。 */
	public static final int MAX_LEVEL = 1_000_000;
	public static final double SKILL_BONUS_PER_LEVEL = 0.02;
	public static final double WAND_BONUS_PER_LEVEL = 0.05;

	public LearnedSpell {
		level = Math.max(1, Math.min(MAX_LEVEL, level));
		quality = WandQuality.byId(quality == null ? "common" : quality).id();
	}

	public WandQuality qualityEnum() {
		return WandQuality.byId(quality);
	}

	/** 品质效果倍率：普通 1.0 逐级提升到传奇 2.8。 */
	public double qualityMultiplier() {
		return switch (qualityEnum()) {
			case COMMON -> 1.0;
			case UNCOMMON -> 1.15;
			case FINE -> 1.3;
			case RARE -> 1.5;
			case EPIC -> 1.75;
			case LEGENDARY -> 2.05;
			case MYTHIC -> 2.4;
			case TRANSCENDENT -> 2.8;
		};
	}

	/** 全法术等级倍率：每级 +2%（线性，数值跟随区域/怪物等级缓慢成长）。 */
	public double levelMultiplier() {
		return 1.0 + SKILL_BONUS_PER_LEVEL * (level - 1);
	}

	public double powerMultiplier() {
		return qualityMultiplier() * levelMultiplier();
	}

	/** 伤害法术等级倍率：与通用倍率一致，每级 +2% 线性成长。 */
	public double damageLevelMultiplier() {
		return levelMultiplier();
	}

	/** 伤害法术总技能倍率：品质倍率 × 等级倍率。 */
	public double damagePowerMultiplier() {
		return qualityMultiplier() * damageLevelMultiplier();
	}

	/** 法杖与法术等级联合加成（加法叠加）：品质 × (1 + 技能等级×2% + 法杖等级×5%)。 */
	public double combinedPowerWithWand(int wandLevel) {
		return qualityMultiplier() * (1.0
				+ SKILL_BONUS_PER_LEVEL * Math.max(0, level - 1)
				+ WAND_BONUS_PER_LEVEL * Math.max(0, wandLevel - 1));
	}

	public LearnedSpell withLevel(int newLevel) {
		return new LearnedSpell(newLevel, quality);
	}

	public LearnedSpell withQuality(WandQuality newQuality) {
		return new LearnedSpell(level, newQuality.id());
	}

	public static final Codec<LearnedSpell> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("level", 1).forGetter(LearnedSpell::level),
			Codec.STRING.optionalFieldOf("quality", "common").forGetter(LearnedSpell::quality)
	).apply(instance, LearnedSpell::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, LearnedSpell> STREAM_CODEC = StreamCodec.of(
			(buf, value) -> {
				buf.writeVarInt(value.level());
				buf.writeUtf(value.quality());
			},
			buf -> new LearnedSpell(buf.readVarInt(), buf.readUtf()));
}
