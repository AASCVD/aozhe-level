package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.armor.ArmorQualitySystem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 高品质/高等级盔甲的额外乘算减伤：仅在原版护甲结算前缩减可被护甲减免的伤害，上限50%。 */
@Mixin(LivingEntity.class)
public abstract class ArmorIncomingReductionMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float aozhe$armorQualityDamageReduction(float amount, ServerLevel level, DamageSource source) {
		if (!((Object) this instanceof ServerPlayer player) || amount <= 0.0F
				|| source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) {
			return amount;
		}
		double dr = ArmorQualitySystem.damageReductionFraction(player);
		if (dr <= 0.0) {
			return amount;
		}
		return (float) (amount * (1.0 - dr));
	}
}
