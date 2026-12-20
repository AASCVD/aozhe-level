package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 仿原版附魔之瓶投掷物：命中后碎裂，释放若干法力粒子球或法力经验球。 */
public class AozheBottleEntity extends ThrowableItemProjectile {
	public AozheBottleEntity(EntityType<? extends AozheBottleEntity> type, Level level) {
		super(type, level);
	}

	public AozheBottleEntity(EntityType<? extends AozheBottleEntity> type, Level level, LivingEntity owner, ItemStack stack) {
		super(type, owner, level, stack);
	}

	public AozheBottleEntity(EntityType<? extends AozheBottleEntity> type, Level level, double x, double y, double z, ItemStack stack) {
		super(type, x, y, z, level, stack);
	}

	private boolean isManaBottle() {
		return getType() == AozheBottleEntities.MANA_BOTTLE;
	}

	@Override
	protected Item getDefaultItem() {
		return isManaBottle() ? AozheItems.MANA_BOTTLE : AozheItems.EXP_BOTTLE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.07;
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!(this.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		BlockPos pos = blockPosition();
		serverLevel.levelEvent(2002, pos, -13083194);
		if (!isSilent()) {
			serverLevel.levelEvent(1053, pos, 0);
		}
		int count = 4 + this.random.nextInt(4);
		boolean mana = isManaBottle();
		Vec3 center = result.getLocation();
		Vec3 direction = result instanceof BlockHitResult blockHit
				? blockHit.getDirection().getUnitVec3()
				: getDeltaMovement().scale(-1.0);
		Vec3 base = center.add(direction.scale(0.25));
		for (int i = 0; i < count; i++) {
			int value = mana ? 8 + this.random.nextInt(5) : 12 + this.random.nextInt(9);
			AozheOrbEntity orb = mana
					? AozheOrbEntities.spawnMana(serverLevel, base, value)
					: AozheOrbEntities.spawnExp(serverLevel, base, value);
			orb.setDeltaMovement(
					direction.x * 0.08 + (this.random.nextDouble() - 0.5) * 0.22,
					Math.max(0.10, direction.y * 0.08) + this.random.nextDouble() * 0.16,
					direction.z * 0.08 + (this.random.nextDouble() - 0.5) * 0.22);
		}
		discard();
	}
}
