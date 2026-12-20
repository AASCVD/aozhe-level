package com.zeroday.aozhe;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Fabric Data Attachment 注册：玩家持久数据、玩家同步快照、怪物等级（写入实体 NBT）。 */
public final class AozheAttachments {
	public static final AttachmentType<AozhePlayerData> PLAYER_DATA = AttachmentRegistry.<AozhePlayerData>builder()
			.persistent(AozhePlayerData.CODEC)
			.copyOnDeath()
			.buildAndRegister(AozheMod.id("player_data"));

	public static final AttachmentType<AozheSyncData> SYNC_DATA = AttachmentRegistry.<AozheSyncData>builder()
			.initializer(() -> AozheSyncData.EMPTY)
			.syncWith(AozheSyncData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(AozheMod.id("sync_data"));

	private static final StreamCodec<RegistryFriendlyByteBuf, Integer> INT_STREAM_CODEC = StreamCodec.of(
			(buf, value) -> buf.writeVarInt(value),
			buf -> buf.readVarInt());

	private static final StreamCodec<RegistryFriendlyByteBuf, Double> DOUBLE_STREAM_CODEC = StreamCodec.of(
			(buf, value) -> buf.writeDouble(value),
			buf -> buf.readDouble());

	private static final StreamCodec<RegistryFriendlyByteBuf, String> STRING_STREAM_CODEC = StreamCodec.of(
			(buf, value) -> buf.writeUtf(value == null ? "" : value),
			buf -> buf.readUtf());

	/** 怪物攻击力显示同步（实际攻击仍走 ATTACK_DAMAGE 属性修饰符；此值同步给客户端用于头顶显示与校验）。 */
	public static final AttachmentType<Double> MOB_ATTACK_SYNC = AttachmentRegistry.<Double>builder()
			.initializer(() -> 0.0)
			.syncWith(DOUBLE_STREAM_CODEC, AttachmentSyncPredicate.all())
			.buildAndRegister(AozheMod.id("mob_attack_sync"));

	/** 怪物等级：持久化到实体 NBT，并同步给所有追踪该实体的客户端（头顶显示用）。 */
	public static final AttachmentType<Integer> MOB_LEVEL = AttachmentRegistry.<Integer>builder()
			.persistent(Codec.INT)
			.syncWith(INT_STREAM_CODEC, AttachmentSyncPredicate.all())
			.buildAndRegister(AozheMod.id("mob_level"));

	/** 怪物当前法力：持久化并同步给追踪客户端。 */
	public static final AttachmentType<Double> MOB_MANA = AttachmentRegistry.<Double>builder()
			.persistent(Codec.DOUBLE)
			.syncWith(DOUBLE_STREAM_CODEC, AttachmentSyncPredicate.all())
			.buildAndRegister(AozheMod.id("mob_mana"));

	/** 怪物生成时所在位置的奥法浓度快照（0..100，持久化；服务端用于属性缩放）。 */
	public static final AttachmentType<Double> MOB_CONCENTRATION = AttachmentRegistry.<Double>builder()
			.persistent(Codec.DOUBLE)
			.buildAndRegister(AozheMod.id("mob_concentration"));

	/** 强化怪物标记（携带法杖与随机技能，死亡按概率掉落法杖/技能书）。 */
	public static final AttachmentType<Boolean> MOB_ENHANCED = AttachmentRegistry.<Boolean>builder()
			.persistent(Codec.BOOL)
			.buildAndRegister(AozheMod.id("mob_enhanced"));

	/** 实体元素归属（ID 字符串，空串表示未设置）；持久化并同步给追踪客户端。 */
	public static final AttachmentType<String> MOB_ELEMENT = AttachmentRegistry.<String>builder()
			.persistent(Codec.STRING)
			.syncWith(STRING_STREAM_CODEC, AttachmentSyncPredicate.all())
			.buildAndRegister(AozheMod.id("mob_element"));

	private AozheAttachments() {
	}

	/** 触发类加载。 */
	public static void init() {
	}

	@SuppressWarnings("unchecked")
	private static AttachmentTarget target(Object entity) {
		return (AttachmentTarget) entity;
	}

	public static AozhePlayerData data(ServerPlayer player) {
		AttachmentTarget target = target(player);
		AozhePlayerData data = target.getAttached(PLAYER_DATA);
		if (data == null) {
			data = AozhePlayerData.fresh();
			target.setAttached(PLAYER_DATA, data);
		}
		return data;
	}

	public static AozhePlayerData dataIfPresent(Player player) {
		return target(player).getAttached(PLAYER_DATA);
	}

	public static void setData(ServerPlayer player, AozhePlayerData data) {
		target(player).setAttached(PLAYER_DATA, data);
	}

	public static void setSync(ServerPlayer player, AozheSyncData data) {
		target(player).setAttached(SYNC_DATA, data);
	}

	public static boolean isEnhancedMob(Mob mob) {
		return Boolean.TRUE.equals(target(mob).getAttached(MOB_ENHANCED));
	}

	public static boolean isEnhanceRolled(Mob mob) {
		return target(mob).getAttached(MOB_ENHANCED) != null;
	}

	public static void setEnhancedMob(Mob mob, boolean enhanced) {
		target(mob).setAttached(MOB_ENHANCED, enhanced);
	}

	public static void setMobAttackSync(Mob mob, double attack) {
		target(mob).setAttached(MOB_ATTACK_SYNC, Math.max(0.0, attack));
	}

	public static double mobAttackSync(Mob mob) {
		Double value = target(mob).getAttached(MOB_ATTACK_SYNC);
		return value == null ? 0.0 : value;
	}

	/** 客户端（或任意端）读取同步快照；未同步时返回 EMPTY。 */
	public static AozheSyncData synced(Player player) {
		AozheSyncData data = target(player).getAttached(SYNC_DATA);
		return data == null ? AozheSyncData.EMPTY : data;
	}

	public static Integer mobLevel(Mob mob) {
		return target(mob).getAttached(MOB_LEVEL);
	}

	public static void setMobLevel(Mob mob, int level) {
		target(mob).setAttached(MOB_LEVEL, Math.max(0, level));
	}

	public static Double mobMana(Mob mob) {
		return target(mob).getAttached(MOB_MANA);
	}

	public static void setMobMana(Mob mob, double mana) {
		target(mob).setAttached(MOB_MANA, Math.max(0.0, mana));
	}

	public static String entityElementId(Entity entity) {
		if (entity == null) {
			return "";
		}
		String value = target(entity).getAttached(MOB_ELEMENT);
		return value == null ? "" : value;
	}

	public static void setEntityElementId(Entity entity, String id) {
		if (entity == null) {
			return;
		}
		target(entity).setAttached(MOB_ELEMENT, id == null ? "" : id);
	}

	public static Double mobConcentration(Mob mob) {
		return target(mob).getAttached(MOB_CONCENTRATION);
	}

	public static void setMobConcentration(Mob mob, double concentration) {
		target(mob).setAttached(MOB_CONCENTRATION, Math.max(0.0, concentration));
	}
}
