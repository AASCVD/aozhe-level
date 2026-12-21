package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.element.ElementResistanceRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * 绿色自然小球：自然精灵反击球（追踪敌人、爆炸 6 点自然伤害）与玩家“自然爆”法球
 * （直线飞行至多 10 格、命中/碰墙爆炸、半径 3 格 15 点自然元素伤害）。
 * 伤害逐目标通过 ElementResistanceRegistry 结算（含抗性与元素对立表）。
 */
public final class NatureOrbManager {
	public static final double SPIRIT_ORB_DAMAGE = 6.0;
	public static final double SPIRIT_ORB_RADIUS = 1.5;
	public static final double SPIRIT_ORB_SPEED = 0.55;
	public static final int SPIRIT_ORB_MAX_TICKS = 100;
	public static final double SPIRIT_ATTACK_COOLDOWN_SECONDS = 2.0;
	public static final int SPIRIT_ATTACK_COOLDOWN_TICKS = 40;
	public static final double NATURE_BURST_DAMAGE = 15.0;
	public static final double NATURE_BURST_RADIUS = 3.0;
	public static final double NATURE_BURST_RANGE = 10.0;
	public static final double NATURE_BURST_SPEED = 0.75;
	public static final double NATURE_BURST_HIT_RADIUS = 0.55;
	private static final List<Orb> ORBS = new ArrayList<>();

	private NatureOrbManager() {
	}

	private static final class Orb {
		private final ServerLevel level;
		private final UUID ownerUuid;
		private LivingEntity ownerRef;
		private final UUID targetUuid;
		private final boolean fromPlayer;
		private final ServerPlayer caster;
		private final CastRuntime runtime;
		private final double damage;
		private final double radius;
		private final double range;
		private final double speed;
		private final int maxTicks;
		private Vec3 pos;
		private Vec3 dir;
		private double traveled;
		private int age;
		private SpellVfxEntity vfx;

		private Orb(ServerLevel level, UUID ownerUuid, LivingEntity ownerRef, UUID targetUuid, boolean fromPlayer,
				ServerPlayer caster, CastRuntime runtime, double damage, double radius, double range, double speed,
				int maxTicks, Vec3 start, Vec3 dir) {
			this.level = level;
			this.ownerUuid = ownerUuid;
			this.ownerRef = ownerRef;
			this.targetUuid = targetUuid;
			this.fromPlayer = fromPlayer;
			this.caster = caster;
			this.runtime = runtime;
			this.damage = damage;
			this.radius = radius;
			this.range = range;
			this.speed = speed;
			this.maxTicks = maxTicks;
			this.pos = start;
			this.dir = dir.lengthSqr() > 1.0E-9 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
		}
	}

	/** 自然精灵反击：绿色小球追踪攻击者，接触/超时爆炸，半径内 6 点自然伤害。 */
	public static void spawnSpiritOrb(ServerLevel level, LivingEntity spirit, LivingEntity target, double damage, double radius) {
		if (level == null || spirit == null || target == null || !target.isAlive()) {
			return;
		}
		Vec3 start = new Vec3(spirit.getX(), spirit.getY() + Math.max(0.8, spirit.getBbHeight() * 0.75), spirit.getZ());
		Vec3 dir = target.getEyePosition(0.5F).subtract(start);
		Orb orb = new Orb(level, spirit.getUUID(), spirit, target.getUUID(), false, null, null,
				Math.max(0.0, damage), Math.max(0.1, radius), 64.0, SPIRIT_ORB_SPEED, SPIRIT_ORB_MAX_TICKS, start, dir);
		launch(orb);
		level.playSound(null, start.x, start.y, start.z, SoundEvents.SLIME_ATTACK, SoundSource.HOSTILE, 0.75F, 1.5F);
	}

