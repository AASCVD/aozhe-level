package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheWands;
import com.zeroday.aozhe.spell.NatureOrbManager;
import com.zeroday.aozhe.wand.WandRoller;
import com.zeroday.aozhe.wand.WandService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 自然精灵：中立绿色立体球型生物，生命 60。不会主动攻击；被攻击后释放一枚追踪绿色小球，
 * 命中或到达终点爆炸（基础 6 点自然伤害），反击冷却 2 秒（40t）。
 * 元素：默认自然；自然抗性 90%、冰 -30%、火 -80%、地狱 -80%（见 ElementResistanceRegistry）。
 * 掉落（独立判定）：自然核心 0.5%；自然法杖 0.005%；绿芒套装随机一件 0.005%；自然之剑 0.005%。
 */
public class NatureSpiritEntity extends PathfinderMob {
	public static final double MAX_HEALTH = 60.0;
	public static final double ORB_DAMAGE = NatureOrbManager.SPIRIT_ORB_DAMAGE;
	public static final double NATURE_CORE_DROP_CHANCE = 0.005;
	public static final double NATURE_WAND_DROP_CHANCE = 0.00005;
	public static final double GREEN_RADIANCE_DROP_CHANCE = 0.00005;
	public static final double NATURE_SWORD_DROP_CHANCE = 0.00005;
	private long lastOrbGameTime = -1000L;

	public NatureSpiritEntity(EntityType<? extends NatureSpiritEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.22)
				.add(Attributes.FOLLOW_RANGE, 16.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.20);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.65));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (!hurt) {
			return false;
		}
		if (source.getEntity() instanceof LivingEntity attacker && attacker != this && attacker.isAlive()
				&& !(attacker instanceof Player player && (player.isCreative() || player.isSpectator()))) {
			long now = level.getGameTime();
			if (now - lastOrbGameTime >= NatureOrbManager.SPIRIT_ATTACK_COOLDOWN_TICKS) {
				lastOrbGameTime = now;
				NatureOrbManager.spawnSpiritOrb(level, this, attacker, ORB_DAMAGE, NatureOrbManager.SPIRIT_ORB_RADIUS);
			}
		}
		return true;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean hitByPlayer) {
		super.dropCustomDeathLoot(level, source, hitByPlayer);
		RandomSource random = level.getRandom();
		// 自然核心：0.5%
		if (random.nextDouble() < NATURE_CORE_DROP_CHANCE) {
			spawnAtLocation(level, new ItemStack(AozheItems.NATURE_CORE));
		}
		// 自然法杖：0.005%（任意品质，自带自然祝福）
		if (random.nextDouble() < NATURE_WAND_DROP_CHANCE) {
			ItemStack wand = WandService.createNatureWand(WandRoller.randomQuality(random), 1, random);
			spawnAtLocation(level, wand);
		}
		// 绿芒套装随机一件：0.005%
		if (random.nextDouble() < GREEN_RADIANCE_DROP_CHANCE) {
			Item[] pieces = {AozheItems.GREEN_RADIANCE_HELMET, AozheItems.GREEN_RADIANCE_CHESTPLATE,
					AozheItems.GREEN_RADIANCE_LEGGINGS, AozheItems.GREEN_RADIANCE_BOOTS};
			spawnAtLocation(level, new ItemStack(pieces[random.nextInt(pieces.length)]));
		}
		// 自然之剑：0.005%
		if (random.nextDouble() < NATURE_SWORD_DROP_CHANCE) {
			ItemStack sword = new ItemStack(AozheItems.NATURE_SWORD);
			com.zeroday.aozhe.melee.MeleeWeaponSystem.initializeDropWeapon(level, this, sword, random);
			spawnAtLocation(level, sword);
		}
	}

	public static boolean checkSpawnRules(EntityType<NatureSpiritEntity> type, net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.entity.EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		return level.getBlockState(pos.below()).isSolidRender();
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return net.minecraft.sounds.SoundEvents.ALLAY_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return net.minecraft.sounds.SoundEvents.ALLAY_DEATH;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return net.minecraft.sounds.SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
	}
}
