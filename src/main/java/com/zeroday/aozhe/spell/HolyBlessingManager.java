package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.guild.GuildManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 圣光福照治疗球：存在 10 秒，每秒治疗范围内施法者自己与同公会队友 5% 最大生命，范围 10 格。 */
public final class HolyBlessingManager {
	public static final int ORB_TICKS = 200;
	public static final double HEAL_RADIUS = 10.0;
	public static final double HEAL_PERCENT_PER_SECOND = 0.05;
	public static final int HEAL_INTERVAL_TICKS = 20;

	private static final List<BlessingState> ORBS = new ArrayList<>();

	private HolyBlessingManager() {
	}

	private static final class BlessingState {
		private final ServerLevel level;
		private final Vec3 pos;
		private final UUID casterId;
		private final long expiresAtTick;
		private long nextHealTick;
		private SpellVfxEntity vfx;

		private BlessingState(ServerLevel level, Vec3 pos, UUID casterId, long expiresAtTick, long nextHealTick) {
			this.level = level;
			this.pos = pos;
			this.casterId = casterId;
			this.expiresAtTick = expiresAtTick;
			this.nextHealTick = nextHealTick;
		}
	}

	public static void cast(ServerPlayer caster) {
		if (caster == null || !(caster.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		Vec3 pos = caster.position();
		BlessingState state = new BlessingState(level, pos, caster.getUUID(), now + ORB_TICKS, now + HEAL_INTERVAL_TICKS);
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.HOLY_BLESSING_VFX, level);
		vfx.setPos(pos);
		vfx.setOldPosAndRot();
		if (level.addFreshEntity(vfx)) {
			state.vfx = vfx;
		}
		ORBS.add(state);
		healPulse(state, level.getServer());
		level.playSound(null, pos.x, pos.y + 1.0, pos.z, SoundEvents.BEACON_POWER_SELECT,
				SoundSource.PLAYERS, 0.9F, 1.35F);
		caster.sendSystemMessage(Component.translatable("message.aozhe.spell.holy_blessing.cast"));
	}

	private static void healPulse(BlessingState state, MinecraftServer server) {
		ServerPlayer caster = server.getPlayerList().getPlayer(state.casterId);
		if (caster == null) {
			return;
		}
		GuildManager.Guild guild = GuildManager.getGuildByPlayer(state.casterId);
		int healed = 0;
		for (ServerPlayer target : state.level.players()) {
			if (!target.isAlive() || target.isSpectator()) {
				continue;
			}
			boolean eligible = target.getUUID().equals(state.casterId)
					|| (guild != null && guild.contains(target.getUUID()));
			if (!eligible) {
				continue;
			}
			if (target.position().distanceToSqr(state.pos) > HEAL_RADIUS * HEAL_RADIUS) {
				continue;
			}
			float amount = (float) (target.getMaxHealth() * HEAL_PERCENT_PER_SECOND);
			if (amount > 0.0F && target.getHealth() < target.getMaxHealth()) {
				target.heal(amount);
				healed++;
			}
		}
		if (healed > 0) {
			state.level.playSound(null, state.pos.x, state.pos.y + 0.8, state.pos.z,
					SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.55F, 1.5F);
		}
	}

	public static void tick(MinecraftServer server) {
		if (ORBS.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (BlessingState state : new ArrayList<>(ORBS)) {
			if (now >= state.expiresAtTick) {
				if (state.vfx != null && !state.vfx.isRemoved()) {
					state.vfx.discard();
				}
				ORBS.remove(state);
				continue;
			}
			if (now >= state.nextHealTick) {
				healPulse(state, server);
				state.nextHealTick += HEAL_INTERVAL_TICKS;
			}
		}
	}

	public static void clearAll() {
		for (BlessingState state : ORBS) {
			if (state.vfx != null && !state.vfx.isRemoved()) {
				state.vfx.discard();
			}
		}
		ORBS.clear();
	}
}
