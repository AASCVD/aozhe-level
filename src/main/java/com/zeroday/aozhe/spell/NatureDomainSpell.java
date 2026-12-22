package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

/**
 * 传说·自然领域（LEGENDARY，可升级，怪物携带0，仅宝箱额外掉落）：
 * 吟唱60秒(1200t)、消耗50%最大法力、冷却24分钟(28800t)。
 * 吟唱时以施法者为中心出现半径60格缓慢旋转法阵；法阵内敌人每秒-2%生命/法力并缓慢III；中断时法阵缓慢消散。
 * 吟唱结束自动释放：天空出现半径100格巨大法阵，1秒后法阵内敌人每秒受到-20%最大生命自然元素攻击、-20%移速、-5%法力、-2%攻击力，持续3分钟。
 * 伤害上限无限。
 */
public final class NatureDomainSpell implements Spell {
	public static final Identifier ID = AozheMod.id("nature_domain");
	public static final double CHANT_TICKS = 1200.0;
	public static final double COOLDOWN_TICKS = 28800.0;
	public static final double MANA_PERCENT = 50.0;
	public static final double CHANT_RADIUS = 60.0;
	public static final double DOMAIN_RADIUS = 100.0;
	public static final int DOMAIN_DELAY_TICKS = 20;
	public static final int DOMAIN_DURATION_TICKS = 3600;
	public static final double CHANT_HEALTH_DRAIN_PERCENT = 2.0;
	public static final double CHANT_MANA_DRAIN_PERCENT = 2.0;
	public static final double DOMAIN_HEALTH_ATTACK_PERCENT = 20.0;
	public static final double DOMAIN_MANA_DRAIN_PERCENT = 5.0;
	public static final double DOMAIN_SLOW_PERCENT = 20.0;
	public static final double DOMAIN_ATTACK_REDUCTION_PERCENT = 2.0;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 0.0;
	}

	@Override
	public double manaCostPercentOfMax() {
		return MANA_PERCENT;
	}

	@Override
	public double baseChantTicks() {
		return CHANT_TICKS;
	}

	@Override
	public double baseCooldownTicks() {
		return COOLDOWN_TICKS;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.LEGENDARY;
	}

	@Override
	public boolean canBeMobCarried() {
		return false;
	}

	@Override
	public void execute(SpellCastContext context) {
		// G 界面/API 完成吟唱后的入口：直接展开天空领域
		NatureDomainManager.startDomainFromContext(context);
	}
}