	/** 玩家“自然爆”：沿视线发射绿色小球，至多 10 格；命中生物或固体方块后爆炸，半径 3 格 15 点自然伤害。 */
	public static void spawnPlayerOrb(ServerLevel level, ServerPlayer caster, Vec3 start, Vec3 direction, double damage,
			CastRuntime runtime) {
		if (level == null || caster == null) {
			return;
		}
		double speed = NATURE_BURST_SPEED * (runtime != null ? Math.max(0.1, runtime.projectileSpeedMultiplier()) : 1.0);
		Orb orb = new Orb(level, caster.getUUID(), caster, null, true, caster, runtime, Math.max(0.0, damage),
				NATURE_BURST_RADIUS, NATURE_BURST_RANGE, speed, 200, start, direction);
		launch(orb);
		level.playSound(null, start.x, start.y, start.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.55F, 1.55F);
	}

	private static void launch(Orb orb) {
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.NATURE_ORB_VFX, orb.level);
		vfx.setVfxStyle(0);
		vfx.ownerRef = orb.ownerRef;
		vfx.setPos(orb.pos.x, orb.pos.y, orb.pos.z);
		orb.level.addFreshEntity(vfx);
		orb.vfx = vfx;
		ORBS.add(orb);
	}

	public static void tick(MinecraftServer server) {
		if (ORBS.isEmpty()) {
			return;
		}
		// 快照迭代：爆炸伤害自然精灵时，其受击反击会立刻 spawnSpiritOrb → ORBS.add(...)；
		// 若直接迭代 ORBS 并 remove 会触发 ConcurrentModificationException 导致服务端崩溃。
		for (Orb orb : new ArrayList<>(ORBS)) {
			if (!ORBS.contains(orb)) {
				continue;
			}
			if (orb.level.getServer() != server) {
				continue;
			}
			try {
				if (!tickOrb(orb)) {
					remove(orb);
					ORBS.remove(orb);
				}
			} catch (RuntimeException ex) {
				// 单个法球异常不得拖垮整个服务端 tick。
				remove(orb);
				ORBS.remove(orb);
				com.zeroday.aozhe.AozheMod.LOGGER.error("Nature orb tick failed; orb discarded", ex);
			}
		}
	}

	private static boolean tickOrb(Orb orb) {
		orb.age++;
		if (orb.age > orb.maxTicks) {
			explode(orb, orb.pos);
			return false;
		}
		// 自然精灵球追踪目标；目标失效则沿最后方向继续飞并在射程终点爆炸
		if (!orb.fromPlayer && orb.targetUuid != null) {
			net.minecraft.world.entity.Entity target = orb.level.getEntity(orb.targetUuid);
			if (target instanceof LivingEntity living && living.isAlive()) {
				Vec3 aim = living.getEyePosition(0.5F).subtract(orb.pos);
				if (aim.lengthSqr() > 1.0E-6) {
					orb.dir = orb.dir.scale(0.55).add(aim.normalize().scale(0.45)).normalize();
				}
				if (living.distanceToSqr(orb.pos.x, orb.pos.y, orb.pos.z) <= 1.0) {
					explode(orb, orb.pos);
					return false;
				}
			}
		}
		Vec3 next = orb.pos.add(orb.dir.scale(orb.speed));
		// 公会保护罩：玩家自然爆法球从罩外进入非己方公会领地时在边界被截停，按法球真实伤害扣护盾，不再穿透。
		if (orb.fromPlayer && orb.caster != null) {
			com.zeroday.aozhe.guild.GuildManager.ShieldBlock block =
					com.zeroday.aozhe.guild.GuildManager.interceptProjectile(orb.level, orb.ownerUuid, orb.caster, orb.pos, next, orb.damage);
			if (block != null) {
				playShieldBlockBurst(orb, block.point());
				return false;
			}
		}
		BlockPos blockPos = BlockPos.containing(next);
		if (!orb.level.getBlockState(blockPos).isAir() && !orb.level.getBlockState(blockPos).canBeReplaced()) {
			explode(orb, orb.pos);
			return false;
		}
		orb.pos = next;
		orb.traveled += orb.speed;
		if (orb.vfx != null && !orb.vfx.isRemoved()) {
			orb.vfx.setPos(orb.pos.x, orb.pos.y, orb.pos.z);
		}
		// 生物碰撞
		double hitRadius = orb.fromPlayer ? NATURE_BURST_HIT_RADIUS : 0.7;
		AABB hitBox = new AABB(orb.pos.x - hitRadius, orb.pos.y - hitRadius, orb.pos.z - hitRadius,
				orb.pos.x + hitRadius, orb.pos.y + hitRadius, orb.pos.z + hitRadius);
		for (LivingEntity candidate : orb.level.getEntitiesOfClass(LivingEntity.class, hitBox, e -> isValidTarget(orb, e))) {
			explode(orb, orb.pos);
			return false;
		}
		if (orb.fromPlayer && orb.traveled >= orb.range) {
			explode(orb, orb.pos);
			return false;
		}
		return true;
	}

	private static boolean isValidTarget(Orb orb, LivingEntity candidate) {
		if (!candidate.isAlive() || candidate.isSpectator() || candidate == orb.ownerRef) {
			return false;
		}
		if (candidate.getUUID().equals(orb.ownerUuid)) {
			return false;
		}
		if (orb.fromPlayer && candidate instanceof Player player && player.isCreative()) {
			return false;
		}
		if (!orb.fromPlayer && candidate instanceof com.zeroday.aozhe.entity.NatureSpiritEntity) {
			return false;
		}
		return true;
	}

	private static void explode(Orb orb, Vec3 at) {
		AABB area = new AABB(at.x - orb.radius, at.y - orb.radius, at.z - orb.radius,
				at.x + orb.radius, at.y + orb.radius, at.z + orb.radius);
		DamageSource source = orb.fromPlayer && orb.caster != null
				? orb.level.damageSources().indirectMagic(orb.caster, orb.caster)
				: (orb.ownerRef != null ? orb.level.damageSources().indirectMagic(orb.ownerRef, orb.ownerRef) : orb.level.damageSources().magic());
		for (LivingEntity target : orb.level.getEntitiesOfClass(LivingEntity.class, area, e -> isValidTarget(orb, e))) {
			double finalDamage = orb.damage;
			if (orb.fromPlayer && orb.caster != null && orb.runtime != null) {
				finalDamage = SpecialAttrEngine.modifyProjectileDamage(orb.caster, target, orb.runtime, finalDamage);
				SpecialAttrEngine.markSpellKillXp(orb.caster, target, orb.runtime);
			} else {
				finalDamage = ElementResistanceRegistry.modifyDamage(target, AozheElement.NATURE, finalDamage);
			}
			if (finalDamage > 0.0) {
				target.hurtServer(orb.level, source, (float) Math.min(finalDamage, Float.MAX_VALUE));
			}
		}
		if (orb.vfx != null && !orb.vfx.isRemoved()) {
			orb.vfx.discard();
		}
		SpellVfxEntity burst = new SpellVfxEntity(SpellVfxEntities.NATURE_ORB_VFX, orb.level);
		burst.setVfxStyle(1);
		burst.setPos(at.x, at.y, at.z);
		orb.level.addFreshEntity(burst);
		orb.level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.75F, 1.45F);
		orb.level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.55F, 1.35F);
	}

	/** 法球被保护罩挡住：只在边界播放爆裂视觉/音效，不结算任何目标伤害。 */
	private static void playShieldBlockBurst(Orb orb, Vec3 at) {
		if (orb.vfx != null && !orb.vfx.isRemoved()) {
			orb.vfx.discard();
		}
		SpellVfxEntity burst = new SpellVfxEntity(SpellVfxEntities.NATURE_ORB_VFX, orb.level);
		burst.setVfxStyle(1);
		burst.setPos(at.x, at.y, at.z);
		orb.level.addFreshEntity(burst);
		orb.level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 0.72F);
		orb.level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.5F, 1.35F);
	}

	private static void remove(Orb orb) {
		if (orb.vfx != null && !orb.vfx.isRemoved()) {
			orb.vfx.discard();
		}
	}

	public static void clearAll() {
		for (Orb orb : ORBS) {
			remove(orb);
		}
		ORBS.clear();
	}

	public static int activeOrbCount() {
		return ORBS.size();
	}

	/** 自检/平衡展示用：一次自然爆命中某目标时抗性+对立表后的倍率。 */
	public static double elementMultiplier(LivingEntity target) {
		return NatureBurstSpell.elementMultiplier(target);
	}
}
