package com.zeroday.aozhe.item;

import com.zeroday.aozhe.entity.AozheBottleEntities;
import com.zeroday.aozhe.entity.AozheBottleEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 仿原版附魔之瓶的可投掷药瓶：mana=true 为法力瓶（释放法力粒子球），否则为奥者经验瓶（释放法力经验球）。 */
public class AozheBottleItem extends Item implements ProjectileItem {
	private final boolean mana;

	public AozheBottleItem(Properties properties, boolean mana) {
		super(properties);
		this.mana = mana;
	}

	private EntityType<AozheBottleEntity> bottleEntityType() {
		return mana ? AozheBottleEntities.MANA_BOTTLE : AozheBottleEntities.EXP_BOTTLE;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_BOTTLE_THROW,
				SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
		if (level instanceof ServerLevel serverLevel) {
			EntityType<AozheBottleEntity> type = bottleEntityType();
			Projectile.spawnProjectileFromRotation(
					(projectileLevel, owner, projectileStack) -> new AozheBottleEntity(type, projectileLevel, owner, projectileStack),
					serverLevel, stack, player, -20.0F, 0.7F, 1.0F);
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
		return new AozheBottleEntity(bottleEntityType(), level, position.x(), position.y(), position.z(), stack);
	}

	@Override
	public DispenseConfig createDispenseConfig() {
		return DispenseConfig.builder()
				.uncertainty(DispenseConfig.DEFAULT.uncertainty() * 0.5F)
				.power(DispenseConfig.DEFAULT.power() * 1.25F)
				.build();
	}
}
