package com.zeroday.aozhe.guild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.network.GuildPayloads;
import com.zeroday.aozhe.registry.AozheItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 公会勋章系统：
 * - 勋章是带 guild_id/guild_name 组件的物品（显示为“<公会名>公会勋章”），只有对应公会成员可以打开/使用；
 * - 勋章 UI：消耗 120 法力传送到公会核心旁；向在线团员发起传送请求；接受/拒绝团员请求（请求方传送到接受方身边）；
 * - 核心模板：退出公会 / 领取本公会勋章；会长创建公会完成时自动获得一枚勋章。
 */
public final class GuildMedals {
	public static final double CORE_TELEPORT_MANA_COST = 120.0;
	public static final int REQUEST_EXPIRE_TICKS = 1200; // 60 秒
	public static final int MAX_OUTGOING_PER_PLAYER = 4;
	public static final int MAX_INCOMING_PER_PLAYER = 8;

	public record Medal(String guildId, String guildName) {
		public static final Codec<Medal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.fieldOf("guild_id").forGetter(Medal::guildId),
				Codec.STRING.fieldOf("guild_name").forGetter(Medal::guildName)
		).apply(instance, Medal::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, Medal> STREAM_CODEC = StreamCodec.of(
				(buf, v) -> {
					buf.writeUtf(v.guildId() == null ? "" : v.guildId());
					buf.writeUtf(v.guildName() == null ? "" : v.guildName());
				},
				buf -> new Medal(buf.readUtf(), buf.readUtf()));
	}

