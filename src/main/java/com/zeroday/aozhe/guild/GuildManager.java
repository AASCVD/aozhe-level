package com.zeroday.aozhe.guild;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.AozheGuildEntities;
import com.zeroday.aozhe.entity.GuildCoreEntity;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.network.GuildPayloads;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.spell.CastRuntime;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 奥法师工会与领地系统：徽章创建、保护罩、控制中心、成员/反作弊/扩张、核心摧毁。 */
public final class GuildManager {
	public static final double BASE_SHIELD = 60_000_000.0;
	public static final double SHIELD_PER_EXPAND = 20_000_000.0;
	public static final double BASE_CORE = 10_000_000.0;
	public static final double CORE_PER_EXPAND = 10_000_000.0;
	public static final double MAX_DAMAGE_PER_HIT = 1_000_000.0;
	public static final int BASE_HALF_SIZE = 20;
	public static final int HALF_SIZE_PER_EXPAND = 10; // 边长 +20 格
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final Type GUILD_LIST_TYPE = new TypeToken<List<Guild>>() { }.getType();
	private static final List<Guild> GUILDS = new ArrayList<>();
	private static final Map<String, GuildCoreEntity> CORES = new HashMap<>();
	private static final Map<String, com.zeroday.aozhe.entity.SpellVfxEntity> SHIELD_VFX = new HashMap<>();
	private static final Map<UUID, Long> LAST_PUSH_MSG = new HashMap<>();
	private static final Map<UUID, Long> LAST_PROTECT_MSG = new HashMap<>();
	private static final Map<UUID, Long> LAST_SHIELD_HIT_MSG = new HashMap<>();
	private static final Identifier BUFF_SPEED_ID = Identifier.fromNamespaceAndPath(AozheMod.MOD_ID, "guild_territory_speed");
	private static final Identifier BUFF_JUMP_ID = Identifier.fromNamespaceAndPath(AozheMod.MOD_ID, "guild_territory_jump");
	private static int tickCounter;
	private static MinecraftServer serverRef;

	private GuildManager() {
	}

	public static final class Guild {
		public String id = "";
		public String name = "未命名工会";
		public String owner = "";
		public String ownerName = "";
		public List<String> members = new ArrayList<>();
		public String dimension = "minecraft:overworld";
		public int coreX;
		public int coreY;
		public int coreZ;
		public int expansionLevel;
		public int halfSize = BASE_HALF_SIZE;
		public double shieldMax = BASE_SHIELD;
		public double shieldCurrent = BASE_SHIELD;
		public double coreMax = BASE_CORE;
		public double coreCurrent = BASE_CORE;
		public boolean antiCheat = true;

		public boolean contains(UUID uuid) {
			return uuid != null && members.contains(uuid.toString());
		}

		public boolean isOwner(UUID uuid) {
			return uuid != null && owner.equals(uuid.toString());
		}

		public double centerX() {
			return coreX + 0.5;
		}

