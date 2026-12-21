package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.spell.FallingIceSpell;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

/**
 * 冰魔：只生成在寒冷地形；自带水/自然/火/地狱元素抗性（由 ElementResistanceRegistry 按实体类型生效）。
 * 手持极冰法杖，追踪 20 格内玩家并用专属法术“落冰”攻击；死亡 0.005% 概率掉落极冰法杖（任意品质，自带冰冰冰词条）。
 */
public class IceDemonEntity extends PathfinderMob implements Enemy {
	public static final double ICE_WAND_DROP_CHANCE = 0.00005;
	private static final EntityDataAccessor<Integer> DATA_CAST_ANIM = SynchedEntityData.defineId(IceDemonEntity.class, EntityDataSerializers.INT);
	/** 每次施放落冰后的固定冷却：5 秒（100 tick），期间远离敌人。 */
	private static final int ATTACK_COOLDOWN_TICKS = 100;
	private int castCooldown;
	private int retreatRecalc;

	public IceDemonEntity(EntityType<? extends IceDemonEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 100.0)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.35);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CAST_ANIM, 0);
	}

	public int castAnimTicks() {
		return this.entityData.get(DATA_CAST_ANIM);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData spawnData) {
		SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, spawnData);
		ensureIceWand(level.getRandom());
		return result;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		ensureIceWand(serverLevel.getRandom());
		int anim = castAnimTicks();
		if (anim > 0) {
			entityData.set(DATA_CAST_ANIM, anim - 1);
		}
		if (castCooldown > 0) {
			castCooldown--;
		}
		net.minecraft.world.entity.LivingEntity target = getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			net.minecraft.world.entity.LivingEntity hurtBy = getLastHurtByMob();
			if (hurtBy != null && hurtBy.isAlive() && hurtBy != this
					&& !(hurtBy instanceof Player hurtPlayer && hurtPlayer.isSpectator())) {
				target = hurtBy;
			} else {
				Player nearest = serverLevel.getNearestPlayer(this, 20.0);
				if (nearest != null && !nearest.isSpectator() && !nearest.isCreative()) {
					target = nearest;
				} else {
					target = null;
				}
			}
			setTarget(target);
		}
		if (target == null || !target.isAlive()) {
			return;
		}
		getLookControl().setLookAt(target, 30.0F, 30.0F);
		double distSq = distanceToSqr(target);
		if (castCooldown > 0) {
			// 攻击后的 5 秒冷却期间：不靠近敌人，改为向远离敌人的方向后撤
			if (retreatRecalc <= 0) {
				retreatRecalc = 10;
				double dx = getX() - target.getX();
				double dz = getZ() - target.getZ();
				double len = Math.sqrt(dx * dx + dz * dz);
				if (len < 0.01) {
					double angle = getRandom().nextDouble() * Math.PI * 2.0;
					dx = Math.cos(angle);
					dz = Math.sin(angle);
				} else {
					dx /= len;
					dz /= len;
				}
				double fleeingX = getX() + dx * 12.0;
				double fleeingZ = getZ() + dz * 12.0;
				getNavigation().moveTo(fleeingX, getY(), fleeingZ, 1.15);
			} else {
				retreatRecalc--;
			}
		} else if (distSq > 36.0 && distSq <= 400.0) {
			retreatRecalc = 0;
			getNavigation().moveTo(target, 0.85);
		} else {
			retreatRecalc = 0;
			getNavigation().stop();
		}
		if (castCooldown <= 0 && distSq <= 400.0 && hasLineOfSight(target)) {
			ItemStack wand = getMainHandItem();
			if (wand.getItem() instanceof WandItem && FallingIceSpell.castFromIceDemon(this, target, wand)) {
				castCooldown = ATTACK_COOLDOWN_TICKS;
				retreatRecalc = 0;
				entityData.set(DATA_CAST_ANIM, 14);
				// 施法动作光效与音效（无手持法杖模型）
				com.zeroday.aozhe.spell.SpellVisuals.frostArmorTrigger(serverLevel, position().add(0.0, 2.05, 0.0));
				serverLevel.playSound(null, getX(), getY() + 1.6, getZ(), net.minecraft.sounds.SoundEvents.EVOKER_CAST_SPELL,
						net.minecraft.sounds.SoundSource.HOSTILE, 0.75F, 0.8F);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) {
			net.minecraft.world.entity.Entity attacker = source.getEntity();
			if (attacker instanceof net.minecraft.world.entity.LivingEntity living && living != this && living.isAlive()
					&& !(living instanceof Player player && player.isSpectator())) {
				// 受到任何生物攻击都立刻反击（含玩家、铁傀儡、狼、其他怪物等）
				setTarget(living);
				setLastHurtByMob(living);
			}
		}
		return hurt;
	}

	/** 确保冰魔手持极冰法杖（任意品质，自带冰冰冰词条与落冰槽位）。 */
	public void ensureIceWand(RandomSource random) {
		if (getMainHandItem().getItem() instanceof WandItem) {
			return;
		}
		Integer stored = AozheAttachments.mobLevel(this);
		int level = stored != null ? Math.max(1, stored) : 1;
		ItemStack wand = WandService.createIceWand(com.zeroday.aozhe.wand.WandRoller.randomQuality(random), level, random);
		setItemSlot(EquipmentSlot.MAINHAND, wand);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean hitByPlayer) {
		super.dropCustomDeathLoot(level, source, hitByPlayer);
		// 极冰核心：90% 概率掉落
		if (level.getRandom().nextDouble() < 0.90) {
			spawnAtLocation(level, new ItemStack(com.zeroday.aozhe.registry.AozheItems.EXTREME_ICE_CORE));
		}
		if (level.getRandom().nextDouble() < ICE_WAND_DROP_CHANCE) {
			Integer stored = AozheAttachments.mobLevel(this);
			int wandLevel = stored != null ? Math.max(1, stored) : 1;
			ItemStack wand = WandService.createIceWand(com.zeroday.aozhe.wand.WandRoller.randomQuality(level.getRandom()),
					wandLevel, level.getRandom());
			spawnAtLocation(level, wand);
		}
	}

	public static boolean checkSpawnRules(EntityType<IceDemonEntity> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (!level.getBlockState(pos.below()).isSolidRender()) {
			return false;
		}
		if (level.getRawBrightness(pos, 0) > 7 && reason == EntitySpawnReason.NATURAL) {
			return false;
		}
		return true;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return net.minecraft.sounds.SoundEvents.WITHER_SKELETON_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return net.minecraft.sounds.SoundEvents.WITHER_SKELETON_DEATH;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return net.minecraft.sounds.SoundEvents.WITHER_SKELETON_AMBIENT;
	}
}
