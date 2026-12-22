package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.spell.SpellVisuals;
import com.zeroday.aozhe.spell.CastRuntime;
import com.zeroday.aozhe.spell.SpecialAttrEngine;
import com.zeroday.aozhe.spell.PaladinShieldManager;
import com.zeroday.aozhe.spell.ThornsSkinManager;
import com.zeroday.aozhe.spell.WindStepManager;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 自绘法术特效实体（无原版粒子）：
 * 1=复春治疗光环（存活 52 tick） 2=剑刃（服务端推进+碰撞伤害，存活 80 tick） 3=命中爆裂（11 tick）。
 * 客户端本地吟唱实体由 ChantVfxController 生成并跟随玩家，不参与服务端逻辑。
 */
public class SpellVfxEntity extends Entity {
	public double damage;
	/** 雷矛命中后雷链每次脉冲的伤害。 */
	public double secondaryDamage;
	/** 临时特效向量（链击弧线/落点偏移等），不参与序列化。 */
	public Vec3 linkStart;
	public Vec3 linkEnd;
	public int vfxStyle;
	private static final EntityDataAccessor<Float> DATA_LINK_X = SynchedEntityData.defineId(SpellVfxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_LINK_Y = SynchedEntityData.defineId(SpellVfxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_LINK_Z = SynchedEntityData.defineId(SpellVfxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_STYLE = SynchedEntityData.defineId(SpellVfxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_OWNER_ENTITY_ID = SynchedEntityData.defineId(SpellVfxEntity.class, EntityDataSerializers.INT);
	public UUID owner;
	public float clientProgress;
	public CastRuntime castRuntime;
	public double speedMultiplier = 1.0;
	/** 服务端暂时保存的施法者引用（玩家或强化怪物），不参与序列化。 */
	public LivingEntity ownerRef;
	private final Set<UUID> hitTargets = new HashSet<>();

	public SpellVfxEntity(EntityType<?> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_LINK_X, 0.0F);
		builder.define(DATA_LINK_Y, 0.0F);
		builder.define(DATA_LINK_Z, 0.0F);
		builder.define(DATA_STYLE, 0);
		builder.define(DATA_OWNER_ENTITY_ID, -1);
	}

	/** 同步给客户端的附着宿主实体 id（-1 表示无）；客户端渲染时直接读取宿主插值位置以消除跟随抖动。 */
	public int syncedOwnerEntityId() {
		return entityData.get(DATA_OWNER_ENTITY_ID);
	}

	/** 同步电弧终点偏移与样式，供客户端渲染锯齿电弧/落雷。 */
	public void setLinkEnd(Vec3 end) {
		Vec3 value = end == null ? Vec3.ZERO : end;
		entityData.set(DATA_LINK_X, (float) value.x);
		entityData.set(DATA_LINK_Y, (float) value.y);
		entityData.set(DATA_LINK_Z, (float) value.z);
	}

	public Vec3 syncedLinkEnd() {
		return new Vec3(entityData.get(DATA_LINK_X), entityData.get(DATA_LINK_Y), entityData.get(DATA_LINK_Z));
	}

	public void setVfxStyle(int style) {
		entityData.set(DATA_STYLE, style);
	}

	public int syncedVfxStyle() {
		return entityData.get(DATA_STYLE);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	public void setDir(Vec3 dir) {
		double len = dir.length();
		if (len < 1.0E-6) {
			return;
		}
		double dx = dir.x / len;
		double dy = dir.y / len;
		double dz = dir.z / len;
		this.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
		this.setXRot((float) -Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, dy)))));
	}

