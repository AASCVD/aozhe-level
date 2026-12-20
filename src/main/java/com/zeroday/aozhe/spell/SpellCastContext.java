package com.zeroday.aozhe.spell;

import net.minecraft.server.level.ServerPlayer;

public final class SpellCastContext {
	private final ServerPlayer player;
	private final int wandLevel;
	private final double spellPowerPercent;
	private final double healBonus;
	private final double bladeBonus;
	private final CastRuntime runtime;

	public SpellCastContext(ServerPlayer player, int wandLevel, double spellPowerPercent, double healBonus, double bladeBonus, CastRuntime runtime) {
		this.player = player;
		this.wandLevel = wandLevel;
		this.spellPowerPercent = spellPowerPercent;
		this.healBonus = healBonus;
		this.bladeBonus = bladeBonus;
		this.runtime = runtime;
	}

	public ServerPlayer player() {
		return player;
	}

	public int wandLevel() {
		return wandLevel;
	}

	/** 法杖法术强度 + 旧版特殊属性法术强度（百分比）。 */
	public double spellPowerPercent() {
		return spellPowerPercent;
	}

	public double healBonus() {
		return healBonus;
	}

	public double bladeBonus() {
		return bladeBonus;
	}

	public CastRuntime runtime() {
		return runtime;
	}
}
