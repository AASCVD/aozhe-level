package com.zeroday.aozhe.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * 其他模组自定义特殊属性回调。通过 {@link AozheWeaponApi#registerSpecialAttribute} 注册，
 * 再用 {@link AozheWeaponApi#addSpecialAttribute(ItemStack, Identifier, double)} 附着在任意武器/盔甲上。
 * 每个回调都带 double value（附着时写入的数值），异常由运行时隔离。
 */
public interface CustomSpecialAttribute {
	/** 玩家装备该物品时每20 tick触发一次。 */
	default void onEquippedTick(ServerPlayer player, ItemStack stack, double value) {
	}

	/** 玩家受到可被护甲减免的伤害时调用，返回修改后的伤害。 */
	default float modifyIncomingDamage(ServerPlayer player, ItemStack stack, double value, DamageSource source, float amount) {
		return amount;
	}

	/** 主手使用该武器造成近战伤害时调用，返回修改后的伤害。 */
	default float modifyOutgoingDamage(ServerPlayer player, ItemStack stack, double value, LivingEntity target,
			DamageSource source, float amount) {
		return amount;
	}

	/** 主手法杖施放法术计算伤害时调用，返回修改后的法术伤害。 */
	default double modifySpellDamage(ServerPlayer player, ItemStack stack, double value, Identifier spellId, double amount) {
		return amount;
	}

	/** 物品工具提示显示文本（默认读取语言键 aozhe_custom.<namespace>.<path>，参数为 value）。 */
	default Component displayName(Identifier id, double value) {
		return Component.translatable("aozhe_custom." + id.getNamespace() + "." + id.getPath(), value);
	}
}
