package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 优秀·圣光福照（不可升级）：吟唱 2 秒，法力 160，冷却 20 分钟；
 * 吟唱完毕在施法位置释放治疗球，存在 10 秒，范围 10 格，每秒为范围内自己与公会队友恢复 5% 最大生命；仅宝箱掉落。
 */
public final class HolyBlessingSpell implements Spell {
	public static final Identifier ID = AozheMod.id("holy_blessing");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 160.0;
	}

	@Override
	public double baseChantTicks() {
		return 40.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 24000.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.UNCOMMON;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		HolyBlessingManager.cast(context.player());
	}
}
