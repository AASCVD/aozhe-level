package com.zeroday.aozhe.api;

import com.zeroday.aozhe.guild.GuildManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 奥法师工会公开 API：查询公会/成员/领地/保护罩/核心，创建、改名、邀请、踢出、反作弊开关、扩展领地。 */
public final class GuildApi {
	private GuildApi() {
	}

	private static AozheGuild snapshot(GuildManager.Guild g) {
		if (g == null) {
			return null;
		}
		List<UUID> members = new ArrayList<>();
		for (String raw : g.members) {
			try {
				members.add(UUID.fromString(raw));
			} catch (IllegalArgumentException ignored) {
			}
		}
		UUID owner = null;
		try {
			owner = UUID.fromString(g.owner);
		} catch (IllegalArgumentException ignored) {
		}
		return new AozheGuild(g.id, g.name, owner, members, g.dimension,
				new BlockPos(g.coreX, g.coreY, g.coreZ), g.centerX(), g.centerZ(), g.halfSize, g.expansionLevel,
				g.shieldCurrent, g.shieldMax, g.coreCurrent, g.coreMax, g.antiCheat);
	}

	public static AozheGuild getGuildById(String id) {
		return snapshot(GuildManager.getGuild(id));
	}

	public static AozheGuild getGuildByPlayer(UUID playerId) {
		return snapshot(GuildManager.getGuildByPlayer(playerId));
	}

	public static AozheGuild getGuild(ServerPlayer player) {
		return player == null ? null : getGuildByPlayer(player.getUUID());
	}

	public static AozheGuild getGuildAt(ServerLevel level, double x, double z) {
		return level == null ? null : snapshot(GuildManager.getGuildAt(level, x, z));
	}

	public static boolean isInGuild(UUID playerId) {
		return GuildManager.getGuildByPlayer(playerId) != null;
	}

	public static boolean isMember(UUID playerId) {
		return isInGuild(playerId);
	}

	public static boolean isOwner(UUID playerId) {
		GuildManager.Guild g = GuildManager.getGuildByPlayer(playerId);
		return g != null && g.isOwner(playerId);
	}

	public static boolean areTeammates(UUID a, UUID b) {
		if (a == null || b == null) {
			return false;
		}
		if (a.equals(b)) {
			return true;
		}
		GuildManager.Guild g = GuildManager.getGuildByPlayer(a);
		return g != null && g.contains(b);
	}

	public static boolean isInTerritory(ServerLevel level, double x, double z) {
		return level != null && GuildManager.getGuildAt(level, x, z) != null;
	}

	public static boolean isProtectedMember(Entity entity) {
		return entity != null && GuildManager.isMemberAt(entity);
	}

	public static double distanceToBoundary(AozheGuild g, double x, double z) {
		if (g == null) {
			return Double.MAX_VALUE;
		}
		double dx = Math.max(g.centerX() - g.halfSize() - x, x - (g.centerX() + g.halfSize()));
		double dz = Math.max(g.centerZ() - g.halfSize() - z, z - (g.centerZ() + g.halfSize()));
		if (dx <= 0.0 && dz <= 0.0) {
			return 0.0;
		}
		double ox = Math.max(0.0, dx);
		double oz = Math.max(0.0, dz);
		return Math.sqrt(ox * ox + oz * oz);
	}

	// ===== 公会护盾 / 法术对接 API =====

	/** 玩家当前准星对准的最近非己方公会（20 格领地内、视角朝向），没有则返回 null。 */
	public static AozheGuild getAimedGuild(ServerPlayer caster) {
		if (caster == null || !(caster.level() instanceof ServerLevel level)) {
			return null;
		}
		return snapshot(GuildManager.findAimedGuild(level, caster));
	}

	/** 目标是否正在受公会保护罩保护（领地内本公会成员，或公会核心且护盾 > 0）。 */
	public static boolean isShieldProtected(Entity target) {
		return target instanceof net.minecraft.world.entity.LivingEntity living && GuildManager.isShieldProtected(living);
	}

