package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 雷矛命中后的运行时管理：
 * - 麻痹 5 秒（100t）：移速 -100% 并锁住水平位移；
 * - 雷链 5 秒（100t）：每 0.5 秒（10t）对携带者自身与周围 5 格内的有效敌人造成一次雷链伤害（基础 20）；
 *   携带者身上维持雷链电弧特效；到期/死亡清理。
 */
public final class ThunderSpearManager {
	public static final Identifier PARALYZE_ID = AozheMod.id("thunder_spear_paralyze");

	private static final Map<UUID, ParalyzeState> PARALYZED = new HashMap<>();
	private static final Map<UUID, ChainState> CHAINS = new HashMap<>();

	private ThunderSpearManager() {
	}

	private static final class ParalyzeState {
		private final LivingEntity entity;
		private final long untilTick;

		private ParalyzeState(LivingEntity entity, long untilTick) {
			this.entity = entity;
			this.untilTick = untilTick;
		}
	}

	private static final class ChainState {
		private final LivingEntity carrier;
		private final UUID ownerId;
		private final LivingEntity ownerRef;
		private final boolean fromPlayer;
		private final double damage;
		private final CastRuntime runtime;
		private long expiresAtTick;
		private long nextPulseTick;
		private SpellVfxEntity vfx;

		private ChainState(LivingEntity carrier, UUID ownerId, LivingEntity ownerRef, boolean fromPlayer, double damage,
				CastRuntime runtime, long expiresAtTick, long nextPulseTick, SpellVfxEntity vfx) {
			this.carrier = carrier;
			this.ownerId = ownerId;
			this.ownerRef = ownerRef;
			this.fromPlayer = fromPlayer;
			this.damage = damage;
			this.runtime = runtime;
			this.expiresAtTick = expiresAtTick;
			this.nextPulseTick = nextPulseTick;
			this.vfx = vfx;
		}
	}

	public static boolean isChained(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		ChainState state = CHAINS.get(entity.getUUID());
		if (state == null || state.carrier != entity) {
			return false;
		}
		return !(entity.level() instanceof ServerLevel level) || level.getServer().getTickCount() <= state.expiresAtTick;
	}

	public static boolean isParalyzed(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		ParalyzeState state = PARALYZED.get(entity.getUUID());
		if (state == null || state.entity != entity) {
			return false;
		}
		return !(entity.level() instanceof ServerLevel level) || level.getServer().getTickCount() < state.untilTick;
	}

