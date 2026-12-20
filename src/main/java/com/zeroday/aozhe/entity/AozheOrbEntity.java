package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozhePlayerData;
import com.zeroday.aozhe.mixin.client.ExperienceOrbAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 直接继承原版 {@link ExperienceOrb}，复用原版经验球的物理、吸附、合并、存档与消失逻辑。
 * 仅重写拾取行为：MANA_ORB 恢复玩家法力，EXP_ORB 增加奥者经验；不再给原版经验值。
 */
public class AozheOrbEntity extends ExperienceOrb {
	private int pickupDelay = 5;

	public AozheOrbEntity(EntityType<? extends AozheOrbEntity> type, Level level) {
		super(type, level);
	}

	public void setOrbValue(int value) {
		this.entityData.set(DATA_VALUE, Math.max(1, Math.min(32767, value)));
	}

	public int getOrbValue() {
		return this.entityData.get(DATA_VALUE);
	}

	public boolean isManaOrb() {
		return this.getType() == AozheOrbEntities.MANA_ORB;
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide() && this.pickupDelay > 0) {
			this.pickupDelay--;
		}
	}

	@Override
	public void playerTouch(Player player) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (this.pickupDelay > 0 || serverPlayer.isSpectator() || !serverPlayer.isAlive()) {
			return;
		}
		if (player.takeXpDelay != 0) {
			return;
		}
		if (isManaOrb()) {
			AozhePlayerData data = AozheLevelService.data(serverPlayer);
			if (data.mana >= AozheLevelService.maxMana(data)) {
				return;
			}
		}
		player.takeXpDelay = 2;
		player.take(this, 1);
		int value = getOrbValue();
		if (value > 0) {
			if (isManaOrb()) {
				AozheLevelService.addMana(serverPlayer, value);
			} else {
				AozheLevelService.addExp(serverPlayer, value);
			}
		}
		this.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
				SoundEvents.EXPERIENCE_ORB_PICKUP, serverPlayer.getSoundSource(), 0.25F,
				0.7F + this.level().getRandom().nextFloat() * 0.4F);
		ExperienceOrbAccessor accessor = (ExperienceOrbAccessor) (Object) this;
		int remaining = accessor.getOrbCount() - 1;
		accessor.setOrbCount(remaining);
		if (remaining <= 0) {
			discard();
		}
	}
}
