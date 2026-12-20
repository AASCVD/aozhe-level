package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 冰锤运行时管理：
 * 1) 施法时附近 10 格内目标升空 0.5 秒（10t 漂浮），落地后获得 70% 缓慢（默认 5 秒）；
 * 2) 在施法原地生成持续 20 秒（400t）的寒冰场（半径 10 格）：场内敌人移速 -10%，并陷入 7 秒霜冻，每秒损失 5% 最大生命。
 */
public final class IceHammerManager {
	public static final double RADIUS = 10.0;
	public static final int LIFT_TICKS = 10;
	public static final int LAND_SLOW_TICKS = 100;
	public static final double LAND_SLOW_AMOUNT = -0.70;
	public static final int FIELD_TICKS = 400;
	public static final double FIELD_SLOW_AMOUNT = -0.10;
	public static final int FROSTBITE_TICKS = 140;
	public static final int FROSTBITE_INTERVAL = 20;
	public static final double FROSTBITE_PERCENT = 0.05;

	public static final Identifier LAND_SLOW_ID = AozheMod.id("ice_hammer_land_slow");
	public static final Identifier FIELD_SLOW_ID = AozheMod.id("ice_field_slow");

	private static final Map<UUID, LiftState> LIFTS = new HashMap<>();
	private static final Map<UUID, LandSlowState> LAND_SLOWS = new HashMap<>();
	private static final List<FieldState> FIELDS = new ArrayList<>();
	private static final Map<UUID, FrostState> FROSTBITES = new HashMap<>();
	private static final Map<UUID, LivingEntity> FIELD_SLOWED = new HashMap<>();

	private IceHammerManager() {
	}

	private static final class LiftState {
		private final LivingEntity entity;
		private final long landTick;

		private LiftState(LivingEntity entity, long landTick) {
			this.entity = entity;
			this.landTick = landTick;
		}
	}

	private static final class LandSlowState {
		private final LivingEntity entity;
		private long expiresAtTick;

