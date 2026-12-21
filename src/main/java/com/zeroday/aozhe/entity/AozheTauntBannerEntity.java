package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.spell.SpellVisuals;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 嘲讽旗实体：
 * - 存在 30 秒（600t，由 expiresAtTick 控制），期间每 5 tick 吸引 15 格内敌对怪物将其设为目标；
 * - 可被攻击，最大生命 30；被击破（生命归零）时对周围 5 格内有效敌人造成一次范围伤害（基础 20，随施法强度缩放）；
 * - 自然到期消失不造成伤害；不保存到存档（避免残留）。
 */
public class AozheTauntBannerEntity extends PathfinderMob {
	public static final double MAX_HEALTH = 30.0;
	public static final double TAUNT_RADIUS = 15.0;
	public static final double BREAK_RADIUS = 5.0;

	private UUID ownerId;
	private LivingEntity ownerRef;
	private boolean fromPlayer;
	private double explosionDamage = 20.0;
	private int expiresAtTick = 600;
	private boolean exploded;

	public AozheTauntBannerEntity(EntityType<? extends AozheTauntBannerEntity> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.setNoAi(true);
		this.setPersistenceRequired();
		this.noPhysics = false;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 0.0);
	}

	@Override
	protected void registerGoals() {
		// 无需 AI：仅作为被攻击/吸引仇恨的目标
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	public void configure(UUID ownerId, LivingEntity ownerRef, boolean fromPlayer, double explosionDamage, int durationTicks) {
		this.ownerId = ownerId;
		this.ownerRef = ownerRef;
		this.fromPlayer = fromPlayer;
		this.explosionDamage = Math.max(1.0, explosionDamage);
		this.expiresAtTick = durationTicks;
		this.exploded = false;
		this.setHealth(this.getMaxHealth());
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public boolean isFromPlayer() {
		return fromPlayer;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (expiresAtTick > 0 && tickCount >= expiresAtTick) {
			discard();
			return;
		}
		if (tickCount % 5 == 0) {
			attractMobs(level);
		}
	}

	private void attractMobs(ServerLevel level) {
		AABB box = getBoundingBox().inflate(TAUNT_RADIUS);
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, box,
				mob -> mob instanceof Enemy && mob.isAlive() && !mob.isRemoved()
						&& (ownerId == null || !mob.getUUID().equals(ownerId))
						&& mob.distanceToSqr(this) <= TAUNT_RADIUS * TAUNT_RADIUS);
		for (Mob mob : mobs) {
			if (mob.getTarget() != this && mob.canAttack(this)) {
				mob.setTarget(this);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (this.isRemoved() || this.isDeadOrDying()) {
			return false;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.isDeadOrDying() && !exploded) {
			explodeAndDiscard(level);
		}
		return hurt;
	}

	private void explodeAndDiscard(ServerLevel level) {
		if (exploded) {
			return;
		}
		exploded = true;
		LivingEntity ownerLiving = ownerRef;
		if (ownerLiving == null && ownerId != null) {
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(ownerId);
			if (player != null) {
				ownerLiving = player;
			}
		}
		DamageSource source = ownerLiving != null
				? level.damageSources().indirectMagic(this, ownerLiving)
				: level.damageSources().magic();
		AABB box = new AABB(getX() - BREAK_RADIUS, getY() - 3.0, getZ() - BREAK_RADIUS,
				getX() + BREAK_RADIUS, getY() + 5.0, getZ() + BREAK_RADIUS);
		List<LivingEntity> targets = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, box,
				entity -> entity != this && entity.isAlive() && !entity.isSpectator()
						&& (ownerId == null || !entity.getUUID().equals(ownerId))
						&& entity.distanceToSqr(this) <= BREAK_RADIUS * BREAK_RADIUS
						&& isValidBreakTarget(entity)));
		for (LivingEntity target : targets) {
			target.hurtServer(level, source, (float) explosionDamage);
		}
		SpellVisuals.bannerBurst(level, position().add(0.0, 0.9, 0.0));
		level.playSound(null, getX(), getY() + 0.8, getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.9F, 1.15F);
		level.playSound(null, getX(), getY() + 0.8, getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.65F, 1.35F);
		discard();
	}

	private boolean isValidBreakTarget(LivingEntity entity) {
		if (fromPlayer) {
			if (entity instanceof ServerPlayer player) {
				return !player.isCreative();
			}
			return entity instanceof Enemy;
		}
		if (entity instanceof ServerPlayer player) {
			return !player.isCreative();
		}
		return entity instanceof AbstractVillager;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return SoundEvents.WOOD_HIT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return SoundEvents.WOOD_BREAK;
	}
}
