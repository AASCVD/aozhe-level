package com.zeroday.aozhe.mixin.client;

import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取/写回原版经验球合并计数，保证吸收次数与原版一致。 */
@Mixin(ExperienceOrb.class)
public interface ExperienceOrbAccessor {
	@Accessor("count")
	int getOrbCount();

	@Accessor("count")
	void setOrbCount(int count);
}
