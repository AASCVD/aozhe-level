package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * 火油瓶运行时管理：在前方 8 格落点生成半径 3 格燃烧区域，持续 5 秒（100t），每秒（20t）造成一次伤害；
 * 燃烧只造成伤害、不破坏方块、不放置火方块。领域总伤害上限 1 亿（单跳封顶 2000 万 × 5 跳）。
 */
public final class FireOilManager {
	public static final double RANGE = 8.0;
	public static final double RADIUS = 3.0;
	public static final int FIELD_TICKS = 100;
	public static final int DAMAGE_INTERVAL = 20;
	public static final int DAMAGE_TICKS = 5;
	public static final double TOTAL_DAMAGE_CAP = 100_000_000.0;
	public static final double PER_TICK_DAMAGE_CAP = TOTAL_DAMAGE_CAP / DAMAGE_TICKS;

	private static final List<FieldState> FIELDS = new ArrayList<>();

	private FireOilManager() {
	}

	private static final class FieldState {
		private final ServerLevel level;
		private final Vec3 center;
		private final long expiresAtTick;
		private long nextDamageTick;
		private final double perTickDamage;
		private final boolean fromPlayer;
		private final LivingEntity casterRef;
		private SpellVfxEntity vfx;

		private FieldState(ServerLevel level, Vec3 center, long expiresAtTick, long nextDamageTick, double perTickDamage,
				boolean fromPlayer, LivingEntity casterRef) {
			this.level = level;
			this.center = center;
			this.expiresAtTick = expiresAtTick;
			this.nextDamageTick = nextDamageTick;
			this.perTickDamage = perTickDamage;
			this.fromPlayer = fromPlayer;
			this.casterRef = casterRef;
		}
	}

	public static void cast(LivingEntity caster, Vec3 horizontalDirection, double perTickDamage) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		Vec3 forward = new Vec3(horizontalDirection.x, 0.0, horizontalDirection.z);
		if (forward.lengthSqr() < 1.0E-6) {
			double yaw = Math.toRadians(caster.getYRot());
			forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
		}
		forward = forward.normalize();
		double cx = caster.getX() + forward.x * RANGE;
		double cz = caster.getZ() + forward.z * RANGE;
		double cy = findGroundY(level, cx, caster.getY(), cz);
		Vec3 center = new Vec3(cx, cy + 0.04, cz);
		double perTick = Math.max(0.0, Math.min(PER_TICK_DAMAGE_CAP, perTickDamage));
		FieldState field = new FieldState(level, center, now + FIELD_TICKS, now + DAMAGE_INTERVAL, perTick,
				caster instanceof net.minecraft.world.entity.player.Player, caster);
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.FIRE_OIL_VFX, level);
		vfx.setPos(center);
		level.addFreshEntity(vfx);
		field.vfx = vfx;
		FIELDS.add(field);
		level.playSound(null, cx, cy + 0.6, cz, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7F, 1.3F);
		level.playSound(null, cx, cy + 0.6, cz, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.85F);
		level.playSound(null, cx, cy + 0.6, cz, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.35F, 1.4F);
		if (caster instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.fire_oil.cast",
					com.zeroday.aozhe.WandServiceFmt.fmt(perTick)));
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

	private static boolean isValidTarget(FieldState field, LivingEntity entity) {
		return SpellTargeting.isValidSpellTarget(field.fromPlayer, field.casterRef != null ? field.casterRef.getUUID() : null, entity);
	}

	public static void tick(MinecraftServer server) {
		if (FIELDS.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (FieldState field : new ArrayList<>(FIELDS)) {
			AABB box = new AABB(field.center.x - RADIUS, field.center.y - 4.0, field.center.z - RADIUS,
					field.center.x + RADIUS, field.center.y + 6.0, field.center.z + RADIUS);
			List<LivingEntity> targets = field.level.getEntitiesOfClass(LivingEntity.class, box,
					entity -> isValidTarget(field, entity)
							&& horizontalDistanceSq(entity, field.center) <= RADIUS * RADIUS
							&& Math.abs(entity.getY() - field.center.y) <= 5.0);
			if (now >= field.nextDamageTick && now <= field.expiresAtTick) {
				DamageSource source = field.casterRef != null && field.casterRef.isAlive()
						? field.level.damageSources().indirectMagic(field.casterRef, field.casterRef)
						: field.level.damageSources().onFire();
				for (LivingEntity target : targets) {
					if (target.isAlive()) {
					double resisted = com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(target,
							com.zeroday.aozhe.api.AozheElement.FIRE, field.perTickDamage);
					target.hurtServer(field.level, source, (float) resisted);
					}
				}
				field.nextDamageTick += DAMAGE_INTERVAL;
				field.level.playSound(null, field.center.x, field.center.y + 0.5, field.center.z,
						SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.0F);
			}
			if (now >= field.expiresAtTick) {
				if (field.vfx != null && !field.vfx.isRemoved()) {
					field.vfx.discard();
				}
				FIELDS.remove(field);
			}
		}
	}

	private static double horizontalDistanceSq(LivingEntity entity, Vec3 center) {
		double dx = entity.getX() - center.x;
		double dz = entity.getZ() - center.z;
		return dx * dx + dz * dz;
	}
}
