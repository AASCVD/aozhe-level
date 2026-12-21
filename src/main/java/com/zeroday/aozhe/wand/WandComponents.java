package com.zeroday.aozhe.wand;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** 法杖 ItemStack 组件注册。 */
public final class WandComponents {
	public static final DataComponentType<WandData> WAND_DATA = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			AozheMod.id("wand_data"),
			DataComponentType.<WandData>builder()
					.persistent(WandData.CODEC)
					.networkSynchronized(WandData.STREAM_CODEC)
					.build());

	private WandComponents() {
	}

	public static void init() {
	}

	public static WandData get(ItemStack stack) {
		return stack.get(WAND_DATA);
	}

	public static WandData getOrDefault(ItemStack stack) {
		WandData data = stack.get(WAND_DATA);
		if (stack.getItem() instanceof WandItem wand && wand.kind() == com.zeroday.aozhe.registry.AozheWands.ICE_WAND_KIND) {
			if (data == null) {
				data = WandData.defaultData();
			}
			if (data.special(WandSpecialAttr.ICE_ICE_ICE) <= 0.0) {
				java.util.List<WandSpecialAttr> attrs = new java.util.ArrayList<>(data.specialAttrs());
				attrs.add(0, new WandSpecialAttr(WandSpecialAttr.ICE_ICE_ICE, WandSpecialAttr.defaultValue(WandSpecialAttr.ICE_ICE_ICE)));
				data = new WandData(data.quality(), data.level(), data.hasSpellPower(), data.spellPowerBase(),
						data.hasManaCostReduction(), data.manaCostReductionBase(), attrs, data.installedSpells());
			}
			return data;
		}
		if (stack.getItem() instanceof WandItem wand && wand.kind() == com.zeroday.aozhe.registry.AozheWands.NATURE_WAND_KIND) {
			if (data == null) {
				data = WandData.defaultData();
			}
			if (data.special(WandSpecialAttr.NATURE_BLESSING) <= 0.0) {
				java.util.List<WandSpecialAttr> attrs = new java.util.ArrayList<>(data.specialAttrs());
				attrs.add(0, new WandSpecialAttr(WandSpecialAttr.NATURE_BLESSING, WandSpecialAttr.NATURE_BLESSING_BASE));
				data = new WandData(data.quality(), data.level(), data.hasSpellPower(), data.spellPowerBase(),
						data.hasManaCostReduction(), data.manaCostReductionBase(), attrs, data.installedSpells());
			}
			return data;
		}
		return data == null ? WandData.defaultData() : data;
	}

	public static void set(ItemStack stack, WandData data) {
		stack.set(WAND_DATA, data);
		com.zeroday.aozhe.item.QualityGlint.refresh(stack);
	}
}
