package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 洞察之眼（优秀品质，不可升级 Lv.1）：吟唱 2.0 秒（40t），法力消耗为最大法力 2%，冷却 2 分钟（2400t）。
 * 使用后：附近 20 格内每个隐藏陷阱分别判定——陷阱施法者等级 > 自身等级时 0.5% 概率显示，否则 60% 概率显示。
 */
public final class InsightEyeSpell implements Spell {
	public static final Identifier ID = AozheMod.id("insight_eye");
	public static final double SCAN_RADIUS = 20.0;
	public static final double NORMAL_REVEAL_CHANCE = 0.60;
	public static final double HIGHER_LEVEL_REVEAL_CHANCE = 0.005;
	public static final int REVEAL_DURATION_TICKS = 200;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 0.0;
	}

	@Override
	public double manaCostPercentOfMax() {
		return 2.0;
	}

	@Override
	public double baseChantTicks() {
		return 40.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 2400.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.UNCOMMON;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		int revealed = TrapRegistry.revealTraps(player, SCAN_RADIUS, NORMAL_REVEAL_CHANCE,
				HIGHER_LEVEL_REVEAL_CHANCE, REVEAL_DURATION_TICKS);
		SpellVisuals.insightEye(player.level(), player.getEyePosition());
		if (revealed > 0) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.insight_eye.found", revealed));
		} else {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.insight_eye.none"));
		}
	}
}
