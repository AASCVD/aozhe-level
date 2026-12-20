package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.wand.WandData;
import net.minecraft.resources.Identifier;

import java.util.Set;

/** 一次施法结算出的特殊属性运行时数据（法杖、法术元素、伤害/治疗/持续/范围/投射物速度/冷却倍率与一次性触发标记）。 */
public final class CastRuntime {
	private final Identifier spellId;
	private final String element;
	private final WandData wandData;
	private final Set<String> attrs;
	private final double damageMultiplier;
	private final double healingMultiplier;
	private final double durationMultiplier;
	private final double areaMultiplier;
	private final double projectileSpeedMultiplier;
	private final double cooldownMultiplier;
	private final boolean bloodPactActive;
	private final float bloodPactCost;
	private final boolean xpChantProc;
	private final boolean reactionProc;
	private final double flatDamageBonus;
	private boolean bloodRefunded;

	public CastRuntime(Identifier spellId, String element, WandData wandData, Set<String> attrs,
			double damageMultiplier, double healingMultiplier, double durationMultiplier, double areaMultiplier,
			double projectileSpeedMultiplier, double cooldownMultiplier, boolean bloodPactActive, float bloodPactCost,
			boolean xpChantProc, boolean reactionProc, double flatDamageBonus) {
		this.spellId = spellId;
		this.element = element;
		this.wandData = wandData;
		this.attrs = attrs;
		this.damageMultiplier = damageMultiplier;
		this.healingMultiplier = healingMultiplier;
		this.durationMultiplier = durationMultiplier;
		this.areaMultiplier = areaMultiplier;
		this.projectileSpeedMultiplier = projectileSpeedMultiplier;
		this.cooldownMultiplier = cooldownMultiplier;
		this.bloodPactActive = bloodPactActive;
		this.bloodPactCost = bloodPactCost;
		this.xpChantProc = xpChantProc;
		this.reactionProc = reactionProc;
		this.flatDamageBonus = Math.max(0.0, flatDamageBonus);
	}

	public Identifier spellId() {
		return spellId;
	}

	public String element() {
		return element;
	}

	public WandData wandData() {
		return wandData;
	}

	public Set<String> attrs() {
		return attrs;
	}

	public double damageMultiplier() {
		return damageMultiplier;
	}

	public double healingMultiplier() {
		return healingMultiplier;
	}

	public double durationMultiplier() {
		return durationMultiplier;
	}

	public double areaMultiplier() {
		return areaMultiplier;
	}

	public double projectileSpeedMultiplier() {
		return projectileSpeedMultiplier;
	}

	public double cooldownMultiplier() {
		return cooldownMultiplier;
	}

	public boolean bloodPactActive() {
		return bloodPactActive;
	}

	public float bloodPactCost() {
		return bloodPactCost;
	}

	public boolean xpChantProc() {
		return xpChantProc;
	}

	public boolean reactionProc() {
		return reactionProc;
	}

	/** 冰冰冰等词条提供的固定加伤（在倍率乘区后直接相加）。 */
	public double flatDamageBonus() {
		return flatDamageBonus;
	}

	/** 法术伤害统一结算：baseDamage 为已含法术基础值的伤害，乘运行时倍率后加固定加伤。 */
	public double applyDamage(double baseDamage) {
		return baseDamage * damageMultiplier + flatDamageBonus;
	}

	/** 击杀返还血契本次消耗，只返还一次。 */
	public float takeBloodRefund() {
		if (bloodRefunded || !bloodPactActive) {
			return 0.0F;
		}
		bloodRefunded = true;
		return bloodPactCost;
	}
}
