package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 所有近战武器（原版剑/斧/锤/三叉戟 + 巨牛之剑 + 自然之剑）的统一伤害修正。 */
@Mixin(LivingEntity.class)
public abstract class MeleeWeaponDamageMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float aozhe$modifyMeleeWeaponDamage(float amount, ServerLevel level, DamageSource source) {
		if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player
				|| !source.is(net.minecraft.tags.DamageTypeTags.IS_PLAYER_ATTACK)) {
			return amount;
		}
		LivingEntity self = (LivingEntity) (Object) this;
		return MeleeWeaponSystem.modifyOutgoingDamage(player, self, amount, source);
	}
}