		public double centerZ() {
			return coreZ + 0.5;
		}
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(GuildManager::load);
		ServerLifecycleEvents.SERVER_STOPPING.register(GuildManager::save);
		ServerTickEvents.END_SERVER_TICK.register(GuildManager::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(GuildManager::allowDamage);
		// 公会领地保护：非公会成员无法破坏领地内方块
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
			if (!(world instanceof ServerLevel level)) {
				return true;
			}
			Guild g = getGuildAt(level, pos.getX() + 0.5, pos.getZ() + 0.5);
			if (g == null || g.contains(player.getUUID())) {
				return true;
			}
			if (player instanceof ServerPlayer sp) {
				notifyProtected(sp, "message.aozhe.guild.protect_break");
			}
			return false;
		});
		// 公会领地保护：非公会成员无法打开箱子/使用方块（含放置方块）
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (!(world instanceof ServerLevel level)) {
				return InteractionResult.PASS;
			}
			net.minecraft.core.BlockPos pos = hitResult.getBlockPos();
			Guild g = getGuildAt(level, pos.getX() + 0.5, pos.getZ() + 0.5);
			if (g == null || g.contains(player.getUUID())) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer sp) {
				notifyProtected(sp, "message.aozhe.guild.protect_interact");
			}
			return InteractionResult.FAIL;
		});
	}

	private static void notifyProtected(ServerPlayer player, String key) {
		long now = player.level().getGameTime();
		Long last = LAST_PROTECT_MSG.get(player.getUUID());
		if (last == null || now - last >= 20) {
			LAST_PROTECT_MSG.put(player.getUUID(), now);
			player.sendSystemMessage(Component.translatable(key), true);
		}
	}

	/** 玩家是否站在自己所属公会的领地范围内。 */
	public static boolean isInOwnTerritory(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		Guild g = getGuildByPlayer(player.getUUID());
		if (g == null) {
			return false;
		}
		if (!player.level().dimension().identifier().toString().equals(g.dimension)) {
			return false;
		}
		double x = player.getX();
		double z = player.getZ();
		double cx = g.centerX();
		double cz = g.centerZ();
		return x >= cx - g.halfSize && x < cx + g.halfSize && z >= cz - g.halfSize && z < cz + g.halfSize;
	}

	/** 领地法力恢复倍率：成员在自己公会领地内 +40%。 */
	public static double manaRegenMultiplier(ServerPlayer player) {
		return isInOwnTerritory(player) ? 1.4 : 1.0;
	}

	private static void updateBuff(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			Identifier id, boolean active) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		boolean has = instance.hasModifier(id);
		if (active && !has) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (!active && has) {
			instance.removeModifier(id);
		}
	}

	/** 领地增益：成员在自己公会领地内移动速度 +15%、跳跃距离（跃起强度）+15%，离开或退会即移除。 */
	private static void applyTerritoryBuffs(ServerPlayer player) {
		boolean inside = isInOwnTerritory(player);
		updateBuff(player, Attributes.MOVEMENT_SPEED, BUFF_SPEED_ID, inside);
		updateBuff(player, Attributes.JUMP_STRENGTH, BUFF_JUMP_ID, inside);
	}

	private static Path file(MinecraftServer server) {
		// 必须按存档隔离：旧版getServerDirectory()在版本/运行目录，导致所有新世界共用同一份公会数据
		return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("aozhe_guilds.json");
	}

	public static synchronized void load(MinecraftServer server) {
		serverRef = server;
		GUILDS.clear();
		CORES.clear();
		SHIELD_VFX.clear();
		LAST_PUSH_MSG.clear();
		LAST_PROTECT_MSG.clear();
		LAST_SHIELD_HIT_MSG.clear();
		try {
			Path path = file(server);
			if (Files.exists(path)) {
				String json = Files.readString(path, StandardCharsets.UTF_8);
				List<Guild> loaded = GSON.fromJson(json, GUILD_LIST_TYPE);
				if (loaded != null) {
					for (Guild g : loaded) {
						if (g == null || g.id == null || g.id.isEmpty()) {
							continue;
						}
						if (g.members == null) {
							g.members = new ArrayList<>();
						}
						g.halfSize = Math.max(BASE_HALF_SIZE, g.halfSize);
						g.shieldMax = Math.max(1.0, g.shieldMax);
						g.shieldCurrent = Math.max(0.0, Math.min(g.shieldMax, g.shieldCurrent));
						g.coreMax = Math.max(1.0, g.coreMax);
						g.coreCurrent = Math.max(0.0, Math.min(g.coreMax, g.coreCurrent));
						GUILDS.add(g);
					}
				}
			}
		} catch (Exception ex) {
			AozheMod.LOGGER.error("Failed to load guilds: {}", ex.toString());
		}
	}

	public static synchronized void save(MinecraftServer server) {
		if (server == null) {
			return;
		}
		try {
			Files.writeString(file(server), GSON.toJson(GUILDS, GUILD_LIST_TYPE) + "\n", StandardCharsets.UTF_8);
		} catch (IOException ex) {
			AozheMod.LOGGER.error("Failed to save guilds: {}", ex.toString());
		}
	}

	public static Guild getGuild(String id) {
		if (id == null) {
			return null;
		}
		for (Guild g : GUILDS) {
			if (g.id.equals(id)) {
				return g;
			}
		}
		return null;
	}

	public static Guild getGuildByPlayer(UUID uuid) {
		if (uuid == null) {
			return null;
		}
		for (Guild g : GUILDS) {
			if (g.contains(uuid)) {
				return g;
			}
		}
		return null;
	}

	public static Guild getGuildAt(Level level, double x, double z) {
		String dim = level.dimension().identifier().toString();
		for (Guild g : GUILDS) {
			if (!g.dimension.equals(dim)) {
				continue;
			}
			double cx = g.centerX();
			double cz = g.centerZ();
			if (x >= cx - g.halfSize && x < cx + g.halfSize && z >= cz - g.halfSize && z < cz + g.halfSize) {
				return g;
			}
		}
		return null;
	}

	public static boolean isMemberAt(Entity entity) {
		Guild g = getGuildAt(entity.level(), entity.getX(), entity.getZ());
		return g != null && g.contains(entity.getUUID());
	}

	private static boolean overlaps(String dim, double cx, double cz, int half, Guild ignore) {
		for (Guild g : GUILDS) {
			if (g == ignore || !g.dimension.equals(dim)) {
				continue;
			}
			if (Math.abs(g.centerX() - cx) < (g.halfSize + half) && Math.abs(g.centerZ() - cz) < (g.halfSize + half)) {
				return true;
			}
		}
		return false;
	}

	public static boolean createGuild(ServerPlayer player, BlockPos center) {
		if (getGuildByPlayer(player.getUUID()) != null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.already_in_guild"));
			return false;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		String dim = level.dimension().identifier().toString();
		double cx = center.getX() + 0.5;
		double cz = center.getZ() + 0.5;
		if (overlaps(dim, cx, cz, BASE_HALF_SIZE, null)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.overlap"));
			return false;
		}
		Guild g = new Guild();
		g.id = UUID.randomUUID().toString();
		String defaultName = player.getName().getString() + "的工会";
		if (defaultName.length() > 24) {
			defaultName = defaultName.substring(0, 24);
		}
		g.name = defaultName;
		g.owner = player.getUUID().toString();
		g.ownerName = baseName(player);
		g.members.add(player.getUUID().toString());
		g.dimension = dim;
		g.coreX = center.getX();
		g.coreY = center.getY();
		g.coreZ = center.getZ();
		g.expansionLevel = 0;
		g.halfSize = BASE_HALF_SIZE;
		g.shieldMax = BASE_SHIELD;
		g.shieldCurrent = BASE_SHIELD;
		g.coreMax = BASE_CORE;
		g.coreCurrent = BASE_CORE;
		g.antiCheat = true;
		GUILDS.add(g);
		spawnCore(g, level);
		ensureShieldVfx(g, level.getServer());
		save(level.getServer());
		player.sendSystemMessage(Component.translatable("message.aozhe.guild.created", g.name));
		// 会长创建公会完毕后自动获得一枚本公会勋章
		GuildMedals.giveMedal(player, g);
		sendState(player, g, true);
		return true;
	}

	private static void spawnCore(Guild g, ServerLevel level) {
		GuildCoreEntity existing = CORES.get(g.id);
		if (existing != null && !existing.isRemoved()) {
			return;
		}
		GuildCoreEntity core = new GuildCoreEntity(AozheGuildEntities.GUILD_CORE, level);
		core.configureGuild(g.id, g.name, g.coreMax, g.coreCurrent);
		core.setPos(g.centerX(), g.coreY, g.centerZ());
		core.setOldPosAndRot();
		if (level.addFreshEntity(core)) {
			CORES.put(g.id, core);
		}
	}

	private static void ensureCores(MinecraftServer server) {
		for (Guild g : new ArrayList<>(GUILDS)) {
			ensureShieldVfx(g, server);
			GuildCoreEntity core = CORES.get(g.id);
			if (core != null && !core.isRemoved()) {
				continue;
			}
			CORES.remove(g.id);
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(g.dimension)));
			if (level != null) {
				BlockPos pos = new BlockPos(g.coreX, g.coreY, g.coreZ);
				if (level.isLoaded(pos)) {
					spawnCore(g, level);
				}
			}
		}
	}

	/** 维护公会保护罩边界特效实体（半边长同步到 vfxStyle；破罩/解散时移除）。 */
	private static void ensureShieldVfx(Guild g, MinecraftServer server) {
		SpellVfxEntity vfx = SHIELD_VFX.get(g.id);
		boolean need = g.shieldCurrent > 0.0;
		if (!need) {
			if (vfx != null && !vfx.isRemoved()) {
				vfx.discard();
			}
			SHIELD_VFX.remove(g.id);
			return;
		}
		if (vfx != null && !vfx.isRemoved()) {
			if (vfx.syncedVfxStyle() != g.halfSize) {
				vfx.setVfxStyle(g.halfSize);
			}
			return;
		}
		SHIELD_VFX.remove(g.id);
		ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(g.dimension)));
		if (level == null) {
			return;
		}
		if (!level.isLoaded(new BlockPos(g.coreX, g.coreY, g.coreZ))) {
			return;
		}
		SpellVfxEntity shield = new SpellVfxEntity(com.zeroday.aozhe.entity.SpellVfxEntities.GUILD_SHIELD_VFX, level);
		shield.setPos(g.centerX(), g.coreY, g.centerZ());
		shield.setOldPosAndRot();
		shield.setVfxStyle(g.halfSize);
		if (level.addFreshEntity(shield)) {
			SHIELD_VFX.put(g.id, shield);
		}
	}

	private static void tick(MinecraftServer server) {
		serverRef = server;
		tickCounter++;
		if (tickCounter % 20 == 0) {
			GuildMedals.tick(server);
		}
		if (tickCounter % 20 == 0) {
			ensureCores(server);
			regenerateFromConcentration(server);
			for (ServerPlayer online : server.getPlayerList().getPlayers()) {
				applyDisplayName(online);
			}
		}
		if (tickCounter % 10 == 0) {
			enforceMobBounds(server);
		}
		// 反作弊：非公会成员无法进入领地（行走/传送/末影珍珠/坐骑等最终都按每 tick 位置强制拉出边界）
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			applyTerritoryBuffs(player);
			if (player.isSpectator()) {
				continue;
			}
			for (Guild g : GUILDS) {
				if (!g.antiCheat || g.contains(player.getUUID())) {
					continue;
				}
				if (!player.level().dimension().identifier().toString().equals(g.dimension)) {
					continue;
				}
				pushOutIfInside(g, player);
			}
		}
	}

	/** 公会保护罩与核心每秒按公会中心所在位置的奥法浓度恢复生命值。
	 *  浓度归一化0..1：保护罩每秒恢复0.02%~0.50%最大护盾；核心每秒恢复0.01%~0.25%最大核心生命。 */
	private static void regenerateFromConcentration(MinecraftServer server) {
		for (Guild g : new ArrayList<>(GUILDS)) {
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.tryParse(g.dimension)));
			if (level == null) {
				continue;
			}
			double cx = g.centerX();
			double cz = g.centerZ();
			double normalized = Math.max(0.0, Math.min(1.0, com.zeroday.aozhe.ArcaneConcentration.normalizedAt(level, cx, cz)));
			double oldShield = g.shieldCurrent;
			double oldCore = g.coreCurrent;
			double shieldRate = 0.0002 + 0.0048 * normalized;
			double coreRate = 0.0001 + 0.0024 * normalized;
			if (g.shieldCurrent < g.shieldMax) {
				g.shieldCurrent = Math.min(g.shieldMax, g.shieldCurrent + g.shieldMax * shieldRate);
			}
			if (g.coreCurrent > 0.0 && g.coreCurrent < g.coreMax) {
				g.coreCurrent = Math.min(g.coreMax, g.coreCurrent + g.coreMax * coreRate);
			}
			if (g.shieldCurrent != oldShield || g.coreCurrent != oldCore) {
				ensureShieldVfx(g, server);
				GuildCoreEntity core = CORES.get(g.id);
				if (core != null && !core.isRemoved()) {
					core.setHealth((float) Math.max(1.0, Math.min(g.coreMax, g.coreCurrent)));
				}
				for (ServerPlayer online : server.getPlayerList().getPlayers()) {
					if (g.contains(online.getUUID())) {
						sendState(online, g, false);
					}
				}
			}
		}
	}

	/** 领地内不生成怪物且怪物无法进入：定期把已进入领地范围的敌对怪物推到最近边界外。 */
	private static void enforceMobBounds(MinecraftServer server) {
		for (Guild g : GUILDS) {
			if (!g.antiCheat) {
				continue;
			}
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(g.dimension)));
			if (level == null) {
				continue;
			}
			double cx = g.centerX();
			double cz = g.centerZ();
			double minX = cx - g.halfSize;
			double maxX = cx + g.halfSize;
			double minZ = cz - g.halfSize;
			double maxZ = cz + g.halfSize;
			net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(minX, g.coreY - 64.0, minZ,
					maxX, g.coreY + 64.0, maxZ);
			List<net.minecraft.world.entity.Mob> mobs = level.getEntitiesOfClass(
					net.minecraft.world.entity.Mob.class, box,
					e -> e instanceof net.minecraft.world.entity.monster.Enemy
							&& !(e instanceof GuildCoreEntity) && e.isAlive() && !e.isRemoved());
			for (net.minecraft.world.entity.Mob mob : mobs) {
				net.minecraft.world.entity.Entity entity = mob;
				if (entity.level() != level) {
					continue;
				}
				double x = entity.getX();
				double z = entity.getZ();
				if (x < minX || x >= maxX || z < minZ || z >= maxZ) {
					continue;
				}
				double dl = x - minX;
				double dr = maxX - x;
				double dn = z - minZ;
				double ds = maxZ - z;
				double best = Math.min(Math.min(dl, dr), Math.min(dn, ds));
				double nx = x;
				double nz = z;
				if (best == dl) {
					nx = minX - 1.2;
				} else if (best == dr) {
					nx = maxX + 1.2;
				} else if (best == dn) {
					nz = minZ - 1.2;
				} else {
					nz = maxZ + 1.2;
				}
				entity.stopRiding();
				entity.setDeltaMovement(0.0, entity.getDeltaMovement().y, 0.0);
				entity.teleportTo(nx, entity.getY(), nz);
			}
		}
	}

	private static void pushOutIfInside(Guild g, ServerPlayer player) {
		double cx = g.centerX();
		double cz = g.centerZ();
		double x = player.getX();
		double z = player.getZ();
		double minX = cx - g.halfSize;
		double maxX = cx + g.halfSize;
		double minZ = cz - g.halfSize;
		double maxZ = cz + g.halfSize;
		if (x < minX || x >= maxX || z < minZ || z >= maxZ) {
			return;
		}
		double dl = x - minX;
		double dr = maxX - x;
		double dn = z - minZ;
		double ds = maxZ - z;
		double best = Math.min(Math.min(dl, dr), Math.min(dn, ds));
		double nx = x;
		double nz = z;
		if (best == dl) {
			nx = minX - 0.8;
		} else if (best == dr) {
			nx = maxX + 0.8;
		} else if (best == dn) {
			nz = minZ - 0.8;
		} else {
			nz = maxZ + 0.8;
		}
		player.stopRiding();
		player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
		player.teleportTo(nx, player.getY(), nz);
		long now = player.level().getGameTime();
		Long last = LAST_PUSH_MSG.get(player.getUUID());
		if (last == null || now - last >= 20) {
			LAST_PUSH_MSG.put(player.getUUID(), now);
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.territory_blocked"), true);
		}
	}

	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (!(victim.level() instanceof ServerLevel level)) {
			return true;
		}
		if (victim instanceof GuildCoreEntity) {
			return true; // 核心自行处理（会长/同公会免疫、保护罩吸收、单次 1M 上限）
		}
		Entity attacker = source.getEntity();
		// 同公会玩家之间（含法术/近战）互相免疫伤害；辅助类法术不走伤害事件因此仍可对队友使用
		if (victim instanceof ServerPlayer victimPlayer && attacker instanceof ServerPlayer attackerPlayer
				&& !victimPlayer.getUUID().equals(attackerPlayer.getUUID())) {
			Guild gv = getGuildByPlayer(victimPlayer.getUUID());
			if (gv != null && gv.contains(attackerPlayer.getUUID())) {
				return false;
			}
		}
		Guild g = getGuildAt(level, victim.getX(), victim.getZ());
		if (g != null && g.contains(victim.getUUID())) {
			boolean internal = attacker instanceof LivingEntity living && g.contains(living.getUUID());
			if (!internal && g.shieldCurrent > 0.0) {
				damageShield(g, amount, attacker instanceof ServerPlayer sp ? sp : null, level);
				// 生物（如巨牛）攻击公会成员时原逻辑只通知 ServerPlayer 攻击者，受害者看不到伤害被保护罩吸收；
				// 这里给受保护的成员本人动作栏提示，避免误以为攻击没有伤害。
				if (!(attacker instanceof ServerPlayer) && victim instanceof ServerPlayer protectedPlayer) {
					long now = level.getGameTime();
					Long last = LAST_SHIELD_HIT_MSG.get(protectedPlayer.getUUID());
					if (last == null || now - last >= 10) {
						LAST_SHIELD_HIT_MSG.put(protectedPlayer.getUUID(), now);
						protectedPlayer.sendSystemMessage(Component.translatable("message.aozhe.guild.shield_absorbed",
								fmt(amount), fmt(g.shieldCurrent), fmt(g.shieldMax)), true);
					}
				}
				return false;
			}
		}
		return true;
	}

	public static void damageShield(Guild g, double amount, ServerPlayer attacker, ServerLevel level) {
		if (g == null || g.shieldCurrent <= 0.0 || amount <= 0.0) {
			return;
		}
		double dmg = Math.min(MAX_DAMAGE_PER_HIT, amount);
		g.shieldCurrent = Math.max(0.0, g.shieldCurrent - dmg);
		if (level != null) {
			level.playSound(null, g.centerX(), g.coreY + 1.0, g.centerZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.8F, 0.7F);
			save(level.getServer());
		}
		if (attacker != null) {
			long now = level != null ? level.getGameTime() : 0L;
			Long last = LAST_SHIELD_HIT_MSG.get(attacker.getUUID());
			if (last == null || now - last >= 10) {
				LAST_SHIELD_HIT_MSG.put(attacker.getUUID(), now);
				attacker.sendSystemMessage(Component.translatable("message.aozhe.guild.shield_hit",
						fmt(dmg), fmt(g.shieldCurrent), fmt(g.shieldMax)), true);
			}
		}
		if (g.shieldCurrent <= 0.0 && level != null) {
			SpellVfxEntity shieldVfx = SHIELD_VFX.remove(g.id);
			if (shieldVfx != null && !shieldVfx.isRemoved()) {
				shieldVfx.discard();
			}
			broadcast(g, Component.translatable("message.aozhe.guild.shield_broken"), level.getServer());
		}
	}

	/** 圣光炮等定向光束：计算射线被非成员公会保护罩边界截断后的有效射程，并输出首个命中的公会。 */
	public static double clipBeamByShield(ServerPlayer caster, ServerLevel level, Vec3 origin, Vec3 dir,
			double maxRange, Guild[] hitOut) {
		String dim = level.dimension().identifier().toString();
		double best = maxRange;
		Guild bestGuild = null;
		for (Guild g : GUILDS) {
			if (!g.dimension.equals(dim) || g.contains(caster.getUUID()) || g.shieldCurrent <= 0.0) {
				continue;
			}
			double cx = g.centerX();
			double cz = g.centerZ();
			double minX = cx - g.halfSize;
			double maxX = cx + g.halfSize;
			double minZ = cz - g.halfSize;
			double maxZ = cz + g.halfSize;
			// 起点已在领地内部（如关闭反作弊时）不按边界截断，内部伤害由成员/核心受击保护罩吸收
			if (origin.x >= minX && origin.x <= maxX && origin.z >= minZ && origin.z <= maxZ) {
				continue;
			}
			double tmin = 0.0;
			double tmax = maxRange;
			boolean miss = false;
			if (Math.abs(dir.x) < 1.0E-9) {
				if (origin.x < minX || origin.x > maxX) {
					miss = true;
				}
			} else {
				double t1 = (minX - origin.x) / dir.x;
				double t2 = (maxX - origin.x) / dir.x;
				if (t1 > t2) {
					double tmp = t1; t1 = t2; t2 = tmp;
				}
				tmin = Math.max(tmin, t1);
				tmax = Math.min(tmax, t2);
			}
			if (!miss) {
				if (Math.abs(dir.z) < 1.0E-9) {
					if (origin.z < minZ || origin.z > maxZ) {
						miss = true;
					}
				} else {
					double t1 = (minZ - origin.z) / dir.z;
					double t2 = (maxZ - origin.z) / dir.z;
					if (t1 > t2) {
						double tmp = t1; t1 = t2; t2 = tmp;
					}
					tmin = Math.max(tmin, t1);
					tmax = Math.min(tmax, t2);
				}
			}
			if (!miss && tmin <= tmax && tmax >= 0.0 && tmin >= 0.0 && tmin < best) {
				best = tmin;
				bestGuild = g;
			}
		}
		if (hitOut != null && hitOut.length > 0) {
			hitOut[0] = bestGuild;
		}
		return Math.max(0.0, best);
	}

	/** 弹射物撞上保护罩的结果：命中的公会与边界交点（用于在交点播放命中特效）。 */
	public record ShieldBlock(Guild guild, Vec3 point) {
	}

	/** 保护罩实际阻挡体积：水平与领地一致的方形柱体，竖直范围与可视能量幕墙一致（核心上方 18 格）。 */
	private static net.minecraft.world.phys.AABB shieldBox(Guild g) {
		double cx = g.centerX();
		double cz = g.centerZ();
		return new net.minecraft.world.phys.AABB(cx - g.halfSize, g.coreY - 1.0, cz - g.halfSize,
				cx + g.halfSize, g.coreY + 18.0, cz + g.halfSize);
	}

	/** 线段从保护罩外进入罩内的首个边界交点；起点已在罩内或完全未穿过时返回 null。 */
	public static Vec3 clipShieldEntry(Guild g, Vec3 from, Vec3 to) {
		if (g == null || from == null || to == null) {
			return null;
		}
		net.minecraft.world.phys.AABB box = shieldBox(g).inflate(0.35, 0.0, 0.35);
		if (box.contains(from)) {
			return null;
		}
		return box.clip(from, to).orElse(null);
	}

	/**
	 * 阻挡穿透保护罩的弹射物（剑刃/震荡箭/雷矛/自然爆法球等）：弹射物从罩外飞到罩内时在边界截停，
	 * 按弹射物本次真实伤害扣保护罩并返回命中点；发射者属于该公会（或起点已在罩内）不拦截。
	 */
	public static ShieldBlock interceptProjectile(ServerLevel level, UUID ownerId, Entity ownerEntity, Vec3 from, Vec3 to, double damage) {
		if (level == null || from == null || to == null || !(damage > 0.0) || !Double.isFinite(damage)) {
			return null;
		}
		String dim = level.dimension().identifier().toString();
		UUID effectiveOwner = ownerId != null ? ownerId : (ownerEntity != null ? ownerEntity.getUUID() : null);
		Guild best = null;
		Vec3 bestPoint = null;
		double bestDistSq = Double.MAX_VALUE;
		for (Guild g : GUILDS) {
			if (!g.dimension.equals(dim) || g.shieldCurrent <= 0.0) {
				continue;
			}
			if (effectiveOwner != null && g.contains(effectiveOwner)) {
				continue;
			}
			Vec3 hit = clipShieldEntry(g, from, to);
			if (hit == null) {
				continue;
			}
			double distSq = from.distanceToSqr(hit);
			if (distSq < bestDistSq) {
				bestDistSq = distSq;
				best = g;
				bestPoint = hit;
			}
		}
		if (best == null || bestPoint == null) {
			return null;
		}
		ServerPlayer attacker = ownerEntity instanceof ServerPlayer sp ? sp : null;
		damageShield(best, Math.min(MAX_DAMAGE_PER_HIT, damage), attacker, level);
		return new ShieldBlock(best, bestPoint);
	}

	/** 玩家施放攻击类法术并瞄准领地时，对保护罩（或破罩后的核心）造成伤害，单次最多 1,000,000。 */
	public static void onSpellCast(ServerPlayer caster, Identifier spellId, CastRuntime runtime) {
		if (spellId == null || runtime == null || !isOffensiveSpell(spellId)) {
			return;
		}
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		double estimate = Math.min(MAX_DAMAGE_PER_HIT,
				Math.max(1.0, 1000.0 * Math.max(0.0, runtime.damageMultiplier()) + Math.max(0.0, runtime.flatDamageBonus())));
		strikeShieldAtAim(caster, estimate);
	}

	/**
	 * 开放给第三方 API 法术：施法者准星瞄准某个非己方公会领地时，对保护罩（破罩后对核心）结算一次护盾伤害。
	 * 单次最多 MAX_DAMAGE_PER_HIT（100 万）；不会伤害己方公会。返回是否命中护盾或核心。
	 */
	public static boolean strikeShieldAtAim(ServerPlayer caster, double estimatedDamage) {
		if (caster == null || !(caster.level() instanceof ServerLevel level) || !(estimatedDamage > 0.0)) {
			return false;
		}
		Guild target = findAimedGuild(level, caster);
		if (target == null) {
			return false;
		}
		double estimate = Math.min(MAX_DAMAGE_PER_HIT, Math.max(1.0, estimatedDamage));
		if (target.shieldCurrent > 0.0) {
			damageShield(target, estimate, caster, level);
		} else {
			damageCore(target, estimate, caster, level);
		}
		return true;
	}

	/** 目标是否正处于所在公会领地内、且该公会保护罩仍有效（护盾保护对象）。 */
	public static boolean isShieldProtected(LivingEntity victim) {
		if (victim == null || !(victim.level() instanceof ServerLevel level)) {
			return false;
		}
		if (victim instanceof GuildCoreEntity core) {
			Guild g = getGuild(core.guildId());
			return g != null && g.shieldCurrent > 0.0;
		}
		Guild g = getGuildAt(level, victim.getX(), victim.getZ());
		return g != null && g.shieldCurrent > 0.0 && g.contains(victim.getUUID());
	}

	/**
	 * 开放给第三方 API 的自定义伤害路径：若目标受公会保护罩保护且攻击者不是同公会成员，则把 amount 计入保护罩并返回 true
	 * （调用方应放弃后续直接扣血/自定义效果）。普通 LivingEntity.hurtServer 已由 ALLOW_DAMAGE 自动拦截，无需重复调用。
	 * 同公会成员、盾已破、目标不在领地内或非保护对象返回 false。
	 */
	public static boolean tryAbsorbSpellDamage(LivingEntity victim, Entity attacker, double amount) {
		if (victim == null || !(victim.level() instanceof ServerLevel level) || !(amount > 0.0)) {
			return false;
		}
		ServerPlayer attackerPlayer = attacker instanceof ServerPlayer sp ? sp : null;
		if (victim instanceof GuildCoreEntity core) {
			Guild g = getGuild(core.guildId());
			if (g == null || g.shieldCurrent <= 0.0 || (attacker != null && g.contains(attacker.getUUID()))) {
				return false;
			}
			damageShield(g, amount, attackerPlayer, level);
			return true;
		}
		Guild g = getGuildAt(level, victim.getX(), victim.getZ());
		if (g == null || g.shieldCurrent <= 0.0 || !g.contains(victim.getUUID())) {
			return false;
		}
		boolean internal = attacker instanceof LivingEntity living && g.contains(living.getUUID());
		if (internal) {
			return false;
		}
		damageShield(g, amount, attackerPlayer, level);
		return true;
	}

	/** 内置通过施法入口主动结算公会护盾预估伤害的法术路径（含自然爆）。 */
	public static boolean isOffensiveSpell(Identifier id) {
		if (id == null) {
			return false;
		}
		String path = id.getPath();
		return path.equals("blade") || path.equals("thunder") || path.equals("ice_hammer") || path.equals("fire_oil")
				|| path.equals("shock_arrow") || path.equals("frost_trap") || path.equals("thunder_spear")
				|| path.equals("falling_ice") || path.equals("nature_burst");
	}

	public static Guild findAimedGuild(ServerLevel level, ServerPlayer caster) {
		String dim = level.dimension().identifier().toString();
		var look = caster.getViewVector(1.0F);
		Guild best = null;
		double bestDist = Double.MAX_VALUE;
		for (Guild g : GUILDS) {
			if (!g.dimension.equals(dim) || g.contains(caster.getUUID())) {
				continue;
			}
			double cx = g.centerX();
			double cz = g.centerZ();
			double minX = cx - g.halfSize;
			double maxX = cx + g.halfSize;
			double minZ = cz - g.halfSize;
			double maxZ = cz + g.halfSize;
			double dxOut = Math.max(0.0, Math.max(minX - caster.getX(), caster.getX() - maxX));
			double dzOut = Math.max(0.0, Math.max(minZ - caster.getZ(), caster.getZ() - maxZ));
			double outsideDist = Math.sqrt(dxOut * dxOut + dzOut * dzOut);
			if (outsideDist > 20.0) {
				continue;
			}
			double vx = cx - caster.getX();
			double vz = cz - caster.getZ();
			double len = Math.sqrt(vx * vx + vz * vz);
			if (len > 1.0E-4) {
				double dot = (look.x * vx + look.z * vz) / len;
				if (dot < 0.15) {
					continue;
				}
			}
			double centerDist = len;
			if (centerDist < bestDist) {
				bestDist = centerDist;
				best = g;
			}
		}
		return best;
	}

	private static void damageCore(Guild g, double amount, ServerPlayer attacker, ServerLevel level) {
		double dmg = Math.min(MAX_DAMAGE_PER_HIT, Math.max(0.0, amount));
		if (dmg <= 0.0) {
			return;
		}
		g.coreCurrent = Math.max(0.0, g.coreCurrent - dmg);
		GuildCoreEntity core = CORES.get(g.id);
		if (core != null && !core.isRemoved()) {
			core.setHealth((float) Math.max(0.0, Math.min(g.coreMax, g.coreCurrent)));
		}
		if (attacker != null) {
			attacker.sendSystemMessage(Component.translatable("message.aozhe.guild.core_hit",
					fmt(dmg), fmt(g.coreCurrent), fmt(g.coreMax)), true);
		}
		save(level.getServer());
		if (g.coreCurrent <= 0.0) {
			destroyGuild(g, attacker, level.getServer());
		}
	}

	public static void destroyGuild(Guild g, ServerPlayer breaker, MinecraftServer server) {
		if (g == null || !GUILDS.remove(g)) {
			return;
		}
		GuildCoreEntity core = CORES.remove(g.id);
		if (core != null && !core.isRemoved()) {
			core.discard();
		}
		SpellVfxEntity shieldVfx = SHIELD_VFX.remove(g.id);
		if (shieldVfx != null && !shieldVfx.isRemoved()) {
			shieldVfx.discard();
		}
		GuildMedals.onGuildRemoved(g, server);
		broadcast(g, Component.translatable("message.aozhe.guild.destroyed"), server);
		if (server != null) {
			for (String id : g.members) {
				ServerPlayer m = onlineByUuid(server, id);
				if (m != null) {
					applyDisplayName(m);
				}
			}
		}
		if (breaker != null) {
			breaker.sendSystemMessage(Component.translatable("message.aozhe.guild.destroyed_by_you"));
		}
		save(server);
	}

	private static void broadcast(Guild g, Component message, MinecraftServer server) {
		if (server == null) {
			return;
		}
		for (String id : g.members) {
			try {
				ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(id));
				if (p != null) {
					p.sendSystemMessage(message);
				}
			} catch (IllegalArgumentException ignored) {
			}
		}
	}

	/** 公会成员头顶名字：显示 [公会名] 玩家原本名字；无公会时恢复原版名字。 */
	public static void applyDisplayName(ServerPlayer player) {
		if (player == null) {
			return;
		}
		Guild g = getGuildByPlayer(player.getUUID());
		String baseName = baseName(player);
		if (g == null) {
			player.setCustomName(null);
			player.setCustomNameVisible(false);
		} else {
			player.setCustomName(Component.literal("[" + g.name + "] " + baseName));
			player.setCustomNameVisible(true);
		}
	}

	private static String baseName(ServerPlayer player) {
		if (player == null) {
			return "";
		}
		try {
			return player.getGameProfile().name();
		} catch (RuntimeException ex) {
			return player.getName().getString();
		}
	}

	public static void interactCore(ServerPlayer player, GuildCoreEntity core) {
		Guild g = getGuild(core.guildId());
		if (g == null) {
			core.discard();
			return;
		}
		if (!g.contains(player.getUUID())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.core_member_only"));
			return;
		}
		if (g.isOwner(player.getUUID())) {
			// 会长：原有管理界面（其中“核心模板”按钮可进入模板）
			sendState(player, g, true);
		} else {
			// 普通成员：核心模板（只有退出公会与领取本公会勋章）
			sendCoreTemplate(player, g, true);
		}
	}

	/** 服务端 → 客户端：打开/更新/关闭核心模板。open=false 时客户端关闭模板界面。 */
	public static void sendCoreTemplate(ServerPlayer player, Guild g, boolean open) {
		if (player == null) {
			return;
		}
		ServerPlayNetworking.send(player, new GuildPayloads.CoreTemplateState(open,
				g == null ? "" : g.name, g != null && g.isOwner(player.getUUID())));
	}

	/** 退出公会：普通成员直接移除；会长退出则解散整个公会。 */
	private static void leaveGuild(ServerPlayer player, Guild g) {
		MinecraftServer server = player.level().getServer();
		if (g.isOwner(player.getUUID())) {
			GuildMedals.onGuildRemoved(g, server);
			destroyGuild(g, player, server);
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.leader_left_disbanded", g.name));
			sendCoreTemplate(player, null, false);
			return;
		}
		if (g.members.remove(player.getUUID().toString())) {
			GuildMedals.onMemberRemoved(g, player);
			save(server);
			String leaverName = baseName(player);
			for (String id : g.members) {
				ServerPlayer member = onlineByUuid(server, id);
				if (member != null) {
					member.sendSystemMessage(Component.translatable("message.aozhe.guild.member_left", leaverName));
				}
			}
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.left", g.name));
			applyDisplayName(player);
		}
		sendCoreTemplate(player, null, false);
	}

	public static void sendState(ServerPlayer player, Guild g, boolean open) {
		if (player == null || g == null) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		List<String> members = new ArrayList<>();
		for (String id : g.members) {
			String name = shortId(id);
			try {
				ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(id));
				if (p != null) {
					name = baseName(p);
				}
			} catch (IllegalArgumentException ignored) {
			}
			members.add(id + "|" + name + (g.owner.equals(id) ? "|1" : ""));
		}
		List<String> invites = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (getGuildByPlayer(p.getUUID()) == null) {
				invites.add(p.getUUID() + "|" + baseName(p));
			}
		}
		String ownerName = g.ownerName == null ? "" : g.ownerName;
		try {
			ServerPlayer ownerOnline = server.getPlayerList().getPlayer(UUID.fromString(g.owner));
			if (ownerOnline != null) {
				ownerName = baseName(ownerOnline);
				g.ownerName = ownerName;
			}
		} catch (IllegalArgumentException ignored) {
		}
		if (ownerName.isEmpty()) {
			ownerName = shortId(g.owner);
		}
		ServerPlayNetworking.send(player, new GuildPayloads.GuildState(open, g.isOwner(player.getUUID()), g.name,
				ownerName, g.shieldCurrent, g.shieldMax, g.coreCurrent, g.coreMax, g.halfSize,
				g.expansionLevel, g.antiCheat, members, invites));
	}

	private static String shortId(String uuid) {
		return uuid.length() > 8 ? uuid.substring(0, 8) : uuid;
	}

	public static void handleAction(ServerPlayer player, String action, String arg) {
		Guild g = getGuildByPlayer(player.getUUID());
		if (g == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.not_in_guild"));
			return;
		}
		String act = action == null ? "" : action;
		// 核心模板两个功能：任何公会成员都可以执行（不要求会长）
		if ("leave_guild".equals(act)) {
			leaveGuild(player, g);
			return;
		}
		if ("claim_medal".equals(act)) {
			GuildMedals.giveMedal(player, g);
			sendCoreTemplate(player, g, false);
			return;
		}
		if (!g.isOwner(player.getUUID())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild.owner_only"));
			return;
		}
		MinecraftServer server = player.level().getServer();
		switch (act) {
			case "open_template" -> {
				sendCoreTemplate(player, g, true);
				return;
			}
			case "refresh" -> {
			}
			case "rename" -> {
				String name = arg == null ? "" : arg.trim();
				if (name.isEmpty() || name.length() > 24) {
					player.sendSystemMessage(Component.translatable("message.aozhe.guild.rename_invalid"));
					return;
				}
				g.name = name;
				GuildCoreEntity core = CORES.get(g.id);
				if (core != null && !core.isRemoved()) {
					core.setCustomName(Component.literal(g.name));
				}
				save(server);
				player.sendSystemMessage(Component.translatable("message.aozhe.guild.renamed", g.name));
				GuildMedals.refreshGuildName(g, server);
				for (String id : g.members) {
					ServerPlayer m = onlineByUuid(server, id);
					if (m != null) {
						applyDisplayName(m);
					}
				}
			}
			case "invite" -> {
				ServerPlayer target = onlineByUuid(server, arg);
				if (target == null) {
					player.sendSystemMessage(Component.translatable("message.aozhe.guild.player_offline"));
					return;
				}
				if (getGuildByPlayer(target.getUUID()) != null) {
					player.sendSystemMessage(Component.translatable("message.aozhe.guild.target_has_guild"));
					return;
				}
				if (!g.members.contains(target.getUUID().toString())) {
					g.members.add(target.getUUID().toString());
				}
				save(server);
				player.sendSystemMessage(Component.translatable("message.aozhe.guild.invited", baseName(target)));
				target.sendSystemMessage(Component.translatable("message.aozhe.guild.joined", g.name));
				applyDisplayName(target);
			}
			case "kick" -> {
				if (arg == null || !g.members.contains(arg)) {
					return;
				}
				if (g.owner.equals(arg)) {
					player.sendSystemMessage(Component.translatable("message.aozhe.guild.cannot_kick_owner"));
					return;
				}
				g.members.remove(arg);
				save(server);
				player.sendSystemMessage(Component.translatable("message.aozhe.guild.kicked"));
				ServerPlayer target = onlineByUuid(server, arg);
				if (target != null) {
					GuildMedals.onMemberRemoved(g, target);
					sendCoreTemplate(target, null, false);
					target.sendSystemMessage(Component.translatable("message.aozhe.guild.removed", g.name));
					applyDisplayName(target);
				}
			}
			case "toggle_anticheat" -> {
				g.antiCheat = !g.antiCheat;
				save(server);
				player.sendSystemMessage(Component.translatable("message.aozhe.guild.anticheat_toggled",
						Component.translatable(g.antiCheat ? "screen.aozhe.guild.on" : "screen.aozhe.guild.off")));
			}
			case "expand" -> {
				int newHalf = g.halfSize + HALF_SIZE_PER_EXPAND;
				if (overlaps(g.dimension, g.centerX(), g.centerZ(), newHalf, g)) {
					player.sendSystemMessage(Component.translatable("message.aozhe.guild.expand_overlap"));
					return;
				}
				if (countItem(player, AozheItems.GUILD_HEART) < 1) {
					player.sendSystemMessage(Component.translatable("message.aozhe.guild.expand_need_heart"));
					return;
				}
				removeItem(player, AozheItems.GUILD_HEART, 1);
				g.expansionLevel++;
				g.halfSize = newHalf;
				g.shieldMax += SHIELD_PER_EXPAND;
				g.shieldCurrent = Math.min(g.shieldMax, g.shieldCurrent + SHIELD_PER_EXPAND);
				g.coreMax += CORE_PER_EXPAND;
				g.coreCurrent = g.coreMax;
				SpellVfxEntity shieldVfx = SHIELD_VFX.get(g.id);
				if (shieldVfx != null && !shieldVfx.isRemoved()) {
					shieldVfx.setVfxStyle(g.halfSize);
				}
				GuildCoreEntity core = CORES.get(g.id);
				if (core != null && !core.isRemoved()) {
					var attr = core.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
					if (attr != null) {
						attr.setBaseValue(g.coreMax);
					}
					core.setHealth((float) g.coreMax);
				}
				save(server);
				int expandedSide = g.halfSize * 2;
				player.sendSystemMessage(Component.translatable("message.aozhe.guild.expanded", expandedSide, expandedSide,
						fmt(g.shieldMax), fmt(g.coreMax)));
			}
			default -> {
				return;
			}
		}
		sendState(player, g, false);
	}

	private static ServerPlayer onlineByUuid(MinecraftServer server, String raw) {
		if (raw == null) {
			return null;
		}
		try {
			return server.getPlayerList().getPlayer(UUID.fromString(raw));
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static int countItem(Player player, Item item) {
		int count = 0;
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.getItem() == item) {
				count += stack.getCount();
			}
		}
		return count;
	}

	private static void removeItem(Player player, Item item, int amount) {
		int left = amount;
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.getItem() == item) {
				int take = Math.min(left, stack.getCount());
				stack.shrink(take);
				left -= take;
				if (stack.isEmpty()) {
					inv.setItem(i, ItemStack.EMPTY);
				}
			}
		}
		inv.setChanged();
	}

	private static String fmt(double value) {
		return String.format(java.util.Locale.ROOT, "%,.0f", value);
	}
}
