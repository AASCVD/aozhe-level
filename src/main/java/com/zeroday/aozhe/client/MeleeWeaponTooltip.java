package com.zeroday.aozhe.client;

import com.zeroday.aozhe.melee.MeleeWeaponData;
import com.zeroday.aozhe.melee.MeleeWeaponSystem;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** 近战武器面板：等级、品质、品质加成、元素攻击、元素祝福。特殊词条由独立侧栏 MeleeAffixPanel 显示。 */
public final class MeleeWeaponTooltip {
	private MeleeWeaponTooltip() {
	}

	public static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, tooltipType, lines) -> {
			// 品质光泽：兼容旧存档物品，悬浮时立即补写原版 ENCHANTMENT_GLINT_OVERRIDE（近战武器与法杖通用）
			com.zeroday.aozhe.item.QualityGlint.refresh(stack);
			if (!MeleeWeaponSystem.isMeleeWeapon(stack)) {
				return;
			}
			// 旧存档武器在客户端首次悬浮时立即刷新面板属性（使用原版 BASE_ATTACK_DAMAGE_ID，显示绿色总攻击力）
			if (MeleeWeaponSystem.isInitialized(stack) && !MeleeWeaponSystem.hasAppliedAttributes(stack)) {
				MeleeWeaponSystem.applyAttributes(stack);
			}
			MeleeWeaponData data = MeleeWeaponData.get(stack);
			lines.add(Component.translatable("tooltip.aozhe.melee.level", data.level,
					String.format(java.util.Locale.ROOT, "%.1f", data.levelAttackBonus())).withStyle(ChatFormatting.AQUA));
			lines.add(Component.translatable("tooltip.aozhe.melee.requirement", data.level).withStyle(ChatFormatting.RED));
			lines.add(Component.translatable("tooltip.aozhe.melee.quality",
					Component.translatable(data.quality.translationKey()).withStyle(qualityColor(data))).withStyle(ChatFormatting.GRAY));
			if (data.quality.attackPercent > 0 || data.quality.flatAttack > 0) {
				lines.add(Component.translatable("tooltip.aozhe.melee.quality_bonus", (int) Math.round(data.quality.attackPercent * 100.0),
						(int) Math.round(data.quality.flatAttack)).withStyle(ChatFormatting.DARK_GRAY));
			}
			if (data.allElements) {
				lines.add(Component.translatable("tooltip.aozhe.melee.element_all").withStyle(ChatFormatting.AQUA));
			} else if (!data.weaponElement.isEmpty()) {
				lines.add(Component.translatable("tooltip.aozhe.melee.element",
						Component.translatable("element.aozhe." + data.weaponElement)).withStyle(ChatFormatting.AQUA));
			}
			if (data.blessingPercent > 0 && !data.blessingElement.isEmpty()) {
				lines.add(Component.translatable("tooltip.aozhe.melee.blessing", data.blessingPercent,
						Component.translatable("element.aozhe." + data.blessingElement)).withStyle(ChatFormatting.GOLD));
			}
			com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(stack).forEach((id, value) -> {
				com.zeroday.aozhe.api.CustomSpecialAttribute attr = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(id);
				if (attr != null) {
					lines.add(Component.literal("◆ ").withStyle(ChatFormatting.GOLD).append(attr.displayName(id, value)));
				}
			});
		});
	}

	private static ChatFormatting qualityColor(MeleeWeaponData data) {
		return switch (data.quality) {
			case COMMON -> ChatFormatting.WHITE;
			case UNCOMMON -> ChatFormatting.GREEN;
			case SUPERIOR -> ChatFormatting.AQUA;
			case RARE -> ChatFormatting.BLUE;
			case EPIC -> ChatFormatting.DARK_PURPLE;
			case LEGENDARY -> ChatFormatting.GOLD;
			case MYTHIC -> ChatFormatting.RED;
			case RELIC -> ChatFormatting.DARK_RED;
		};
	}
}
