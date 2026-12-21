package com.zeroday.aozhe.client;

import com.zeroday.aozhe.armor.ArmorQualitySystem;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** 盔甲品质/等级/品质加成/词条数量 tooltip；具体词条效果由 MeleeAffixPanel 侧栏显示。 */
public final class ArmorQualityTooltip {
	private ArmorQualityTooltip() {
	}

	public static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, tooltipType, lines) -> {
			if (!ArmorQualitySystem.isArmor(stack) || !ArmorQualitySystem.isInitialized(stack)) {
				return;
			}
			ArmorQualitySystem.Data data = ArmorQualitySystem.get(stack);
			lines.add(Component.translatable("tooltip.aozhe.armor.quality",
					Component.translatable(data.quality.translationKey()).withStyle(qualityColor(data.quality))).withStyle(ChatFormatting.GRAY));
			lines.add(Component.translatable("tooltip.aozhe.armor.level", data.level,
					String.format(java.util.Locale.ROOT, "%.2f", ArmorQualitySystem.levelArmorBonus(data.level)),
					String.format(java.util.Locale.ROOT, "%.2f", ArmorQualitySystem.levelToughnessBonus(data.level))).withStyle(ChatFormatting.AQUA));
			if (data.quality.armorPercent > 0 || data.quality.toughnessFlat > 0) {
				lines.add(Component.translatable("tooltip.aozhe.armor.quality_bonus", (int) data.quality.armorPercent,
						String.format(java.util.Locale.ROOT, "%.1f", data.quality.toughnessFlat)).withStyle(ChatFormatting.DARK_GRAY));
			}
			if (data.affixes.length > 0) {
				lines.add(Component.translatable("tooltip.aozhe.armor.affix_count", data.affixes.length).withStyle(ChatFormatting.GREEN));
			}
			int maxDurability = ArmorQualitySystem.maxDurability(stack, data);
			if (maxDurability > 0) {
				int currentDurability = Math.max(0, maxDurability - stack.getDamageValue());
				lines.add(Component.translatable("tooltip.aozhe.armor.durability", currentDurability, maxDurability,
						data.quality.durabilityBonus, String.format(java.util.Locale.ROOT, "%.1f", ArmorQualitySystem.levelDurabilityPercent(data.level)))
						.withStyle(ChatFormatting.GREEN));
			}
			double dr = ArmorQualitySystem.pieceDamageReductionPercent(data.quality, data.level);
			if (dr > 0.0) {
				lines.add(Component.translatable("tooltip.aozhe.armor.dr", String.format(java.util.Locale.ROOT, "%.2f", dr)).withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttributes(stack).forEach((id, value) -> {
				com.zeroday.aozhe.api.CustomSpecialAttribute attr = com.zeroday.aozhe.api.AozheWeaponApi.getSpecialAttribute(id);
				if (attr != null) {
					lines.add(Component.literal("◆ ").withStyle(ChatFormatting.GOLD).append(attr.displayName(id, value)));
				}
			});
		});
	}

	private static ChatFormatting qualityColor(ArmorQualitySystem.ArmorQuality q) {
		return switch (q) {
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
