package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * 巨牛：中立巨型牛，生命 650、攻击 11、移动缓慢。
 * 被攻击后原地蓄力 1 秒，然后朝攻击者冲刺；冲撞命中造成攻击伤害、击退约 6 格并施加缓慢 II 5 秒。
 * 攻击冷却 5 秒（100 tick）。死亡必掉 1~5 生巨牛肉，50% 掉 1~5 皮革，0.005% 掉巨牛之剑。
 */
public class GiantBullEntity extends PathfinderMob {
	public static final double MAX_HEALTH = 650.0;
	public static final double ATTACK_DAMAGE = 11.0;
	public static final double MOVEMENT_SPEED = 0.12;
	public static final double WANDER_SPEED_MULTIPLIER = 0.85;
	public static final int ATTACK_COOLDOWN_TICKS = 100; // 5 秒
	public static final int CHARGE_WINDUP_TICKS = 20; // 原地蓄力 1 秒
	public static final int MAX_CHARGE_TICKS = 50;
	public static final double CHARGE_SPEED = 0.85;
	public static final double KNOCKBACK_BLOCKS = 6.0;
	public static final double KNOCKBACK_HORIZONTAL_SPEED = 0.9;
	public static final double KNOCKBACK_VERTICAL_SPEED = 0.42;
	public static final int SLOW_TICKS = 100; // 5 秒
	public static final int SLOW_AMPLIFIER = 1; // 缓慢 II
	public static final int RAW_BEEF_MIN = 1;
	public static final int RAW_BEEF_MAX = 5;
	public static final int LEATHER_MIN = 1;
	public static final int LEATHER_MAX = 5;
	public static final double LEATHER_DROP_CHANCE = 0.50;
	public static final double GIANT_BULL_SWORD_DROP_CHANCE = 0.00005; // 0.005%

	private int chargeWindupTicks;
	private int chargeTicks;
	private int attackCooldownTicks;
	private LivingEntity chargeTarget;
	private Vec3 chargeDirection = Vec3.ZERO;

	public GiantBullEntity(EntityType<? extends GiantBullEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
				.add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.75);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(5, new BullWanderGoal(this));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	/** 未受击/未蓄力/未冲刺时像普通动物一样缓慢四处游走；蓄力与冲刺期间自动让出移动控制。 */
	private static final class BullWanderGoal extends WaterAvoidingRandomStrollGoal {
		private final GiantBullEntity bull;

		private BullWanderGoal(GiantBullEntity bull) {
			super(bull, WANDER_SPEED_MULTIPLIER);
			this.bull = bull;
		}

		@Override
		public boolean canUse() {
			return !this.bull.isChargeBusy() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return !this.bull.isChargeBusy() && super.canContinueToUse();
		}
	}

	public boolean isChargeBusy() {
		return this.chargeWindupTicks > 0 || this.chargeTicks > 0;
	}

	public boolean hasWanderingGoal() {
		return this.goalSelector.getAvailableGoals().stream()
				.anyMatch(goal -> goal.getGoal() instanceof WaterAvoidingRandomStrollGoal);
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.HOGLIN_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return SoundEvents.HOGLIN_DEATH;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return SoundEvents.HOGLIN_AMBIENT;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (!hurt) {
			return false;
		}
		if (source.getEntity() instanceof LivingEntity attacker && attacker != this && attacker.isAlive()
				&& !(attacker instanceof Player player && (player.isCreative() || player.isSpectator()))) {
			// 蓄力/冲刺中再次受击不刷新蓄力计时，也不改锁定的目标；攻击冷却未结束时也不启动新冲撞，
			// 避免连续攻击把巨牛永久卡在“原地蓄力”或让无伤害的冲撞反复触发。
			if (!isChargeBusy() && this.attackCooldownTicks <= 0) {
				startCharge(attacker, level);
			}
		}
		return true;
	}

