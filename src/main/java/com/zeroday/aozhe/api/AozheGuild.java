package com.zeroday.aozhe.api;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.UUID;

/** 只读公会快照（API 返回值）：公会名、会长、成员、领地范围、保护罩与核心状态。 */
public record AozheGuild(
		String id,
		String name,
		UUID owner,
		List<UUID> members,
		String dimension,
		BlockPos corePos,
		double centerX,
		double centerZ,
		int halfSize,
		int expansionLevel,
		double shieldCurrent,
		double shieldMax,
		double coreCurrent,
		double coreMax,
		boolean antiCheat) {

	public AozheGuild {
		members = members == null ? List.of() : List.copyOf(members);
	}

	public boolean contains(UUID playerId) {
		return playerId != null && members.contains(playerId);
	}

	public boolean isOwner(UUID playerId) {
		return playerId != null && playerId.equals(owner);
	}

	/** 领地边长（格）：初始 40，每次扩展 +20。 */
	public int territorySize() {
		return halfSize * 2;
	}

	/** 点 (x,z) 是否位于领地范围内（左闭右开正方形）。 */
	public boolean containsPosition(double x, double z) {
		return x >= centerX - halfSize && x < centerX + halfSize && z >= centerZ - halfSize && z < centerZ + halfSize;
	}
}
