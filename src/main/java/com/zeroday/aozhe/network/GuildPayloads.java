package com.zeroday.aozhe.network;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.guild.GuildManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** 工会控制中心网络包：服务端下发工会状态/打开界面，客户端提交管理操作。 */
public final class GuildPayloads {
	private GuildPayloads() {
	}

	public record GuildState(boolean open, boolean leader, String name, String ownerName,
			double shieldCurrent, double shieldMax, double coreCurrent, double coreMax,
			int halfSize, int expansionLevel, boolean antiCheat,
			List<String> members, List<String> invites) implements CustomPacketPayload {
		public static final Type<GuildState> TYPE = new Type<>(AozheMod.id("guild_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GuildState> STREAM_CODEC = StreamCodec.of(
				(buf, v) -> {
					buf.writeBoolean(v.open());
					buf.writeBoolean(v.leader());
					buf.writeUtf(v.name());
					buf.writeUtf(v.ownerName());
					buf.writeDouble(v.shieldCurrent());
					buf.writeDouble(v.shieldMax());
					buf.writeDouble(v.coreCurrent());
					buf.writeDouble(v.coreMax());
					buf.writeVarInt(v.halfSize());
					buf.writeVarInt(v.expansionLevel());
					buf.writeBoolean(v.antiCheat());
					writeList(buf, v.members());
					writeList(buf, v.invites());
				},
				buf -> new GuildState(buf.readBoolean(), buf.readBoolean(), buf.readUtf(), buf.readUtf(),
						buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
						buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
						readList(buf), readList(buf)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record GuildAction(String action, String arg) implements CustomPacketPayload {
		public static final Type<GuildAction> TYPE = new Type<>(AozheMod.id("guild_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GuildAction> STREAM_CODEC = StreamCodec.of(
				(buf, v) -> {
					buf.writeUtf(v.action() == null ? "" : v.action());
					buf.writeUtf(v.arg() == null ? "" : v.arg());
				},
				buf -> new GuildAction(buf.readUtf(), buf.readUtf()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：核心模板界面（只有退出公会与领取公会勋章两个功能）。 */
	public record CoreTemplateState(boolean open, String guildName, boolean leader) implements CustomPacketPayload {
		public static final Type<CoreTemplateState> TYPE = new Type<>(AozheMod.id("guild_core_template"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CoreTemplateState> STREAM_CODEC = StreamCodec.of(
				(buf, v) -> {
					buf.writeBoolean(v.open());
					buf.writeUtf(v.guildName() == null ? "" : v.guildName());
					buf.writeBoolean(v.leader());
				},
				buf -> new CoreTemplateState(buf.readBoolean(), buf.readUtf(), buf.readBoolean()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：公会勋章界面状态（open=true 强制打开；open=false 仅更新已打开界面；guildId 空表示关闭）。 */
	public record GuildMedalState(boolean open, String guildId, String guildName, List<String> members,
			List<String> incoming, List<String> outgoing) implements CustomPacketPayload {
		public static final Type<GuildMedalState> TYPE = new Type<>(AozheMod.id("guild_medal_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GuildMedalState> STREAM_CODEC = StreamCodec.of(
				(buf, v) -> {
					buf.writeBoolean(v.open());
					buf.writeUtf(v.guildId() == null ? "" : v.guildId());
					buf.writeUtf(v.guildName() == null ? "" : v.guildName());
					writeList(buf, v.members());
					writeList(buf, v.incoming());
					writeList(buf, v.outgoing());
				},
				buf -> new GuildMedalState(buf.readBoolean(), buf.readUtf(), buf.readUtf(),
						readList(buf), readList(buf), readList(buf)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：公会勋章界面操作（core_teleport/request/accept/deny/refresh）。 */
	public record MedalAction(String guildId, String action, String arg) implements CustomPacketPayload {
		public static final Type<MedalAction> TYPE = new Type<>(AozheMod.id("guild_medal_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MedalAction> STREAM_CODEC = StreamCodec.of(
				(buf, v) -> {
					buf.writeUtf(v.guildId() == null ? "" : v.guildId());
					buf.writeUtf(v.action() == null ? "" : v.action());
					buf.writeUtf(v.arg() == null ? "" : v.arg());
				},
				buf -> new MedalAction(buf.readUtf(), buf.readUtf(), buf.readUtf()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private static void writeList(RegistryFriendlyByteBuf buf, List<String> list) {
		List<String> safe = list == null ? List.of() : list;
		buf.writeVarInt(safe.size());
		for (String s : safe) {
			buf.writeUtf(s == null ? "" : s);
		}
	}

	private static List<String> readList(RegistryFriendlyByteBuf buf) {
		int n = Math.max(0, Math.min(128, buf.readVarInt()));
		List<String> list = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			list.add(buf.readUtf());
		}
		return list;
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(GuildState.TYPE, GuildState.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CoreTemplateState.TYPE, CoreTemplateState.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(GuildMedalState.TYPE, GuildMedalState.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GuildAction.TYPE, GuildAction.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MedalAction.TYPE, MedalAction.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(GuildAction.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			GuildManager.handleAction(player, payload.action(), payload.arg());
		});
		ServerPlayNetworking.registerGlobalReceiver(MedalAction.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			com.zeroday.aozhe.guild.GuildMedals.handleAction(player, payload.guildId(), payload.action(), payload.arg());
		});
	}
}