	public static final DataComponentType<Medal> MEDAL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			AozheMod.id("guild_medal"),
			DataComponentType.<Medal>builder().persistent(Medal.CODEC).networkSynchronized(Medal.STREAM_CODEC).build());

	private record TeleportRequest(UUID from, String fromName, UUID to, String toName, String guildId, long createdTick) {
	}

	private static final List<TeleportRequest> REQUESTS = new ArrayList<>();

	private GuildMedals() {
	}

	public static void init() {
		// 触发静态组件注册
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearAll());
	}

	public static void clearAll() {
		REQUESTS.clear();
	}

	public static Medal medalOf(ItemStack stack) {
		return stack == null || stack.isEmpty() ? null : stack.get(MEDAL);
	}

	/** 勋章显示名：xxx公会勋章，其中 xxx 为该勋章所属公会的完整名字（例如公会名“星辉”→星辉公会勋章）。 */
	public static String medalName(String guildName) {
		String name = guildName == null ? "" : guildName;
		return name.isEmpty() ? "公会勋章" : name + "公会勋章";
	}

	public static ItemStack createMedal(GuildManager.Guild g) {
		ItemStack stack = new ItemStack(AozheItems.GUILD_MEDAL);
		stack.set(MEDAL, new Medal(g.id, g.name));
		return stack;
	}

	public static void giveMedal(ServerPlayer player, GuildManager.Guild g) {
		if (player == null || g == null) {
			return;
		}
		ItemStack medal = createMedal(g);
		if (!player.getInventory().add(medal)) {
			player.spawnAtLocation(player.level(), medal);
		}
		player.getInventory().setChanged();
		player.sendSystemMessage(Component.translatable("message.aozhe.guild.medal_claimed",
				Component.translatable("item.aozhe.guild_medal.named", medalName(g.name))));
	}

	public static boolean carriesMedalFor(ServerPlayer player, String guildId) {
		if (player == null || guildId == null || guildId.isEmpty()) {
			return false;
		}
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.getItem() == AozheItems.GUILD_MEDAL && stack.has(MEDAL)) {
				Medal medal = stack.get(MEDAL);
				if (medal != null && guildId.equals(medal.guildId())) {
					return true;
				}
			}
		}
		return false;
	}

	/** 右键勋章：只能由勋章所属公会的成员打开界面。 */
	public static boolean openFromItem(ServerPlayer player, ItemStack stack) {
		Medal medal = medalOf(stack);
		if (medal == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.invalid"));
			return false;
		}
		GuildManager.Guild g = GuildManager.getGuild(medal.guildId());
		if (g == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.invalid"));
			return false;
		}
		if (!g.contains(player.getUUID())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.not_member"));
			return false;
		}
		sendState(player, g, true);
		return true;
	}

	public static void sendState(ServerPlayer player, GuildManager.Guild g, boolean open) {
		if (player == null || g == null) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		List<String> members = new ArrayList<>();
		for (String id : g.members) {
			if (id.equals(player.getUUID().toString())) {
				continue;
			}
			ServerPlayer online = resolvePlayer(server, id);
			if (online != null) {
				members.add(id + "|" + baseName(online));
			}
		}
		List<String> incoming = new ArrayList<>();
		List<String> outgoing = new ArrayList<>();
		for (TeleportRequest req : REQUESTS) {
			if (!req.guildId.equals(g.id)) {
				continue;
			}
			if (req.to.equals(player.getUUID())) {
				incoming.add(req.from + "|" + req.fromName);
			}
			if (req.from.equals(player.getUUID())) {
				outgoing.add(req.to + "|" + req.toName);
			}
		}
		ServerPlayNetworking.send(player, new GuildPayloads.GuildMedalState(open, g.id, g.name, members, incoming, outgoing));
	}

	/** 让客户端关闭勋章界面（被踢/退会/公会解散/丢失成员资格）。 */
	public static void sendClosed(ServerPlayer player) {
		if (player == null) {
			return;
		}
		ServerPlayNetworking.send(player, new GuildPayloads.GuildMedalState(false, "", "", List.of(), List.of(), List.of()));
	}

	/** 公会改名后刷新在线成员背包内本公会勋章显示名。 */
	public static void refreshGuildName(GuildManager.Guild g, MinecraftServer server) {
		if (g == null || server == null) {
			return;
		}
		for (String id : g.members) {
			ServerPlayer p = resolvePlayer(server, id);
			if (p == null) {
				continue;
			}
			var inv = p.getInventory();
			boolean changed = false;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack stack = inv.getItem(i);
				if (stack.getItem() == AozheItems.GUILD_MEDAL && stack.has(MEDAL)) {
					Medal old = stack.get(MEDAL);
					if (old != null && g.id.equals(old.guildId())) {
						stack.set(MEDAL, new Medal(g.id, g.name));
						changed = true;
					}
				}
			}
			if (changed) {
				p.getInventory().setChanged();
			}
		}
	}

	/** 处理勋章界面发来的操作，所有操作都要求玩家仍是该公会成员且持有本公会勋章。 */
	public static void handleAction(ServerPlayer player, String actionGuildId, String action, String arg) {
		if (player == null) {
			return;
		}
		GuildManager.Guild g = GuildManager.getGuildByPlayer(player.getUUID());
		if (g == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.not_member"));
			sendClosed(player);
			return;
		}
		if (actionGuildId != null && !actionGuildId.isEmpty() && !actionGuildId.equals(g.id)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.not_member"));
			sendClosed(player);
			return;
		}
		if (!carriesMedalFor(player, g.id)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.need_medal"));
			sendClosed(player);
			return;
		}
		switch (action == null ? "" : action) {
			case "core_teleport" -> teleportToCore(player, g);
			case "request" -> requestTeleport(player, g, arg);
			case "accept" -> acceptTeleport(player, g, arg);
			case "deny" -> denyTeleport(player, g, arg);
			default -> {
			}
		}
		if (GuildManager.getGuildByPlayer(player.getUUID()) == g && g.contains(player.getUUID())) {
			sendState(player, g, false);
		}
	}

	/** 消耗 120 法力，传送到公会核心旁的安全落点（支持跨维度）。 */
	public static boolean teleportToCore(ServerPlayer player, GuildManager.Guild g) {
		MinecraftServer server = player.level().getServer();
		Identifier dimId = Identifier.tryParse(g.dimension);
		if (server == null || dimId == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.core_missing"));
			return false;
		}
		ServerLevel targetLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
		if (targetLevel == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.core_missing"));
			return false;
		}
		Vec3 destination = findCoreSide(targetLevel, g);
		if (destination == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.core_missing"));
			return false;
		}
		double mana = AozheLevelService.data(player).mana;
		if (mana + 1.0E-9 < CORE_TELEPORT_MANA_COST) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.no_mana",
					WandServiceFmt.fmt(CORE_TELEPORT_MANA_COST), WandServiceFmt.fmt(mana)));
			return false;
		}
		if (!AozheLevelService.consumeMana(player, CORE_TELEPORT_MANA_COST)) {
			return false;
		}
		player.teleportTo(targetLevel, destination.x, destination.y, destination.z, java.util.Set.of(),
				player.getYRot(), player.getXRot(), true);
		player.resetFallDistance();
		player.setDeltaMovement(Vec3.ZERO);
		targetLevel.playSound(null, destination.x, destination.y, destination.z, SoundEvents.ENDERMAN_TELEPORT,
				SoundSource.PLAYERS, 0.8F, 1.25F);
		player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.core_teleported",
				WandServiceFmt.fmt(CORE_TELEPORT_MANA_COST), g.name));
		return true;
	}

	private static Vec3 findCoreSide(ServerLevel level, GuildManager.Guild g) {
		double cx = g.centerX();
		double cz = g.centerZ();
		double baseY = g.coreY;
		double[] radii = {2.5, 3.5, 1.5, 4.5, 2.0, 5.5};
		int[] verticalOffsets = {0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5, 6, -6};
		for (double radius : radii) {
			for (int step = 0; step < 16; step++) {
				double angle = step * (Math.PI * 2.0 / 16.0);
				double x = cx + Math.cos(angle) * radius;
				double z = cz + Math.sin(angle) * radius;
				for (int dy : verticalOffsets) {
					BlockPos feet = BlockPos.containing(x, baseY + dy, z);
					if (isStandable(level, feet)) {
						return new Vec3(x, feet.getY(), z);
					}
				}
			}
		}
		return null;
	}

	private static boolean isStandable(ServerLevel level, BlockPos feet) {
		BlockState below = level.getBlockState(feet.below());
		BlockState at = level.getBlockState(feet);
		BlockState above = level.getBlockState(feet.above());
		return !below.getCollisionShape(level, feet.below()).isEmpty()
				&& at.getCollisionShape(level, feet).isEmpty()
				&& above.getCollisionShape(level, feet.above()).isEmpty()
				&& at.getFluidState().isEmpty();
	}

	private static void requestTeleport(ServerPlayer player, GuildManager.Guild g, String targetRaw) {
		UUID targetId = parseUuid(targetRaw);
		if (targetId == null || targetId.equals(player.getUUID())) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		ServerPlayer target = server.getPlayerList().getPlayer(targetId);
		if (target == null || !g.contains(targetId)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.target_offline"));
			return;
		}
		long now = server.getTickCount();
		pruneExpired(server, false);
		int outgoing = 0;
		int incomingForTarget = 0;
		for (TeleportRequest req : REQUESTS) {
			if (req.guildId.equals(g.id) && req.from.equals(player.getUUID()) && req.to.equals(targetId)) {
				player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_exists", baseName(target)));
				return;
			}
			if (req.guildId.equals(g.id) && req.from.equals(player.getUUID())) {
				outgoing++;
			}
			if (req.guildId.equals(g.id) && req.to.equals(targetId)) {
				incomingForTarget++;
			}
		}
		if (outgoing >= MAX_OUTGOING_PER_PLAYER || incomingForTarget >= MAX_INCOMING_PER_PLAYER) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_limit"));
			return;
		}
		REQUESTS.add(new TeleportRequest(player.getUUID(), baseName(player), targetId, baseName(target), g.id, now));
		player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_sent", baseName(target)));
		target.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_received", baseName(player)));
		target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(),
				SoundSource.PLAYERS, 0.8F, 1.4F);
		sendState(target, g, false);
	}

	private static void acceptTeleport(ServerPlayer player, GuildManager.Guild g, String fromRaw) {
		UUID fromId = parseUuid(fromRaw);
		if (fromId == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_missing"));
			return;
		}
		MinecraftServer server = player.level().getServer();
		TeleportRequest found = null;
		for (TeleportRequest req : REQUESTS) {
			if (req.guildId.equals(g.id) && req.from.equals(fromId) && req.to.equals(player.getUUID())) {
				found = req;
				break;
			}
		}
		if (found == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_missing"));
			return;
		}
		REQUESTS.remove(found);
		ServerPlayer requester = server.getPlayerList().getPlayer(fromId);
		if (requester == null || !g.contains(fromId) || !g.contains(player.getUUID())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.target_offline"));
			sendState(player, g, false);
			return;
		}
		if (!(player.level() instanceof ServerLevel targetLevel)) {
			return;
		}
		requester.teleportTo(targetLevel, player.getX(), player.getY(), player.getZ(), java.util.Set.of(),
				requester.getYRot(), requester.getXRot(), true);
		requester.resetFallDistance();
		requester.setDeltaMovement(Vec3.ZERO);
		targetLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT,
				SoundSource.PLAYERS, 0.8F, 1.15F);
		requester.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.accepted_sender", baseName(player)));
		player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.accepted_target", baseName(requester)));
		sendState(requester, g, false);
	}

	private static void denyTeleport(ServerPlayer player, GuildManager.Guild g, String fromRaw) {
		UUID fromId = parseUuid(fromRaw);
		if (fromId == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_missing"));
			return;
		}
		TeleportRequest found = null;
		for (TeleportRequest req : REQUESTS) {
			if (req.guildId.equals(g.id) && req.from.equals(fromId) && req.to.equals(player.getUUID())) {
				found = req;
				break;
			}
		}
		if (found == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_missing"));
			return;
		}
		REQUESTS.remove(found);
		player.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.denied_target", found.fromName));
		ServerPlayer requester = resolvePlayer(player.level().getServer(), found.from);
		if (requester != null) {
			requester.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.denied_sender", baseName(player)));
			sendState(requester, g, false);
		}
	}

	/** 每秒由 GuildManager.tick 调用：清理超时请求并通知在线双方。 */
	public static void tick(MinecraftServer server) {
		if (server != null && !REQUESTS.isEmpty()) {
			pruneExpired(server, true);
		}
	}

	private static void pruneExpired(MinecraftServer server, boolean notify) {
		if (server == null || REQUESTS.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		List<TeleportRequest> expired = new ArrayList<>();
		for (TeleportRequest req : REQUESTS) {
			if (now - req.createdTick > REQUEST_EXPIRE_TICKS) {
				expired.add(req);
			}
		}
		for (TeleportRequest req : expired) {
			REQUESTS.remove(req);
			if (notify) {
				ServerPlayer from = resolvePlayer(server, req.from);
				if (from != null) {
					from.sendSystemMessage(Component.translatable("message.aozhe.guild_medal.request_expired", req.toName));
					GuildManager.Guild g = GuildManager.getGuildByPlayer(from.getUUID());
					if (g != null) {
						sendState(from, g, false);
					}
				}
			}
		}
	}

	public static void onPlayerLeave(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		List<TeleportRequest> removed = new ArrayList<>();
		for (TeleportRequest req : REQUESTS) {
			if (req.from.equals(id) || req.to.equals(id)) {
				removed.add(req);
			}
		}
		for (TeleportRequest req : removed) {
			REQUESTS.remove(req);
			UUID otherId = req.from.equals(id) ? req.to : req.from;
			MinecraftServer server = player.level().getServer();
			ServerPlayer other = server == null ? null : server.getPlayerList().getPlayer(otherId);
			if (other != null) {
				GuildManager.Guild g = GuildManager.getGuildByPlayer(other.getUUID());
				if (g != null) {
					sendState(other, g, false);
				}
			}
		}
	}

	/** 公会解散/成员被移除：清掉涉及该公会或该成员的传送请求并关闭其勋章界面。 */
	public static void onGuildRemoved(GuildManager.Guild g, MinecraftServer server) {
		if (g == null) {
			return;
		}
		REQUESTS.removeIf(req -> req.guildId.equals(g.id));
		if (server != null) {
			for (String id : g.members) {
				ServerPlayer p = resolvePlayer(server, id);
				if (p != null) {
					sendClosed(p);
					GuildManager.sendCoreTemplate(p, null, false);
				}
			}
		}
	}

	public static void onMemberRemoved(GuildManager.Guild g, ServerPlayer removed) {
		if (g == null || removed == null) {
			return;
		}
		UUID id = removed.getUUID();
		REQUESTS.removeIf(req -> req.from.equals(id) || req.to.equals(id));
		sendClosed(removed);
	}

	private static UUID parseUuid(String raw) {
		if (raw == null || raw.isEmpty()) {
			return null;
		}
		try {
			return UUID.fromString(raw.trim());
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static ServerPlayer resolvePlayer(MinecraftServer server, String raw) {
		return resolvePlayer(server, parseUuid(raw));
	}

	private static ServerPlayer resolvePlayer(MinecraftServer server, UUID id) {
		return server == null || id == null ? null : server.getPlayerList().getPlayer(id);
	}

	private static String baseName(ServerPlayer player) {
		try {
			return player.getGameProfile().name();
		} catch (RuntimeException ex) {
			return player.getName().getString();
		}
	}
}