	public static void paralyze(LivingEntity entity, int ticks, long now) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}
		AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(PARALYZE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		PARALYZED.put(entity.getUUID(), new ParalyzeState(entity, now + ticks));
		level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.55F, 1.3F);
	}

	public static void applyChain(LivingEntity carrier, UUID ownerId, LivingEntity ownerRef, boolean fromPlayer,
			double damage, CastRuntime runtime, int durationTicks, int intervalTicks) {
		if (!(carrier.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		ChainState state = new ChainState(carrier, ownerId, ownerRef, fromPlayer, damage, runtime,
				now + durationTicks, now + intervalTicks, null);
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.THUNDER_CHAIN_VFX, level);
		vfx.setPos(carrier.getX(), carrier.getY(), carrier.getZ());
		vfx.owner = carrier.getUUID();
		vfx.ownerRef = carrier;
		level.addFreshEntity(vfx);
		state.vfx = vfx;
		CHAINS.put(carrier.getUUID(), state);
		level.playSound(null, carrier.getX(), carrier.getY(), carrier.getZ(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.7F, 1.0F);
	}

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		// 麻痹：到期/死亡移除修饰符，期间锁住水平位移
		if (!PARALYZED.isEmpty()) {
			for (Map.Entry<UUID, ParalyzeState> entry : new ArrayList<>(PARALYZED.entrySet())) {
				ParalyzeState state = entry.getValue();
				if (state.entity == null || !state.entity.isAlive() || state.entity.isRemoved() || now >= state.untilTick) {
					if (state.entity != null) {
						AttributeInstance speed = state.entity.getAttribute(Attributes.MOVEMENT_SPEED);
						if (speed != null) {
							speed.removeModifier(PARALYZE_ID);
						}
					}
					PARALYZED.remove(entry.getKey());
				} else {
					Vec3 motion = state.entity.getDeltaMovement();
					state.entity.setDeltaMovement(0.0, Math.min(0.0, motion.y), 0.0);
					state.entity.syncVelocity = true;
				}
			}
		}
		// 雷链脉冲
		if (!CHAINS.isEmpty()) {
			for (Map.Entry<UUID, ChainState> entry : new ArrayList<>(CHAINS.entrySet())) {
				ChainState state = entry.getValue();
				LivingEntity carrier = state.carrier;
				if (carrier == null || !carrier.isAlive() || carrier.isRemoved() || now > state.expiresAtTick) {
					if (state.vfx != null && !state.vfx.isRemoved()) {
						state.vfx.discard();
					}
					CHAINS.remove(entry.getKey());
					continue;
				}
				if (now >= state.nextPulseTick) {
					pulse(state, now);
					state.nextPulseTick = now + ThunderSpearSpell.CHAIN_INTERVAL;
				}
			}
		}
	}

	private static void pulse(ChainState state, long now) {
		LivingEntity carrier = state.carrier;
		if (!(carrier.level() instanceof ServerLevel level)) {
			return;
		}
		LivingEntity ownerLiving = state.ownerRef;
		if (ownerLiving == null && state.ownerId != null) {
			ownerLiving = level.getServer().getPlayerList().getPlayer(state.ownerId);
		}
		ServerPlayer ownerPlayer = ownerLiving instanceof ServerPlayer sp ? sp : null;
		DamageSource source = ownerLiving != null
				? level.damageSources().indirectMagic(ownerLiving, ownerLiving)
				: level.damageSources().magic();
		List<LivingEntity> victims = new ArrayList<>();
		victims.add(carrier);
		double radius = ThunderSpearSpell.CHAIN_RADIUS;
		AABB box = new AABB(carrier.getX() - radius, carrier.getY() - 3.0, carrier.getZ() - radius,
				carrier.getX() + radius, carrier.getY() + 4.0, carrier.getZ() + radius);
		List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
				entity -> entity != carrier && entity.isAlive() && !entity.isSpectator()
						&& entity.distanceToSqr(carrier) <= radius * radius
						&& state.ownerId != null && !entity.getUUID().equals(state.ownerId)
						&& isValidChainTarget(state.fromPlayer, entity));
		// 只链最近 4 个周围目标，避免过度扩散
		nearby.sort((a, b) -> Double.compare(a.distanceToSqr(carrier), b.distanceToSqr(carrier)));
		for (int i = 0; i < Math.min(4, nearby.size()); i++) {
			victims.add(nearby.get(i));
		}
		for (LivingEntity victim : victims) {
			if (!victim.isAlive()) {
				continue;
			}
			double finalDamage = state.damage;
			if (ownerPlayer != null && state.runtime != null) {
				finalDamage = SpecialAttrEngine.modifyProjectileDamage(ownerPlayer, victim, state.runtime, finalDamage);
				SpecialAttrEngine.markSpellKillXp(ownerPlayer, victim, state.runtime);
			}
			boolean wasAlive = victim.isAlive();
			victim.hurtServer(level, source, (float) finalDamage);
			if (ownerPlayer != null && state.runtime != null) {
				SpecialAttrEngine.onProjectileHitResolved(ownerPlayer, victim, state.runtime, wasAlive && !victim.isAlive(),
						level, victim.position());
			}
			SpellVisuals.bladeHit(level, victim.position().add(0.0, 0.6, 0.0));
			Vec3 targetPos = victim.position().add(0.0, victim.getBbHeight() * 0.55, 0.0);
			if (victim == carrier) {
				// 自身落雷：自头顶上方劈到自身
				SpellVisuals.chainStrike(level, targetPos.add(0.0, 6.5, 0.0), targetPos, 2);
			} else {
				// 从雷链携带者射向周围目标的锯齿电弧
				Vec3 fromPos = carrier.position().add(0.0, carrier.getBbHeight() * 0.55, 0.0);
				SpellVisuals.chainStrike(level, fromPos, targetPos, 1);
				SpellVisuals.chainStrike(level, targetPos.add(0.0, 6.0, 0.0), targetPos, 2);
			}
		}
		level.playSound(null, carrier.getX(), carrier.getY() + 0.8, carrier.getZ(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.75F, 1.15F);
		level.playSound(null, carrier.getX(), carrier.getY() + 0.8, carrier.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.55F, 1.25F);
	}

	private static boolean isValidChainTarget(boolean fromPlayer, LivingEntity entity) {
		// 玩家雷矛：除施法者/创造旁观/盔甲架外任何存活生物均可被雷链波及（含自然精灵与其他模组生物）
		return SpellTargeting.isValidSpellTarget(fromPlayer, null, entity);
	}

	public static void clearAll() {
		for (ParalyzeState state : PARALYZED.values()) {
			if (state.entity != null) {
				AttributeInstance speed = state.entity.getAttribute(Attributes.MOVEMENT_SPEED);
				if (speed != null) {
					speed.removeModifier(PARALYZE_ID);
				}
			}
		}
		PARALYZED.clear();
		for (ChainState state : CHAINS.values()) {
			if (state.vfx != null && !state.vfx.isRemoved()) {
				state.vfx.discard();
			}
		}
		CHAINS.clear();
	}
}