	@Override
	public void tick() {
		super.tick();
		EntityType<?> type = getType();
		int kind = SpellVfxEntities.kindOf(type);
		if (kind == 0) {
			discard();
			return;
		}
		if (level().isClientSide()) {
			// 客户端仅回收自身特效；CHANT 实体由 ChantVfxController 管理生命周期
			if (!SpellVfxEntities.isChant(type)) {
				if (kind == 1 && tickCount > 54) {
					discard();
				} else if (kind == 3 && tickCount > 12) {
					discard();
				} else if (kind == 4 && tickCount > 16) {
					discard();
				} else if (kind == 6 && tickCount > 401) {
					discard();
				} else if (kind == 7 && tickCount > 161) {
					discard();
				} else if (kind == 10 && tickCount > 101) {
					discard();
				} else if (kind == 22 && tickCount > 200) {
					discard();
				} else if (kind == 23 && tickCount > 30) {
					discard();
		} else if (kind == 32 && (syncedVfxStyle() == 1 ? tickCount > 20 : tickCount > 200)) {
			discard();
		} else if (kind == 33 && (syncedVfxStyle() < 0 ? tickCount > 26 : tickCount > 1400)) {
			discard();
		} else if (kind == 34 && (syncedVfxStyle() < 0 ? tickCount > 28 : tickCount > 42)) {
			discard();
		} else if (kind == 35 && ((syncedVfxStyle() == 2 || syncedVfxStyle() == 3) && tickCount > 80)) {
			discard();
				}
			}
			return;
		}
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		if (kind == 1) {
			if (tickCount > 52) {
				discard();
			}
			return;
		}
		if (kind == 32) {
			// 飞行绿球由 NatureOrbManager 每 tick 推进；爆炸特效 18 tick 自动回收
			if (syncedVfxStyle() == 1 && tickCount > 18) {
				discard();
			}
			return;
		}
		if (kind == 33) {
			// 奥能球飞行/蓄力由 ArcaneOrbManager 每 tick 推进；爆炸特效 26 tick 自动回收
			if (syncedVfxStyle() < 0 && tickCount > 26) {
				discard();
			}
			return;
		}
		if (kind == 34) {
			// 自然攻击特效由客户端定时回收
			return;
		}
		if (kind == 35) {
			// 自然领域法阵由 NatureDomainManager 管理/淡出回收
			return;
		}
		// 服务端：把附着宿主实体 id 同步给客户端，用于客户端逐帧跟随宿主插值位置
		if (ownerRef != null) {
			int ownerEntityId = ownerRef.getId();
			if (entityData.get(DATA_OWNER_ENTITY_ID) != ownerEntityId) {
				entityData.set(DATA_OWNER_ENTITY_ID, ownerEntityId);
			}
		}
		if (kind == 3) {
			if (tickCount > 11) {
				discard();
			}
			return;
		}
		if (kind == 4) {
			if (tickCount > 15) {
				discard();
			}
			return;
		}
		if (kind == 5) {
			if (ownerRef == null || !ownerRef.isAlive() || !PaladinShieldManager.isActive(ownerRef)) {
				discard();
				return;
			}
			setPos(ownerRef.getX(), ownerRef.getY(), ownerRef.getZ());
			return;
		}
		if (kind == 6) {
			if (tickCount > 400) {
				discard();
			}
			return;
		}
		if (kind == 7) {
			if (tickCount > 160) {
				discard();
			}
			return;
		}
		if (kind == 8) {
			if (ownerRef == null || !ownerRef.isAlive() || !ThornsSkinManager.isActive(ownerRef)) {
				discard();
				return;
			}
			setPos(ownerRef.getX(), ownerRef.getY(), ownerRef.getZ());
			return;
		}
		if (kind == 9) {
			if (ownerRef == null || !ownerRef.isAlive() || !WindStepManager.isActive(ownerRef)) {
				discard();
				return;
			}
			setPos(ownerRef.getX(), ownerRef.getY(), ownerRef.getZ());
			return;
		}
		if (kind == 10) {
			if (tickCount > 100) {
				discard();
			}
			return;
		}
		if (kind == 13) {
			if (tickCount > 200) {
				discard();
				return;
			}
			Vec3 dir = getLookAngle();
			double speed = 1.0 * Math.max(0.1, speedMultiplier);
			Vec3 prevPos = position();
			setPos(getX() + dir.x * speed, getY() + dir.y * speed, getZ() + dir.z * speed);
			double radius = 0.8;
			AABB box = new AABB(getX() - radius, getY() - radius, getZ() - radius, getX() + radius, getY() + radius, getZ() + radius);
			List<Entity> targets = serverLevel.getEntities(this, box,
					candidate -> candidate instanceof LivingEntity living && living.isAlive()
							&& !(candidate instanceof Player p && (p.isCreative() || p.isSpectator())));
			LivingEntity ownerLiving = ownerRef;
			if (ownerLiving == null && owner != null) {
				ownerLiving = serverLevel.getServer().getPlayerList().getPlayer(owner);
			}
			final LivingEntity finalOwnerLiving = ownerLiving;
			ServerPlayer ownerPlayer = finalOwnerLiving instanceof ServerPlayer sp ? sp : null;
			if (blockedByGuildShield(serverLevel, finalOwnerLiving, prevPos, position(), damage)) {
				return;
			}
			LivingEntity best = null;
			double bestDist = Double.MAX_VALUE;
			for (Entity target : targets) {
				if (owner != null && target.getUUID().equals(owner)) {
					continue;
				}
				if (finalOwnerLiving != null && !(finalOwnerLiving instanceof Player)
						&& !(target instanceof Player)
						&& !(target instanceof net.minecraft.world.entity.npc.villager.AbstractVillager)) {
					continue;
				}
				if (target instanceof LivingEntity living) {
					double dist = living.distanceToSqr(getX(), getY(), getZ());
					if (dist < bestDist) {
						bestDist = dist;
						best = living;
					}
				}
			}
			if (best != null) {
				DamageSource source = finalOwnerLiving != null
						? serverLevel.damageSources().indirectMagic(this, finalOwnerLiving)
						: serverLevel.damageSources().magic();
				double finalDamage = damage;
				if (ownerPlayer != null && castRuntime != null) {
					finalDamage = SpecialAttrEngine.modifyProjectileDamage(ownerPlayer, best, castRuntime, finalDamage);
					SpecialAttrEngine.markSpellKillXp(ownerPlayer, best, castRuntime);
				}
				boolean wasAlive = best.isAlive();
				best.hurtServer(serverLevel, source, (float) finalDamage);
				if (best.isAlive()) {
					Vec3 horiz = new Vec3(dir.x, 0.0, dir.z);
					if (horiz.lengthSqr() > 1.0E-6) {
						horiz = horiz.normalize();
						// 水平冲量 0.38 + 轻微上抛 ≈ 击退 4 格
						best.setDeltaMovement(horiz.x * 0.38, 0.26, horiz.z * 0.38);
						best.syncVelocity = true;
					}
				}
				if (ownerPlayer != null && castRuntime != null) {
					SpecialAttrEngine.onProjectileHitResolved(ownerPlayer, best, castRuntime, wasAlive && !best.isAlive(), serverLevel, position());
				}
				SpellVisuals.bladeHit(serverLevel, position());
				serverLevel.playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.TRIDENT_HIT, net.minecraft.sounds.SoundSource.PLAYERS, 0.9F, 0.8F);
				discard();
			}
			return;
		}
		if (kind == 14) {
			if (ownerRef == null || !ownerRef.isAlive() || !com.zeroday.aozhe.spell.FrostTrapManager.isChilled(ownerRef)) {
				discard();
				return;
			}
			setPos(ownerRef.getX(), ownerRef.getY(), ownerRef.getZ());
			return;
		}
		if (kind == 15) {
			if (tickCount > 100) {
				discard();
				return;
			}
			Vec3 dir = getLookAngle();
			double speed = 1.2 * Math.max(0.1, speedMultiplier);
			Vec3 prevPos = position();
			setPos(getX() + dir.x * speed, getY() + dir.y * speed, getZ() + dir.z * speed);
			double radius = 1.0;
			AABB box = new AABB(getX() - radius, getY() - radius, getZ() - radius, getX() + radius, getY() + radius, getZ() + radius);
			List<Entity> targets = serverLevel.getEntities(this, box,
					candidate -> candidate instanceof LivingEntity living && living.isAlive()
							&& !(candidate instanceof Player p && (p.isCreative() || p.isSpectator())));
			LivingEntity ownerLiving = ownerRef;
			if (ownerLiving == null && owner != null) {
				ownerLiving = serverLevel.getServer().getPlayerList().getPlayer(owner);
			}
			final LivingEntity finalOwnerLiving = ownerLiving;
			ServerPlayer ownerPlayer = finalOwnerLiving instanceof ServerPlayer sp ? sp : null;
			if (blockedByGuildShield(serverLevel, finalOwnerLiving, prevPos, position(), damage)) {
				return;
			}
			LivingEntity best = null;
			double bestDist = Double.MAX_VALUE;
			for (Entity target : targets) {
				if (owner != null && target.getUUID().equals(owner)) {
					continue;
				}
				if (finalOwnerLiving != null && !(finalOwnerLiving instanceof Player)
						&& !(target instanceof Player)
						&& !(target instanceof net.minecraft.world.entity.npc.villager.AbstractVillager)) {
					continue;
				}
				if (target instanceof LivingEntity living) {
					double dist = living.distanceToSqr(getX(), getY(), getZ());
					if (dist < bestDist) {
						bestDist = dist;
						best = living;
					}
				}
			}
			if (best != null) {
				long now = serverLevel.getServer().getTickCount();
				DamageSource source = finalOwnerLiving != null
						? serverLevel.damageSources().indirectMagic(this, finalOwnerLiving)
						: serverLevel.damageSources().magic();
				double finalDamage = damage;
				if (ownerPlayer != null && castRuntime != null) {
					finalDamage = SpecialAttrEngine.modifyProjectileDamage(ownerPlayer, best, castRuntime, finalDamage);
					SpecialAttrEngine.markSpellKillXp(ownerPlayer, best, castRuntime);
				}
				boolean wasAlive = best.isAlive();
				best.hurtServer(serverLevel, source, (float) finalDamage);
				if (ownerPlayer != null && castRuntime != null) {
					SpecialAttrEngine.onProjectileHitResolved(ownerPlayer, best, castRuntime, wasAlive && !best.isAlive(), serverLevel, position());
				}
				if (best.isAlive()) {
					com.zeroday.aozhe.spell.ThunderSpearManager.paralyze(best, com.zeroday.aozhe.spell.ThunderSpearSpell.PARALYZE_TICKS, now);
					boolean fromPlayer = finalOwnerLiving == null || finalOwnerLiving instanceof Player;
					com.zeroday.aozhe.spell.ThunderSpearManager.applyChain(best, owner, finalOwnerLiving, fromPlayer,
							secondaryDamage, castRuntime, com.zeroday.aozhe.spell.ThunderSpearSpell.CHAIN_TICKS,
							com.zeroday.aozhe.spell.ThunderSpearSpell.CHAIN_INTERVAL);
				}
				SpellVisuals.bladeHit(serverLevel, position());
				serverLevel.playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.TRIDENT_HIT, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.7F);
				discard();
			}
			return;
		}
		if (kind == 16) {
			if (ownerRef == null || !ownerRef.isAlive() || !com.zeroday.aozhe.spell.ThunderSpearManager.isChained(ownerRef)) {
				discard();
				return;
			}
			setPos(ownerRef.getX(), ownerRef.getY(), ownerRef.getZ());
			return;
		}
		if (kind == 17) {
			if (tickCount > 8) {
				discard();
			}
			return;
		}
		if (kind == 18 || kind == 19) {
			if (tickCount > 16) {
				discard();
			}
			return;
		}
		if (kind == 20) {
			if (ownerRef == null || !ownerRef.isAlive() || !com.zeroday.aozhe.spell.MirrorShieldManager.hasShield(ownerRef)) {
				discard();
				return;
			}
			setPos(ownerRef.getX(), ownerRef.getY(), ownerRef.getZ());
			return;
		}
		if (kind == 21) {
			if (tickCount > 18) {
				discard();
			}
			return;
		}
		if (kind == 22) {
			if (tickCount > 200) {
				discard();
			}
			return;
		}
		if (kind == 23) {
			if (tickCount > 30) {
				discard();
			}
			return;
		}
		if (kind == 24) {
			if (ownerRef == null || !ownerRef.isAlive() || !com.zeroday.aozhe.spell.FrostArmorManager.hasArmor(ownerRef)) {
				discard();
				return;
			}
			setPos(ownerRef.getX(), ownerRef.getY(), ownerRef.getZ());
			return;
		}
		if (kind == 25) {
			if (tickCount > 12) {
				discard();
			}
			return;
		}
		if (kind == 26) {
			if (tickCount > 16) {
				discard();
			}
			return;
		}
		if (kind == 27) {
			if (tickCount > 18) {
				discard();
			}
			return;
		}
		if (kind == 28) {
			if (tickCount == 6) {
				impactFallingIce(serverLevel);
			}
			if (tickCount > 24) {
				discard();
			}
			return;
		}
		if (kind == 29) {
			// 公会保护罩边界：由 GuildManager 维护生命周期，自身不自动回收
			return;
		}
		if (kind == 30) {
			// 圣光炮激光：立即释放模式(style 偶数) 1 秒自动回收；持续引导由 HolyCannonManager 维护
			if ((syncedVfxStyle() & 1) == 0 && tickCount > 22) {
				discard();
			}
			return;
		}
		if (kind == 31) {
			if (tickCount > 204) {
				discard();
			}
			return;
		}
		if (kind == 2) {
			if (tickCount > 80) {
				discard();
				return;
			}
			Vec3 dir = getLookAngle();
			// 服务端权威推进实体；客户端粒子/拖尾直接以该实体当前位置为原点渲染，随实体一起移动
			double speed = 1.2 * Math.max(0.1, speedMultiplier);
			Vec3 prevPos = position();
			setPos(getX() + dir.x * speed, getY() + dir.y * speed, getZ() + dir.z * speed);
			double radius = 0.9 * (castRuntime != null ? castRuntime.areaMultiplier() : 1.0);
			AABB box = new AABB(getX() - radius, getY() - radius, getZ() - radius, getX() + radius, getY() + radius, getZ() + radius);
			List<Entity> targets = serverLevel.getEntities(this, box,
					candidate -> candidate instanceof LivingEntity living && living.isAlive()
							&& !(candidate instanceof Player p && (p.isCreative() || p.isSpectator())));
			LivingEntity ownerLiving = ownerRef;
			if (ownerLiving == null && owner != null) {
				ownerLiving = serverLevel.getServer().getPlayerList().getPlayer(owner);
			}
			final LivingEntity finalOwnerLiving = ownerLiving;
			ServerPlayer ownerPlayer = finalOwnerLiving instanceof ServerPlayer sp ? sp : null;
			if (blockedByGuildShield(serverLevel, finalOwnerLiving, prevPos, position(), damage)) {
				return;
			}
			for (Entity target : targets) {
				if ((owner != null && target.getUUID().equals(owner)) || !hitTargets.add(target.getUUID())) {
					continue;
				}
				// 怪物施放的剑刃命中玩家或村民
				if (finalOwnerLiving != null && !(finalOwnerLiving instanceof Player)
						&& !(target instanceof Player)
						&& !(target instanceof net.minecraft.world.entity.npc.villager.AbstractVillager)) {
					continue;
				}
				if (target instanceof LivingEntity living) {
					DamageSource source = finalOwnerLiving != null
							? serverLevel.damageSources().indirectMagic(this, finalOwnerLiving)
							: serverLevel.damageSources().magic();
					double finalDamage = damage;
					if (ownerPlayer != null && castRuntime != null) {
						finalDamage = SpecialAttrEngine.modifyProjectileDamage(ownerPlayer, living, castRuntime, finalDamage);
						SpecialAttrEngine.markSpellKillXp(ownerPlayer, living, castRuntime);
					}
					boolean wasAlive = living.isAlive();
					living.hurtServer(serverLevel, source, (float) finalDamage);
					if (ownerPlayer != null && castRuntime != null) {
						SpecialAttrEngine.onProjectileHitResolved(ownerPlayer, living, castRuntime, wasAlive && !living.isAlive(), serverLevel, position());
					}
					SpellVisuals.bladeHit(serverLevel, position());
				}
			}
		}
	}

	/** 公会保护罩拦截：飞行物分段从罩外进入罩内时在边界截停，扣真实伤害并播放护盾格挡特效。 */
	private boolean blockedByGuildShield(ServerLevel level, LivingEntity ownerLiving, Vec3 from, Vec3 to, double rawDamage) {
		UUID ownerId = owner != null ? owner : (ownerLiving != null ? ownerLiving.getUUID() : null);
		com.zeroday.aozhe.guild.GuildManager.ShieldBlock block =
				com.zeroday.aozhe.guild.GuildManager.interceptProjectile(level, ownerId, ownerLiving, from, to, rawDamage);
		if (block == null) {
			return false;
		}
		SpellVisuals.bladeHit(level, block.point());
		level.playSound(null, block.point().x, block.point().y, block.point().z,
				net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, net.minecraft.sounds.SoundSource.PLAYERS, 0.95F, 0.72F);
		discard();
		return true;
	}

	/** 落冰砸地结算：半径 2.5 格内有效目标，每目标受到 固定伤害 + 目标最大生命×百分比，再乘冰元素抗性。 */
	private void impactFallingIce(ServerLevel level) {
		double radius = 2.5;
		AABB box = new AABB(getX() - radius, getY() - 2.5, getZ() - radius, getX() + radius, getY() + 5.0, getZ() + radius);
		LivingEntity ownerLiving = ownerRef;
		if (ownerLiving == null && owner != null) {
			ownerLiving = level.getServer().getPlayerList().getPlayer(owner);
		}
		final LivingEntity finalOwner = ownerLiving;
		boolean fromPlayer = vfxStyle == 1 || finalOwner instanceof Player;
		java.util.UUID casterId = owner != null ? owner : (finalOwner != null ? finalOwner.getUUID() : null);
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
				entity -> entity.distanceToSqr(this) <= radius * radius
						&& validFallingIceTarget(fromPlayer, casterId, entity));
		DamageSource source = finalOwner != null
				? level.damageSources().indirectMagic(this, finalOwner)
				: level.damageSources().magic();
		for (LivingEntity target : targets) {
			double raw = damage + target.getMaxHealth() * secondaryDamage;
			double resisted = com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(target,
					com.zeroday.aozhe.api.AozheElement.ICE, raw);
			target.hurtServer(level, source, (float) resisted);
			SpellVisuals.bladeHit(level, target.position().add(0.0, 0.5, 0.0));
		}
		level.playSound(null, getX(), getY() + 0.5, getZ(), net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.55F);
		level.playSound(null, getX(), getY() + 0.5, getZ(), net.minecraft.sounds.SoundEvents.POWDER_SNOW_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.65F);
		level.playSound(null, getX(), getY() + 0.5, getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 0.55F);
	}

	private static boolean validFallingIceTarget(boolean fromPlayer, java.util.UUID casterId, LivingEntity entity) {
		if (fromPlayer) {
			// 玩家落冰：任何存活生物（含自然精灵与其他模组的中立/自定义生物），除施法者、创造/旁观玩家、盔甲架
			return com.zeroday.aozhe.spell.SpellTargeting.isPlayerSpellTarget(casterId, entity);
		}
		if (entity instanceof ServerPlayer player) {
			return !player.isCreative() && !player.isSpectator();
		}
		// 冰魔施放的落冰可攻击除其他冰魔外的任何生物（包括先攻击它的铁傀儡/狼/其他怪物/村民）
		return !(entity instanceof com.zeroday.aozhe.entity.IceDemonEntity);
	}
}
