package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.item.QualityGlint;
import com.zeroday.aozhe.client.GlintTierHolder;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
	@Inject(method = "updateForLiving", at = @At("RETURN"))
	private void aozhe$tierForLiving(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, LivingEntity entity, CallbackInfo ci) {
		((GlintTierHolder) state).aozhe$setGlintTier(QualityGlint.tierOf(stack));
	}

	@Inject(method = "updateForNonLiving", at = @At("RETURN"))
	private void aozhe$tierForNonLiving(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, Entity entity, CallbackInfo ci) {
		((GlintTierHolder) state).aozhe$setGlintTier(QualityGlint.tierOf(stack));
	}

	@Inject(method = "updateForTopItem", at = @At("RETURN"))
	private void aozhe$tierForTopItem(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, Level level, ItemOwner owner, int seed, CallbackInfo ci) {
		((GlintTierHolder) state).aozhe$setGlintTier(QualityGlint.tierOf(stack));
	}
}