	/**
	 * 第三方法术对瞄准中的非己方公会结算一次护盾伤害（破盾后打核心）；单次上限 100 万。
	 * 若通过 AozheSpell 注册且 isOffensive() 返回 true，框架会按 guildShieldDamage(context) 自动调用，无需手动调用。
	 */
	public static boolean strikeShieldAtAim(ServerPlayer caster, double estimatedDamage) {
		return GuildManager.strikeShieldAtAim(caster, estimatedDamage);
	}

	/** 定向光束被沿途首个非己方公会保护罩边界截断后的有效射程（maxRange 内未遇到护盾则原样返回）。 */
	public static double clipBeamByShield(ServerPlayer caster, ServerLevel level, net.minecraft.world.phys.Vec3 origin,
			net.minecraft.world.phys.Vec3 dir, double maxRange) {
		if (caster == null || level == null || origin == null || dir == null) {
			return Math.max(0.0, maxRange);
		}
		return GuildManager.clipBeamByShield(caster, level, origin, dir, maxRange, null);
	}

	/**
	 * 第三方直接改写生命值/非标准伤害路径的护盾兜底：若目标受非己方公会护盾保护，则扣护盾并返回 true，调用方应跳过后续扣血。
	 * 正常 LivingEntity.hurtServer 已由 ALLOW_DAMAGE 自动吸收，不需要调用本方法。
	 */
	public static boolean absorbSpellDamage(net.minecraft.world.entity.LivingEntity target, Entity attacker, double amount) {
		return GuildManager.tryAbsorbSpellDamage(target, attacker, amount);
	}

	// ===== 操作类 API（服务端执行，内部按控制中心规则校验） =====

	public static boolean createGuild(ServerPlayer player, BlockPos center) {
		return player != null && center != null && GuildManager.createGuild(player, center);
	}

	public static boolean renameGuild(ServerPlayer leader, String newName) {
		if (leader == null || newName == null) {
			return false;
		}
		GuildManager.Guild g = GuildManager.getGuildByPlayer(leader.getUUID());
		if (g == null || !g.isOwner(leader.getUUID())) {
			return false;
		}
		String n = newName.trim();
		if (n.isEmpty() || n.length() > 24) {
			return false;
		}
		GuildManager.handleAction(leader, "rename", n);
		return n.equals(g.name);
	}

	public static boolean invitePlayer(ServerPlayer leader, ServerPlayer target) {
		if (leader == null || target == null) {
			return false;
		}
		GuildManager.Guild g = GuildManager.getGuildByPlayer(leader.getUUID());
		if (g == null || !g.isOwner(leader.getUUID()) || GuildManager.getGuildByPlayer(target.getUUID()) != null) {
			return false;
		}
		GuildManager.handleAction(leader, "invite", target.getUUID().toString());
		return g.contains(target.getUUID());
	}

	public static boolean kickMember(ServerPlayer leader, UUID targetId) {
		if (leader == null || targetId == null) {
			return false;
		}
		GuildManager.Guild g = GuildManager.getGuildByPlayer(leader.getUUID());
		if (g == null || !g.isOwner(leader.getUUID()) || g.owner.equals(targetId.toString())) {
			return false;
		}
		if (!g.contains(targetId)) {
			return false;
		}
		GuildManager.handleAction(leader, "kick", targetId.toString());
		return !g.contains(targetId);
	}

	public static boolean setAntiCheat(ServerPlayer leader, boolean enabled) {
		if (leader == null) {
			return false;
		}
		GuildManager.Guild g = GuildManager.getGuildByPlayer(leader.getUUID());
		if (g == null || !g.isOwner(leader.getUUID())) {
			return false;
		}
		if (g.antiCheat != enabled) {
			GuildManager.handleAction(leader, "toggle_anticheat", "");
		}
		return g.antiCheat == enabled;
	}

	/** 消耗会长背包 1 个公会级心扩展领地：边长 +20、保护罩上限 +2000 万并回复相同数值、核心上限 +1000 万并回满。 */
	public static boolean expandTerritory(ServerPlayer leader) {
		if (leader == null) {
			return false;
		}
		GuildManager.Guild g = GuildManager.getGuildByPlayer(leader.getUUID());
		if (g == null || !g.isOwner(leader.getUUID())) {
			return false;
		}
		int before = g.expansionLevel;
		GuildManager.handleAction(leader, "expand", "");
		return g.expansionLevel > before;
	}
}
