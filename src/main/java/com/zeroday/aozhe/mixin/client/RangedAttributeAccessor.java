package com.zeroday.aozhe.mixin.client;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 提升原版属性上限（MAX_HEALTH 默认 1024）以支持高等级怪物血量。 */
@Mixin(RangedAttribute.class)
public interface RangedAttributeAccessor {
	@Mutable
	@Accessor("maxValue")
	void aozhe$setMaxValue(double value);
}
