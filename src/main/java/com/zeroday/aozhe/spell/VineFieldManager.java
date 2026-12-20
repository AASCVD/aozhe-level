package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
 * 缠藤领域运行时管理：
 * 前方 10 格地面生成半径 4 格藤蔓领域，持续 8 秒（160t）；领域内敌人移速 -35%（随技能等级成长，上限 -60%），
 * 每 2 秒受到一次伤害（基础 1，随法杖/技能倍率成长，领域总伤害上限 5 亿）并被禁锢 0.3 秒（6t）；
 * 施法者在自己的领域内移速 +10%。
 */
public final class VineFieldManager {
	public static final double RANGE = 10.0;
	public static final double RADIUS = 4.0;
	public static final int FIELD_TICKS = 160;
	public static final int DAMAGE_INTERVAL = 40;
	public static final int ROOT_TICKS = 6;
	public static final double BASE_SLOW_PERCENT = 35.0;
	public static final double MAX_SLOW_PERCENT = 60.0;
	public static final double SLOW_PERCENT_PER_LEVEL = 1.32;
	public static final double TOTAL_DAMAGE_CAP = 500_000_000.0;
	public static final int DAMAGE_TICKS = 4;
	public static final double PER_TICK_DAMAGE_CAP = TOTAL_DAMAGE_CAP / DAMAGE_TICKS;
	public static final double ALLY_SPEED_BONUS = 0.10;

	public static final Identifier ENEMY_SLOW_ID = AozheMod.id("vines_enemy_slow");
	public static final Identifier ROOT_ID = AozheMod.id("vines_root");
	public static final Identifier ALLY_SPEED_ID = AozheMod.id("vines_ally_speed");

	private static final List<FieldState> FIELDS = new ArrayList<>();
	private static final Map<UUID, SlowState> SLOWED = new HashMap<>();
	private static final Map<UUID, RootState> ROOTS = new HashMap<>();
	private static final Map<UUID, LivingEntity> CASTER_SPED = new HashMap<>();

	private VineFieldManager() {
	}

	private static final class FieldState {
		private final ServerLevel level;
		private final Vec3 center;
		private final long expiresAtTick;
		private long nextDamageTick;
		private final double slowAmount;
		private final double perTickDamage;
		private final boolean fromPlayer;
		private final UUID casterId;
		private final LivingEntity casterRef;
		private SpellVfxEntity vfx;

		private FieldState(ServerLevel level, Vec3 center, long expiresAtTick, long nextDamageTick, double slowAmount,
				double perTickDamage, boolean fromPlayer, UUID casterId, LivingEntity casterRef) {
			this.level = level;
			this.center = center;
			this.expiresAtTick = expiresAtTick;
			this.nextDamageTick = nextDamageTick;
			this.slowAmount = slowAmount;
			this.perTickDamage = perTickDamage;
			this.fromPlayer = fromPlayer;
			this.casterId = casterId;
			this.casterRef = casterRef;
		}
	}

	private static final class SlowState {
		private final LivingEntity entity;
		private double amount;

		private SlowState(LivingEntity entity, double amount) {
			this.entity = entity;
			this.amount = amount;
		}
	}

	private static final class RootState {
		private final LivingEntity entity;
		private final long untilTick;

		private RootState(LivingEntity entity, long untilTick) {
			this.entity = entity;
			this.untilTick = untilTick;
		}
	}

