package com.zeroday.aozhe.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 测试假人：木桩人形靶，100,000 生命、不移动不反击；攻击者每 5t 在动作栏看到本次伤害/累计伤害/剩余生命。
 * 空手右键重置满血并清空累计伤害。用于一次性检验测试剑全部元素、200词条与击杀类效果。
 */
public class TestDummyEntity extends PathfinderMob {
	public static final double MAX_HEALTH = 100_000.0;
	private final Map<UUID, Float> pendingDamage = new HashMap<>();
	private final Map<UUID, Float> totalDamage = new HashMap<>();
	private int damageRecordDepth = 0;

	public TestDummyEntity(EntityType<? extends TestDummyEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ATTACK_DAMAGE, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.ARMOR, 0.0);
	}

	@Override
	protected void registerGoals() {
		// 假人不注册任何AI目标：原地站立、不反击、不游走
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		float before = this.getHealth();
		this.damageRecordDepth++;
		boolean hurt;
		try {
			hurt = super.hurtServer(level, source, amount);
		} finally {
			this.damageRecordDepth--;
		}
		// 记录实际生命减少量（已包含近战武器等级/品质/元素/词条追加伤害，且只在最外层调用记账，避免嵌套 hurtServer 重复累计）
		float actual = before - this.getHealth();
		if (this.damageRecordDepth == 0 && hurt && actual > 0.0F && source.getEntity() instanceof ServerPlayer attacker) {
			UUID id = attacker.getUUID();
			this.pendingDamage.merge(id, actual, Float::sum);
			this.totalDamage.merge(id, actual, Float::sum);
		}
		return hurt;
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide() && this.tickCount % 5 == 0 && !this.pendingDamage.isEmpty()) {
			for (UUID id : new java.util.ArrayList<>(this.pendingDamage.keySet())) {
				float recent = this.pendingDamage.remove(id);
				ServerPlayer player = this.level() instanceof ServerLevel serverLevel
						? serverLevel.getServer().getPlayerList().getPlayer(id) : null;
				if (player != null && recent > 0.0F) {
					player.sendSystemMessage(Component.translatable("message.aozhe.testdummy.damage",
							String.format(java.util.Locale.ROOT, "%.2f", recent),
							String.format(java.util.Locale.ROOT, "%.2f", this.getHealth()),
							String.format(java.util.Locale.ROOT, "%.2f", this.getMaxHealth()),
							String.format(java.util.Locale.ROOT, "%.2f", this.totalDamage.getOrDefault(id, 0.0F))), true);
				}
			}
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
			this.setHealth(this.getMaxHealth());
			this.pendingDamage.clear();
			this.totalDamage.clear();
			this.deathTime = 0;
			serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.testdummy.reset", this.getMaxHealth()), true);
			if (this.level() instanceof ServerLevel level) {
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, this.getX(), this.getY() + 1.6, this.getZ(),
						6, 0.35, 0.35, 0.35, 0.02);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.SUCCESS;
	}

	public static boolean isProtectedByGuild(TestDummyEntity dummy) {
		return false;
	}

	public Vec3 eyeTarget() {
		return new Vec3(this.getX(), this.getY() + 1.5, this.getZ());
	}
}
