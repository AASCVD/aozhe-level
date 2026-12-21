package com.zeroday.aozhe.api;

import com.zeroday.aozhe.spell.CastRuntime;
import com.zeroday.aozhe.spell.LearnedSpell;
import com.zeroday.aozhe.spell.SpellCastContext;
import com.zeroday.aozhe.wand.WandData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** 新法术施放上下文（对外 API）：提供施法者、法杖等级/法术强度与本次施法的各类倍率。 */
public final class AozheSpellContext {
	private final SpellCastContext internal;

	public AozheSpellContext(SpellCastContext internal) {
		this.internal = internal;
	}

	public ServerPlayer player() {
		return internal.player();
	}

	public ServerLevel level() {
		return internal.player().level();
	}

	public int wandLevel() {
		return internal.wandLevel();
	}

	/** 法杖法术强度 + 旧版特殊属性法术强度（百分比）。 */
	public double spellPowerPercent() {
		return internal.spellPowerPercent();
	}

	public double healBonus() {
		return internal.healBonus();
	}

	public double bladeBonus() {
		return internal.bladeBonus();
	}

	public WandData wandData() {
		return internal.runtime() != null ? internal.runtime().wandData() : null;
	}

	/** 玩家已学法术数据（等级与品质）；通常非空（施法前已校验学习）。 */
	public LearnedSpell learnedSpell() {
		CastRuntime runtime = internal.runtime();
		if (runtime == null) {
			return null;
		}
		return com.zeroday.aozhe.AozheLevelService.getLearnedSpell(internal.player(), runtime.spellId().toString());
	}

	/** 本次施法已结算的全部伤害倍率（技能等级/品质、怒吼、连携、经验咏唱等特殊属性）。 */
	public double damageMultiplier() {
		return internal.runtime() != null ? internal.runtime().damageMultiplier() : 1.0;
	}

	public double healingMultiplier() {
		return internal.runtime() != null ? internal.runtime().healingMultiplier() : 1.0;
	}

	public double durationMultiplier() {
		return internal.runtime() != null ? internal.runtime().durationMultiplier() : 1.0;
	}

	public double areaMultiplier() {
		return internal.runtime() != null ? internal.runtime().areaMultiplier() : 1.0;
	}

	public double projectileSpeedMultiplier() {
		return internal.runtime() != null ? internal.runtime().projectileSpeedMultiplier() : 1.0;
	}

	public double cooldownMultiplier() {
		return internal.runtime() != null ? internal.runtime().cooldownMultiplier() : 1.0;
	}

	/** 本次施法已结算的固定加伤（法术伤害自由属性点、冰冰冰等词条）。 */
	public double flatDamageBonus() {
		return internal.runtime() != null ? internal.runtime().flatDamageBonus() : 0.0;
	}

	/** 按与内置攻击法术同档估算公会护盾伤害：base × damageMultiplier() + flatDamageBonus（实际结算时单次最多 100 万）。 */
	public double estimateGuildShieldDamage(double base) {
		return Math.max(0.0, base) * damageMultiplier() + flatDamageBonus();
	}

	/**
	 * 通过标准伤害事件对目标造成一次法术伤害（indirectMagic，来源为施法者）：
	 * - 若目标是受非己方公会保护罩保护的领地内成员：Fabric ALLOW_DAMAGE 会自动扣护盾并取消对目标的伤害（返回 false）；
	 * - 若目标是公会核心且护盾 > 0：核心的 hurtServer 自动扣护盾并返回 false；破盾后才会伤到核心；
	 * - 若目标是普通生物/非保护目标：正常结算并返回 hurtServer 结果。
	 * 推荐第三方 API 法术统一用本方法或标准 target.hurtServer(level, source, amount) 结算伤害，不要直接 setHealth/kill。
	 */
	public boolean hurtTarget(LivingEntity target, double rawDamage) {
		if (target == null || !target.isAlive() || target.isRemoved() || !(rawDamage > 0.0)) {
			return false;
		}
		ServerPlayer caster = player();
		if (!(caster.level() instanceof ServerLevel level)) {
			return false;
		}
		var source = level.damageSources().indirectMagic(caster, caster);
		return target.hurtServer(level, source, (float) Math.min(Float.MAX_VALUE, rawDamage));
	}

	/** 常用伤害缩放：基础值 × 2^(法杖等级-1) × (1+法术强度/100) × damageMultiplier()。 */
	public double scaleDamageWithWand(double baseDamage) {
		double levelFactor = Math.pow(2.0, Math.max(0, internal.wandLevel() - 1));
		double flat = internal.runtime() != null ? internal.runtime().flatDamageBonus() : 0.0;
		double result = baseDamage * levelFactor * (1.0 + internal.spellPowerPercent() / 100.0) * damageMultiplier() + flat;
		return com.zeroday.aozhe.special.CustomSpecialAttributeRuntime.modifySpell(player(), player().getMainHandItem(),
				spellId(), result);
	}

	/** 常用治疗缩放：基础值 × healingMultiplier()。 */
	public double scaleHealing(double baseHealing) {
		return baseHealing * healingMultiplier();
	}

	public Identifier spellId() {
		return internal.runtime() != null ? internal.runtime().spellId() : null;
	}
}
