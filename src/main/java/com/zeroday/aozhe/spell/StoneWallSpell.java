package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 石墙（普通品质，可升级，无限等级）：吟唱 3.0 秒（60t），法力 160，冷却 90 秒（1800t）。
 * 在施法者周围随机分布生成 6 段临时石砖墙（每段 3 格长 × 2 格高），基础持续 15 秒（300t）；
 * 持续时间随 品质 × (1 + 法术等级×2% + 法杖等级×5%) 提升，封顶 60 秒（1200t）。
 */
public final class StoneWallSpell implements Spell {
	public static final Identifier ID = AozheMod.id("stone_wall");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 160.0;
	}

	@Override
	public double baseChantTicks() {
		return 60.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 1800.0;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		LearnedSpell learned = AozheLevelService.getLearnedSpell(player, ID.toString());
		int effectiveLevel = AozheLevelService.effectiveSpellLevel(player, learned);
		double powerFactor = learned != null
				? learned.withLevel(effectiveLevel).combinedPowerWithWand(context.wandLevel())
				: 1.0;
		int durationTicks = (int) Math.round(Math.max(20.0,
				Math.min((double) StoneWallManager.MAX_DURATION_TICKS, StoneWallManager.BASE_DURATION_TICKS * powerFactor)));
		StoneWallManager.cast(player, durationTicks);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.stone_wall.cast",
				StoneWallManager.WALL_COUNT, WandServiceFmt.fmt(durationTicks / 20.0)));
	}
}