	private void startCharge(LivingEntity attacker, ServerLevel level) {
		this.chargeTarget = attacker;
		this.chargeWindupTicks = CHARGE_WINDUP_TICKS;
		this.chargeTicks = 0;
		this.chargeDirection = Vec3.ZERO;
		this.getNavigation().stop();
		this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.HOGLIN_ANGRY, SoundSource.HOSTILE, 1.2F, 0.72F);
	}

	private void beginCharge(ServerLevel level) {
		LivingEntity target = this.chargeTarget;
		if (target == null || !target.isAlive() || target.level() != level) {
			this.chargeTarget = null;
			return;
		}
		Vec3 to = new Vec3(target.getX() - this.getX(), 0.0, target.getZ() - this.getZ());
		if (to.lengthSqr() < 1.0E-4) {
			return;
		}
		this.chargeDirection = to.normalize();
		this.chargeTicks = MAX_CHARGE_TICKS;
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.25F, 0.8F);
	}

	@Override
	public void aiStep() {
		if (this.level() instanceof ServerLevel serverLevel) {
			if (this.attackCooldownTicks > 0) {
				this.attackCooldownTicks--;
			}
			if (this.chargeWindupTicks > 0) {
				this.chargeWindupTicks--;
				this.getNavigation().stop();
				this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
				if (this.chargeTarget != null && this.chargeTarget.isAlive()) {
					this.getLookControl().setLookAt(this.chargeTarget, 30.0F, 30.0F);
				}
				if (this.chargeWindupTicks % 5 == 0) {
					serverLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getEyeY() + 0.8, this.getZ(),
							3, 0.7, 0.5, 0.7, 0.0);
				}
				if (this.chargeWindupTicks == 0) {
					beginCharge(serverLevel);
				}
			} else if (this.chargeTicks > 0) {
				LivingEntity target = this.chargeTarget;
				if (target == null || !target.isAlive() || target.level() != serverLevel) {
					this.chargeTicks = 0;
					this.chargeTarget = null;
				} else {
					/// 冲刺途中向目标缓慢修正朝向
					Vec3 to = new Vec3(target.getX() - this.getX(), 0.0, target.getZ() - this.getZ());
					if (to.lengthSqr() > 0.04) {
						this.chargeDirection = to.normalize();
					}
					this.setDeltaMovement(this.chargeDirection.x * CHARGE_SPEED, this.getDeltaMovement().y,
							this.chargeDirection.z * CHARGE_SPEED);
					this.setYRot((float) Math.toDegrees(Math.atan2(-this.chargeDirection.x, this.chargeDirection.z)));
					this.getLookControl().setLookAt(target, 30.0F, 30.0F);
					this.chargeTicks--;
					if (this.canChargeHit(target)) {
						this.performChargeHit(target, serverLevel);
						this.chargeTicks = 0;
						this.chargeTarget = null;
						this.setDeltaMovement(this.chargeDirection.x * 0.15, this.getDeltaMovement().y, this.chargeDirection.z * 0.15);
					} else if (this.chargeTicks <= 0) {
						this.chargeTarget = null;
					}
				}
			}
		}
		super.aiStep();
	}

	private boolean canChargeHit(LivingEntity target) {
		if (!target.isAlive()) {
			return false;
		}
		double reach = this.getBbWidth() * 0.5 + target.getBbWidth() * 0.5 + 1.0;
		double dx = target.getX() - this.getX();
		double dz = target.getZ() - this.getZ();
		return dx * dx + dz * dz <= reach * reach && Math.abs(target.getY() - this.getY()) <= 2.5;
	}

	private void performChargeHit(LivingEntity target, ServerLevel level) {
		if (this.attackCooldownTicks > 0) {
			return;
		}
		if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
			return;
		}
		double damage = this.getAttributeValue(Attributes.ATTACK_DAMAGE);
		DamageSource hitSource = level.damageSources().mobAttack(this);
		// 冲撞命中时目标可能刚受击处于无敌帧：临时清空再结算一次，保证冲撞本身有伤害。
		int savedInvulnerable = target.getInvulnerableTime();
		int savedDamageCooldown = target.damageCooldownTime;
		target.setInvulnerableTime(0);
		target.damageCooldownTime = 0;
		boolean hurt = target.hurtServer(level, hitSource, (float) damage);
		if (!hurt) {
			target.setInvulnerableTime(savedInvulnerable);
			target.damageCooldownTime = savedDamageCooldown;
			// 和平难度下 Player.hurtServer 会把 scalesWithDifficulty 的 mobAttack 伤害归零并直接返回 false，
			// 巨牛仍按面板攻击力结算：改用同样带巨牛攻击者归属、但不被和平难度清零的间接魔法伤害类型重试。
			if (target instanceof Player && level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
				DamageSource peacefulSource = level.damageSources().indirectMagic(this, this);
				target.setInvulnerableTime(0);
				target.damageCooldownTime = 0;
				hurt = target.hurtServer(level, peacefulSource, (float) damage);
				if (hurt) {
					hitSource = peacefulSource;
				} else {
					target.setInvulnerableTime(savedInvulnerable);
					target.damageCooldownTime = savedDamageCooldown;
				}
			}
		}
		this.attackCooldownTicks = ATTACK_COOLDOWN_TICKS;
		Vec3 push = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
		if (push.lengthSqr() < 1.0E-4) {
			push = this.chargeDirection;
		}
		if (push.lengthSqr() < 1.0E-4) {
			push = new Vec3(0.0, 0.0, 1.0);
		} else {
			push = push.normalize();
		}
		// 即使伤害被保护罩/护甲等拦截，冲撞的击退与缓慢也照常生效。
		target.knockback(KNOCKBACK_HORIZONTAL_SPEED, push.x, push.z, hitSource, (float) damage);
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, SLOW_AMPLIFIER));
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.1F, 0.65F);
	}

	public int getChargeWindupTicksForTest() {
		return this.chargeWindupTicks;
	}

	public int getAttackCooldownTicksForTest() {
		return this.attackCooldownTicks;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean hitByPlayer) {
		super.dropCustomDeathLoot(level, source, hitByPlayer);
		RandomSource random = level.getRandom();
		int rawCount = RAW_BEEF_MIN + random.nextInt(RAW_BEEF_MAX - RAW_BEEF_MIN + 1);
		this.spawnAtLocation(level, new ItemStack(AozheItems.RAW_GIANT_BEEF, rawCount));
		if (random.nextDouble() < LEATHER_DROP_CHANCE) {
			int leatherCount = LEATHER_MIN + random.nextInt(LEATHER_MAX - LEATHER_MIN + 1);
			this.spawnAtLocation(level, new ItemStack(Items.LEATHER, leatherCount));
		}
		if (random.nextDouble() < GIANT_BULL_SWORD_DROP_CHANCE) {
			ItemStack sword = new ItemStack(AozheItems.GIANT_BULL_SWORD);
			com.zeroday.aozhe.melee.MeleeWeaponSystem.initializeDropWeapon(level, this, sword, random);
			this.spawnAtLocation(level, sword);
		}
	}

	public static boolean checkSpawnRules(EntityType<GiantBullEntity> type, ServerLevelAccessor level,
			net.minecraft.world.entity.EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		return level.getBlockState(pos.below()).isSolidRender();
	}
}