		private LandSlowState(LivingEntity entity, long expiresAtTick) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
		}
	}

	private static final class FieldState {
		private final ServerLevel level;
		private final Vec3 center;
		private final long expiresAtTick;
		private final boolean fromPlayer;
		private final CastRuntime runtime;
		private final java.util.UUID casterId;
		private SpellVfxEntity vfx;

		private FieldState(ServerLevel level, Vec3 center, long expiresAtTick, boolean fromPlayer, CastRuntime runtime, java.util.UUID casterId) {
			this.level = level;
			this.center = center;
			this.expiresAtTick = expiresAtTick;
			this.fromPlayer = fromPlayer;
			this.runtime = runtime;
			this.casterId = casterId;
		}
	}

	private static final class FrostState {
		private final LivingEntity entity;
		private long nextDamageTick;
		private long endTick;
		private final double damageMultiplier;
		private final double flatBonus;
		private final java.util.UUID casterId;

		private FrostState(LivingEntity entity, long nextDamageTick, long endTick, CastRuntime runtime, java.util.UUID casterId) {
			this.entity = entity;
			this.nextDamageTick = nextDamageTick;
			this.endTick = endTick;
			this.damageMultiplier = runtime != null ? runtime.damageMultiplier() : 1.0;
			this.flatBonus = runtime != null ? runtime.flatDamageBonus() : 0.0;
			this.casterId = casterId;
		}
	}

	/** 对施法者周围 10 格内的有效敌人施放冰锤并生成寒冰场。 */
	public static void cast(LivingEntity caster) {
		cast(caster, null);
	}

	public static void cast(LivingEntity caster, CastRuntime runtime) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		boolean fromPlayer = caster instanceof Player;
		UUID casterId = fromPlayer ? caster.getUUID() : null;
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class,
				caster.getBoundingBox().inflate(RADIUS),
				entity -> entity.distanceToSqr(caster) <= RADIUS * RADIUS && isAffected(fromPlayer, casterId, entity));
		for (LivingEntity target : targets) {
			target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, LIFT_TICKS + 2, 1, false, false, true));
			LIFTS.put(target.getUUID(), new LiftState(target, now + LIFT_TICKS));
		}
		Vec3 center = caster.position();
		FieldState field = new FieldState(level, center, now + FIELD_TICKS, fromPlayer, runtime, caster instanceof Player p ? p.getUUID() : null);
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.ICE_FIELD_VFX, level);
		vfx.setPos(center);
		level.addFreshEntity(vfx);
		field.vfx = vfx;
		FIELDS.add(field);
		level.playSound(null, center.x, center.y + 1.0, center.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 0.65F);
		level.playSound(null, center.x, center.y + 1.0, center.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 0.55F);
		level.playSound(null, center.x, center.y + 1.0, center.z, SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
		if (caster instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.ice_hammer.cast", targets.size()));
		}
	}

	private static boolean isAffected(boolean fromPlayer, UUID casterId, LivingEntity entity) {
		return SpellTargeting.isValidSpellTarget(fromPlayer, casterId, entity);
	}

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		// 1) 升空结束 → 落地获得 70% 缓慢
		if (!LIFTS.isEmpty()) {
			for (LiftState lift : new ArrayList<>(LIFTS.values())) {
				LivingEntity entity = lift.entity;
				if (entity == null || !entity.isAlive() || entity.isRemoved()) {
					LIFTS.remove(entity == null ? null : entity.getUUID());
					continue;
				}
				if (now >= lift.landTick) {
					LIFTS.remove(entity.getUUID());
					applyOrUpdateModifier(entity, Attributes.MOVEMENT_SPEED, LAND_SLOW_ID, LAND_SLOW_AMOUNT);
					LAND_SLOWS.put(entity.getUUID(), new LandSlowState(entity, now + LAND_SLOW_TICKS));
					if (entity.level() instanceof ServerLevel level) {
						SpellVisuals.bladeHit(level, entity.position().add(0.0, 0.3, 0.0));
						level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 0.7F, 0.9F);
					}
				}
			}
		}
		// 2) 落地缓慢到期
		if (!LAND_SLOWS.isEmpty()) {
			for (LandSlowState state : new ArrayList<>(LAND_SLOWS.values())) {
				LivingEntity entity = state.entity;
				if (entity == null || !entity.isAlive() || entity.isRemoved() || now >= state.expiresAtTick) {
					if (entity != null) {
						removeModifier(entity, Attributes.MOVEMENT_SPEED, LAND_SLOW_ID);
					}
					LAND_SLOWS.remove(entity == null ? null : entity.getUUID());
				}
			}
		}
		// 3) 寒冰场到期清理
		if (!FIELDS.isEmpty()) {
			for (FieldState field : new ArrayList<>(FIELDS)) {
				if (now >= field.expiresAtTick) {
					if (field.vfx != null && !field.vfx.isRemoved()) {
						field.vfx.discard();
					}
					FIELDS.remove(field);
				}
			}
		}
		// 4) 场内效果：-10% 移速 + 7 秒霜冻（每秒 5% 最大生命）
		Map<UUID, LivingEntity> inField = new HashMap<>();
		for (FieldState field : FIELDS) {
			List<LivingEntity> entities = field.level.getEntitiesOfClass(LivingEntity.class,
					new AABB(field.center.x - RADIUS, field.center.y - 6.0, field.center.z - RADIUS,
							field.center.x + RADIUS, field.center.y + 10.0, field.center.z + RADIUS),
					entity -> SpellTargeting.isValidSpellTarget(field.fromPlayer, field.casterId, entity)
							&& entity.distanceToSqr(field.center.x, entity.getY(), field.center.z) <= RADIUS * RADIUS);
			for (LivingEntity entity : entities) {
				inField.put(entity.getUUID(), entity);
				FrostState frost = FROSTBITES.get(entity.getUUID());
				if (frost == null || frost.entity != entity) {
					FROSTBITES.put(entity.getUUID(), new FrostState(entity, now + FROSTBITE_INTERVAL, now + FROSTBITE_TICKS, field.runtime, field.casterId));
				} else {
					frost.endTick = now + FROSTBITE_TICKS;
					if (frost.nextDamageTick < now) {
						frost.nextDamageTick = now + FROSTBITE_INTERVAL;
					}
				}
			}
		}
		// 离开寒冰场的实体移除 -10% 移速
		for (Map.Entry<UUID, LivingEntity> entry : new ArrayList<>(FIELD_SLOWED.entrySet())) {
			if (!inField.containsKey(entry.getKey())) {
				LivingEntity entity = entry.getValue();
				if (entity != null) {
					removeModifier(entity, Attributes.MOVEMENT_SPEED, FIELD_SLOW_ID);
				}
				FIELD_SLOWED.remove(entry.getKey());
			}
		}
		for (Map.Entry<UUID, LivingEntity> entry : inField.entrySet()) {
			LivingEntity entity = entry.getValue();
			applyOrUpdateModifier(entity, Attributes.MOVEMENT_SPEED, FIELD_SLOW_ID, FIELD_SLOW_AMOUNT);
			FIELD_SLOWED.put(entry.getKey(), entity);
		}
		// 5) 霜冻每秒伤害
		if (!FROSTBITES.isEmpty()) {
			for (FrostState frost : new ArrayList<>(FROSTBITES.values())) {
				LivingEntity entity = frost.entity;
				if (entity == null || !entity.isAlive() || entity.isRemoved() || now >= frost.endTick) {
					FROSTBITES.remove(entity == null ? null : entity.getUUID());
					continue;
				}
				if (now >= frost.nextDamageTick && entity.level() instanceof ServerLevel level) {
				double damage = Math.max(1.0, entity.getMaxHealth() * FROSTBITE_PERCENT * frost.damageMultiplier + frost.flatBonus);
				damage = com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(entity, com.zeroday.aozhe.api.AozheElement.ICE, damage);
				ServerPlayer frostCaster = frost.casterId == null ? null : level.getServer().getPlayerList().getPlayer(frost.casterId);
				net.minecraft.world.damagesource.DamageSource frostSource = frostCaster != null
						? level.damageSources().indirectMagic(frostCaster, frostCaster)
						: level.damageSources().magic();
				entity.hurtServer(level, frostSource, (float) damage);
					frost.nextDamageTick = now + FROSTBITE_INTERVAL;
				}
			}
		}
	}

	private static void applyOrUpdateModifier(LivingEntity entity, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			Identifier id, double amount) {
		AttributeInstance instance = entity.getAttribute(attribute);
		if (instance != null) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void removeModifier(LivingEntity entity, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, Identifier id) {
		AttributeInstance instance = entity.getAttribute(attribute);
		if (instance != null) {
			instance.removeModifier(id);
		}
	}
}
