package com.zeroday.aozhe.api;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozhePlayerData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** 技能施放上下文：绑定施法者及其奥者数据。 */
public final class SkillContext {
	private final ServerPlayer player;

	public SkillContext(ServerPlayer player) {
		this.player = player;
	}

	public ServerPlayer player() {
		return player;
	}

	public ServerLevel level() {
		return player.level();
	}

	public AozhePlayerData playerData() {
		return AozheLevelService.data(player);
	}

	public int playerLevel() {
		return playerData().level;
	}

	public double maxMana() {
		return AozheLevelService.maxMana(playerData());
	}
}