	/** 施法入口：slowPercent 为敌人减速百分比（35~60），perTickDamage 为每 2 秒一次伤害（已封顶到 1.25 亿）。 */
	public static void cast(LivingEntity caster, double slowPercent, double perTickDamage) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		Vec3 look = caster.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 1.0E-6) {
			double yaw = Math.toRadians(caster.getYRot());
			forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
		}
		forward = forward.normalize();
		double cx = caster.getX() + forward.x * RANGE;
		double cz = caster.getZ() + forward.z * RANGE;
		double cy = findGroundY(level, cx, caster.getY(), cz);
		Vec3 center = new Vec3(cx, cy + 0.05, cz);
		double slowAmount = Math.max(0.0, Math.min(MAX_SLOW_PERCENT, slowPercent)) / 100.0;
		double perTick = Math.max(0.0, Math.min(PER_TICK_DAMAGE_CAP, perTickDamage));
		FieldState field = new FieldState(level, center, now + FIELD_TICKS, now + DAMAGE_INTERVAL, slowAmount, perTick,
				caster instanceof Player, caster.getUUID(), caster);
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.VINE_FIELD_VFX, level);
		vfx.setPos(center);
		level.addFreshEntity(vfx);
		field.vfx = vfx;
		FIELDS.add(field);
		level.playSound(null, cx, cy + 0.8, cz, SoundEvents.GRASS_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
		level.playSound(null, cx, cy + 0.8, cz, SoundEvents.VINE_PLACE, SoundSource.PLAYERS, 0.9F, 1.1F);
		if (caster instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.vines.cast",
					com.zeroday.aozhe.WandServiceFmt.fmt(slowAmount * 100.0), com.zeroday.aozhe.WandServiceFmt.fmt(perTick)));
		}
	}

	private static double findGroundY(ServerLevel level, double x, double startY, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		int top = (int) Math.floor(startY + 3.0);
		int bottom = (int) Math.floor(startY - 8.0);
		for (int y = top; y >= bottom; y--) {
			BlockPos pos = new BlockPos(bx, y, bz);
			if (!level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()) {
				return y + 1.0;
			}
		}
		return startY;
	}

	private static boolean isEnemyTarget(FieldState field, LivingEntity entity) {
		return SpellTargeting.isValidSpellTarget(field.fromPlayer, field.casterId, entity);
	}

	private static List<LivingEntity> enemiesInField(FieldState field) {
		AABB box = new AABB(field.center.x - RADIUS, field.center.y - 6.0, field.center.z - RADIUS,
				field.center.x + RADIUS, field.center.y + 8.0, field.center.z + RADIUS);
		return field.level.getEntitiesOfClass(LivingEntity.class, box,
				entity -> isEnemyTarget(field, entity)
						&& horizontalDistanceSq(entity, field.center) <= RADIUS * RADIUS
						&& Math.abs(entity.getY() - field.center.y) <= 6.0);
	}

	private static double horizontalDistanceSq(LivingEntity entity, Vec3 center) {
		double dx = entity.getX() - center.x;
		double dz = entity.getZ() - center.z;
		return dx * dx + dz * dz;
	}

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		Map<UUID, LivingEntity> slowMap = new HashMap<>();
		Map<UUID, Double> slowAmounts = new HashMap<>();
		Map<UUID, LivingEntity> spedMap = new HashMap<>();
		// 1) 领域内效果与周期伤害/禁锢
		for (FieldState field : new ArrayList<>(FIELDS)) {
			List<LivingEntity> enemies = enemiesInField(field);
			for (LivingEntity enemy : enemies) {
				slowMap.put(enemy.getUUID(), enemy);
				slowAmounts.merge(enemy.getUUID(), field.slowAmount, Math::max);
			}
			// 施法者在自己领域内 +10% 移速
			LivingEntity caster = field.casterRef;
			if (caster != null && caster.isAlive() && !caster.isRemoved()
					&& caster.level() == field.level
					&& Math.abs(caster.getY() - field.center.y) <= 8.0
					&& horizontalDistanceSq(caster, field.center) <= RADIUS * RADIUS) {
				spedMap.put(field.casterId, caster);
			}
			if (now >= field.nextDamageTick && now <= field.expiresAtTick) {
				for (LivingEntity enemy : enemies) {
					double resisted = com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(enemy,
							com.zeroday.aozhe.api.AozheElement.NATURE, field.perTickDamage);
					DamageSource vineSource = field.casterRef != null && field.casterRef.isAlive()
							? field.level.damageSources().indirectMagic(field.casterRef, field.casterRef)
							: field.level.damageSources().magic();
					enemy.hurtServer(field.level, vineSource, (float) resisted);
					applyOrUpdate(enemy, Attributes.MOVEMENT_SPEED, ROOT_ID, -1.0);
					ROOTS.put(enemy.getUUID(), new RootState(enemy, now + ROOT_TICKS));
					if (enemy.isAlive()) {
						SpellVisuals.bladeHit(field.level, enemy.position().add(0.0, 0.5, 0.0));
					}
				}
				field.nextDamageTick += DAMAGE_INTERVAL;
				field.level.playSound(null, field.center.x, field.center.y + 0.5, field.center.z,
						SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 0.8F, 0.85F);
			}
			if (now >= field.expiresAtTick) {
				if (field.vfx != null && !field.vfx.isRemoved()) {
					field.vfx.discard();
				}
				FIELDS.remove(field);
			}
		}
		// 2) 敌人减速（取所有覆盖领域中的最强减速）
		for (Map.Entry<UUID, SlowState> entry : new ArrayList<>(SLOWED.entrySet())) {
			if (!slowMap.containsKey(entry.getKey())) {
				LivingEntity entity = entry.getValue().entity;
				if (entity != null) {
					removeModifier(entity, Attributes.MOVEMENT_SPEED, ENEMY_SLOW_ID);
				}
				SLOWED.remove(entry.getKey());
			}
		}
		for (Map.Entry<UUID, LivingEntity> entry : slowMap.entrySet()) {
			LivingEntity entity = entry.getValue();
			double amount = slowAmounts.getOrDefault(entry.getKey(), 0.0);
			applyOrUpdate(entity, Attributes.MOVEMENT_SPEED, ENEMY_SLOW_ID, -amount);
			SLOWED.put(entry.getKey(), new SlowState(entity, amount));
		}
		// 3) 施法者领域内 +10% 移速
		for (Map.Entry<UUID, LivingEntity> entry : new ArrayList<>(CASTER_SPED.entrySet())) {
			if (!spedMap.containsKey(entry.getKey())) {
				LivingEntity entity = entry.getValue();
				if (entity != null) {
					removeModifier(entity, Attributes.MOVEMENT_SPEED, ALLY_SPEED_ID);
				}
				CASTER_SPED.remove(entry.getKey());
			}
		}
		for (Map.Entry<UUID, LivingEntity> entry : spedMap.entrySet()) {
			LivingEntity entity = entry.getValue();
			applyOrUpdate(entity, Attributes.MOVEMENT_SPEED, ALLY_SPEED_ID, ALLY_SPEED_BONUS);
			CASTER_SPED.put(entry.getKey(), entity);
		}
		// 4) 禁锢到期/清理并锁住水平移动
		for (RootState root : new ArrayList<>(ROOTS.values())) {
			LivingEntity entity = root.entity;
			if (entity == null || !entity.isAlive() || entity.isRemoved() || now >= root.untilTick) {
				if (entity != null) {
					removeModifier(entity, Attributes.MOVEMENT_SPEED, ROOT_ID);
				}
				ROOTS.remove(entity == null ? null : entity.getUUID());
			} else {
				Vec3 motion = entity.getDeltaMovement();
				entity.setDeltaMovement(0.0, motion.y, 0.0);
			}
		}
	}

	private static void applyOrUpdate(LivingEntity entity,
			net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, Identifier id, double amount) {
		AttributeInstance instance = entity.getAttribute(attribute);
		if (instance != null) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void removeModifier(LivingEntity entity,
			net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, Identifier id) {
		AttributeInstance instance = entity.getAttribute(attribute);
		if (instance != null) {
			instance.removeModifier(id);
		}
	}
}
