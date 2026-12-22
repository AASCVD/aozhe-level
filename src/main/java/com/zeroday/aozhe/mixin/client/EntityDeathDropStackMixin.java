package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.AozheEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 死亡掉落系统中 spawnAtLocation 创建 ItemEntity 前直接改写物品堆：按当前死亡生物等级初始化。 */
@Mixin(Entity.class)
public abstract class EntityDeathDropStackMixin {
	@ModifyVariable(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;",
			at = @At("HEAD"), argsOnly = true)
	private ItemStack aozhe$prepareDeathDropStack(ItemStack stack, ServerLevel level) {
		LivingEntity source = AozheEvents.currentDropSource();
		if (source != null && (Object) this == source && level != null && stack != null && !stack.isEmpty()) {
			AozheEvents.prepareMobDropStack(level, source, stack);
		}
		return stack;
	}
}
