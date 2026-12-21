package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.AozheMobLeveling;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandSpecialAttr;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 23 条法杖特殊属性引擎：施法前法力折扣报价、施法时结算（元素轮转/怒吼/血契/连携/经验咏唱/稳定施法/蓄力怒吼/冷却与投射物/治疗/持续加成），
 * 以及投射物命中后的元素印记、回响、击退、回蓝、击杀回魔/返还/经验加成。状态按玩家保存在内存中，退出即清。
 */
public final class SpecialAttrEngine {
	private static final Identifier SLOW_ID = AozheMod.id("special_attr_slow");
	private static final Identifier FALL_ID = AozheMod.id("special_attr_fall");
	private static final Map<UUID, PlayerState> STATES = new HashMap<>();
	private static final Map<UUID, Mark> MARKS = new HashMap<>();
	private static final Map<UUID, Double> SPELL_KILL_XP_BONUS = new HashMap<>();

	private SpecialAttrEngine() {
	}

	private static final class PlayerState {
		private final List<String> rotation = new ArrayList<>();
		private String lastElement;
		private String focusElement;
		private int focusCount;
		private Identifier lastSpellId;
		private long lastSpellTick = -100000L;
		private long stationaryTicks;
		private double lastX;
		private double lastY;
		private double lastZ;
		private boolean hasLastPos;
		private final Map<UUID, Long> lastHitTargets = new HashMap<>();
		private final Map<String, Long> cooldowns = new HashMap<>();
		private long rageUntil;
		private double rageDamageBonus;
		private double nextAreaBonus = 1.0;
		private long slowUntil;
		private double slowAmount;
		private boolean slowApplied;
		private long fallGuardUntil;
		private boolean fallApplied;
	}

	private record Mark(String element, long expireTick) {
	}

	private static PlayerState state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), key -> new PlayerState());
	}

	private static long now(ServerPlayer player) {
		return player.level().getServer().getTickCount();
	}

	private static boolean ready(PlayerState state, String id, long now) {
		return now >= state.cooldowns.getOrDefault(id, Long.MIN_VALUE);
	}

	private static void startCooldown(PlayerState state, String id, long now, long duration) {
		state.cooldowns.put(id, now + duration);
	}

	public static void onPlayerLeave(UUID playerId) {
		STATES.remove(playerId);
	}

	public static String elementOf(Identifier spellId) {
		com.zeroday.aozhe.api.AozheElement element = com.zeroday.aozhe.element.ElementRegistry.getSpellElement(spellId);
		return element != null ? element.id().toString() : spellId.getPath();
	}

	public static boolean isHealSpell(Identifier spellId) {
		return RejuvenationSpell.ID.equals(spellId);
	}

	public static boolean isProjectileSpell(Identifier spellId) {
		return BladeSpell.ID.equals(spellId) || ShockArrowSpell.ID.equals(spellId) || NatureBurstSpell.ID.equals(spellId);
	}

	/** 施法前法力折扣报价（轻耗符文 -3%、省魔微光 -5% 且冷却就绪时）。不修改冷却状态。 */
	public static double manaCostFactor(ServerPlayer player, WandData data) {
		PlayerState state = state(player);
		long now = now(player);
		double factor = 1.0;
		double light = data.special(WandSpecialAttr.LIGHT_RUNE);
		if (light > 0.0) {
			factor *= 1.0 - Math.max(0.0, Math.min(50.0, light)) / 100.0;
		}
		double save = data.special(WandSpecialAttr.SAVE_GLIMMER);
		if (save > 0.0 && ready(state, WandSpecialAttr.SAVE_GLIMMER, now)) {
			factor *= 1.0 - Math.max(0.0, Math.min(50.0, save)) / 100.0;
		}
		// 扩展词条：法力节省族，仅取最高阶并受族上限约束
		double extMana = extendedValue(data, WandSpecialAttr.FAM_MANA);
		factor *= 1.0 - extMana / 100.0;
		return Math.max(0.0, factor);
	}

	/** 扩展词条族当前生效值：同类多阶只取最高阶数值，并钳制到该族上限。 */
	public static double extendedValue(WandData data, String family) {
		if (data == null) {
			return 0.0;
		}
		double best = 0.0;
		String prefix = WandSpecialAttr.EXT_PREFIX + family + "_";
		for (WandSpecialAttr attr : data.specialAttrs()) {
			if (attr != null && attr.id() != null && attr.id().startsWith(prefix)) {
				double v = WandSpecialAttr.defaultValue(attr.id());
				if (v > best) {
					best = v;
				}
			}
		}
		return Math.min(best, WandSpecialAttr.extendedFamilyCap(family));
	}

	private static double extendedValue(Set<String> attrs, String family, double cap) {
		double best = 0.0;
		String prefix = WandSpecialAttr.EXT_PREFIX + family + "_";
		for (String id : attrs) {
			if (id != null && id.startsWith(prefix)) {
				double v = WandSpecialAttr.defaultValue(id);
				if (v > best) {
					best = v;
				}
			}
		}
		return Math.min(best, cap);
	}

	/** 施法提交时结算全部施法触发类特殊属性并返回本次施法运行时数据。 */
	public static CastRuntime prepareCast(ServerPlayer player, Spell spell, WandData data, int heldTicks, boolean slotBonus) {
		PlayerState state = state(player);
		long now = now(player);
		Set<String> attrs = new HashSet<>();
		for (WandSpecialAttr attr : data.specialAttrs()) {
			attrs.add(attr.id());
		}
		Identifier spellId = spell.id();
		String element = elementOf(spellId);
		LearnedSpell learnedSpell = AozheLevelService.getLearnedSpell(player, spellId.toString());
		int effectiveLevel = AozheLevelService.effectiveSpellLevel(player, learnedSpell);
		double combinedPower = learnedSpell != null
				? learnedSpell.withLevel(effectiveLevel).combinedPowerWithWand(data.level())
				: 1.0;
		double damageSpellMultiplier = combinedPower;
		double healSpellMultiplier = combinedPower;
		boolean heal = isHealSpell(spellId);
		boolean projectile = isProjectileSpell(spellId);
		double damage = 1.0;
		double healing = 1.0;
		double duration = 1.0;
		double area = state.nextAreaBonus;
		state.nextAreaBonus = 1.0;
		double projectileSpeed = 1.0;
		double iceFlatBonus = 0.0;
		double cooldown = 1.0;
		boolean reactionProc = false;
		boolean xpChantProc = false;
		boolean hadRageAtStart = now < state.rageUntil;
		// 扩展177条：按族取最高阶，单族有上限
		double extDmg = extendedValue(attrs, WandSpecialAttr.FAM_DMG, WandSpecialAttr.EXT_CAPS[0]);
		double extHeal = extendedValue(attrs, WandSpecialAttr.FAM_HEAL, WandSpecialAttr.EXT_CAPS[1]);
		double extDuration = extendedValue(attrs, WandSpecialAttr.FAM_DURATION, WandSpecialAttr.EXT_CAPS[2]);
		double extArea = extendedValue(attrs, WandSpecialAttr.FAM_AREA, WandSpecialAttr.EXT_CAPS[3]);
		double extCd = extendedValue(attrs, WandSpecialAttr.FAM_CD, WandSpecialAttr.EXT_CAPS[4]);
		double extSwift = extendedValue(attrs, WandSpecialAttr.FAM_SWIFT, WandSpecialAttr.EXT_CAPS[7]);
		double extLowHp = extendedValue(attrs, WandSpecialAttr.FAM_LOWHP, WandSpecialAttr.EXT_CAPS[8]);
		double extHighHp = extendedValue(attrs, WandSpecialAttr.FAM_HIGHP, WandSpecialAttr.EXT_CAPS[9]);
		double extLowMana = extendedValue(attrs, WandSpecialAttr.FAM_LOWMANA, WandSpecialAttr.EXT_CAPS[11]);

		if (attrs.contains(WandSpecialAttr.SAVE_GLIMMER) && ready(state, WandSpecialAttr.SAVE_GLIMMER, now)) {
			startCooldown(state, WandSpecialAttr.SAVE_GLIMMER, now, 40);
		}

		// 元素轮转·怒吼：连续 3 种不同元素进入 4 秒怒吼（+15%），第 4 个不同元素触发元素反应（额外 +25%，内置冷却 6 秒）
		if (attrs.contains(WandSpecialAttr.ELEMENT_ROTATION)) {
			if (state.rotation.contains(element)) {
				state.rotation.clear();
				state.rotation.add(element);
			} else {
				state.rotation.add(element);
				if (state.rotation.size() >= 3) {
					state.rageUntil = Math.max(state.rageUntil, now + 80);
					state.rageDamageBonus = Math.max(state.rageDamageBonus, 0.15);
					state.rotation.clear();
				}
			}
			if (hadRageAtStart && (state.lastElement == null || !state.lastElement.equals(element))
					&& ready(state, "element_reaction", now)) {
				damage *= 1.25;
				reactionProc = true;
				startCooldown(state, "element_reaction", now, 120);
			}
		}

		// 蓄力怒吼：蓄力达到 1.5 秒（30 tick）释放进入 3 秒怒吼（+20% 伤害、下一法术范围 +20%、移速 -10%）；提前释放进入 8 秒冷却
		boolean chargedRoarTriggered = false;
		if (attrs.contains(WandSpecialAttr.CHARGED_ROAR) && ready(state, WandSpecialAttr.CHARGED_ROAR, now)) {
			if (heldTicks >= 30) {
				state.rageUntil = Math.max(state.rageUntil, now + 60);
				state.rageDamageBonus = Math.max(state.rageDamageBonus, 0.20);
				state.nextAreaBonus = Math.max(state.nextAreaBonus, 1.20);
				applySlow(player, state, now + 60, -0.10);
				chargedRoarTriggered = true;
			} else {
				startCooldown(state, WandSpecialAttr.CHARGED_ROAR, now, 160);
			}
		}

		if (hadRageAtStart) {
			damage *= 1.0 + state.rageDamageBonus;
		}
		if (chargedRoarTriggered) {
			damage *= 1.20;
		}

		// 怒吼 / 血契咏唱：生命低于 30% 时法伤 +20%；血契每次施法额外消耗 2% 最大生命，击杀返还
		boolean lowHealth = player.getMaxHealth() > 0.0F && player.getHealth() / player.getMaxHealth() < 0.30F;
		if (lowHealth && attrs.contains(WandSpecialAttr.ROAR)) {
			damage *= 1.20;
		}
		boolean bloodActive = false;
		float bloodCost = 0.0F;
		if (lowHealth && attrs.contains(WandSpecialAttr.BLOOD_PACT)) {
			damage *= 1.20;
			bloodActive = true;
			bloodCost = (float) (player.getMaxHealth() * 0.02);
			player.setHealth(Math.max(1.0F, player.getHealth() - bloodCost));
		}

		// 微光聚焦：连续 3 次同一元素，第 3 次伤害 +5%，随后重置
		if (attrs.contains(WandSpecialAttr.GLIMMER_FOCUS)) {
			if (element.equals(state.focusElement)) {
				state.focusCount++;
			} else {
				state.focusElement = element;
				state.focusCount = 1;
			}
			if (state.focusCount >= 3) {
				damage *= 1.05;
				state.focusCount = 0;
				state.focusElement = null;
			}
		}

		// 短促连携：1.5 秒内连续施放 2 个不同法术，第 2 个伤害 +4%，该法术冷却 +10%
		boolean combo = false;
		if (attrs.contains(WandSpecialAttr.QUICK_COMBO) && state.lastSpellId != null
				&& !state.lastSpellId.equals(spellId) && now - state.lastSpellTick <= 30) {
			damage *= 1.04;
			combo = true;
		}
		state.lastSpellId = spellId;
		state.lastSpellTick = now;

		if (attrs.contains(WandSpecialAttr.CD_SHRINK)) {
			cooldown *= 1.0 - Math.max(0.0, Math.min(50.0, data.special(WandSpecialAttr.CD_SHRINK))) / 100.0;
		}
		if (combo) {
			cooldown *= 1.10;
		}

		// 经验咏唱：经验等级 >= 30 时消耗 3 级，伤害 +18%，5 秒冷却
		if (attrs.contains(WandSpecialAttr.XP_CHANT) && player.experienceLevel >= 30 && ready(state, WandSpecialAttr.XP_CHANT, now)) {
			damage *= 1.18;
			player.giveExperienceLevels(-3);
			startCooldown(state, WandSpecialAttr.XP_CHANT, now, 100);
			xpChantProc = true;
		}

		// 稳定施法：站立不动 1 秒（20 tick）后施法伤害 +5%，并减速 5% 1 秒
		if (attrs.contains(WandSpecialAttr.STEADY_CAST) && state.stationaryTicks >= 20) {
			damage *= 1.05;
			applySlow(player, state, now + 20, -0.05);
		}

		// 摔落微缓：施法后 2 秒内摔落伤害 -5%，受伤后失效
		if (attrs.contains(WandSpecialAttr.FALL_GUARD)) {
			state.fallGuardUntil = now + 40;
			applyFallGuard(player, state);
		}

		// 绿芒完整套装：自然力量 —— 自然元素技能效果/伤害 +10%
		boolean natureElementSpell = com.zeroday.aozhe.api.AozheElement.NATURE.id().toString().equals(element);
		if (natureElementSpell && com.zeroday.aozhe.item.GreenRadianceArmor.hasFullSet(player)) {
			double fullSetFactor = 1.0 + com.zeroday.aozhe.item.GreenRadianceArmor.FULL_SET_NATURE_POWER;
			damage *= fullSetFactor;
			healing *= fullSetFactor;
			duration *= fullSetFactor;
		}
		// 自然法杖专属词条“自然祝福”：自然元素效果/伤害 +20%（+绿芒各件加成）；火/地狱元素技能伤害 -50%
		if (attrs.contains(WandSpecialAttr.NATURE_BLESSING)) {
			double blessing = com.zeroday.aozhe.item.GreenRadianceArmor.effectiveNatureBlessing(player,
					data.special(WandSpecialAttr.NATURE_BLESSING));
			if (natureElementSpell) {
				double factor = 1.0 + Math.max(0.0, Math.min(1000.0, blessing)) / 100.0;
				damage *= factor;
				healing *= factor;
				duration *= factor;
			} else if (com.zeroday.aozhe.api.AozheElement.FIRE.id().toString().equals(element)
					|| com.zeroday.aozhe.api.AozheElement.HELL.id().toString().equals(element)) {
				damage *= WandSpecialAttr.NATURE_BLESSING_FIRE_HELL_MULTIPLIER;
			}
		}
		if (projectile && attrs.contains(WandSpecialAttr.SWIFT_PROJECTILE)) {
			projectileSpeed *= 1.0 + Math.max(0.0, Math.min(100.0, data.special(WandSpecialAttr.SWIFT_PROJECTILE))) / 100.0;
		}
		if (heal && attrs.contains(WandSpecialAttr.HEAL_INCREASE)) {
			healing *= 1.0 + Math.max(0.0, Math.min(100.0, data.special(WandSpecialAttr.HEAL_INCREASE))) / 100.0;
		}
		if (heal && attrs.contains(WandSpecialAttr.DURATION_EXTEND)) {
			duration *= 1.0 + Math.max(0.0, Math.min(100.0, data.special(WandSpecialAttr.DURATION_EXTEND))) / 100.0;
		}

		state.lastElement = element;
		// 极冰法杖专属词条“冰冰冰”：冰元素法术伤害提高 30% + 40 点
		if (com.zeroday.aozhe.api.AozheElement.ICE.id().toString().equals(element)
				&& attrs.contains(WandSpecialAttr.ICE_ICE_ICE)) {
			double pct = Math.max(0.0, Math.min(100.0, data.special(WandSpecialAttr.ICE_ICE_ICE)));
			damage *= 1.0 + pct / 100.0;
			iceFlatBonus = WandSpecialAttr.ICE_ICE_ICE_FLAT;
		}
		damage *= damageSpellMultiplier;
		healing *= healSpellMultiplier;
		// 扩展词条结算
		damage *= 1.0 + extDmg / 100.0;
		healing *= 1.0 + extHeal / 100.0;
		duration *= 1.0 + extDuration / 100.0;
		area *= 1.0 + extArea / 100.0;
		cooldown *= 1.0 - extCd / 100.0;
		if (projectile) {
			projectileSpeed *= 1.0 + extSwift / 100.0;
		}
		double extHealthRatio = player.getMaxHealth() > 0.0F ? player.getHealth() / player.getMaxHealth() : 1.0;
		if (extHealthRatio < 0.40) {
			damage *= 1.0 + extLowHp / 100.0;
		}
		if (extHealthRatio > 0.70) {
			double highFactor = 1.0 + extHighHp / 100.0;
			damage *= highFactor;
			healing *= highFactor;
			duration *= highFactor;
		}
		com.zeroday.aozhe.AozhePlayerData extPlayerData = AozheLevelService.data(player);
		double extMaxMana = AozheLevelService.maxMana(extPlayerData);
		double extManaRatio = extMaxMana > 0.0 ? extPlayerData.mana / extMaxMana : 1.0;
		if (extManaRatio < 0.20) {
			damage *= 1.0 + extLowMana / 100.0;
		}
		// 自由属性点“法术伤害”：每点 +1 固定伤害，计入 runtime.flatDamageBonus 供各法术在倍率结算后相加
		iceFlatBonus += AozheLevelService.spellDamageBonusFlat(AozheLevelService.data(player));
		// 圣光炮【透支】：法术伤害 -90%（含固定加伤）
		double overdraftFactor = com.zeroday.aozhe.spell.HolyCannonManager.damageMultiplier(player);
		if (overdraftFactor != 1.0) {
			damage *= overdraftFactor;
			iceFlatBonus *= overdraftFactor;
		}
		return new CastRuntime(spellId, element, data, attrs, damage, healing, duration, area, projectileSpeed,
				cooldown, bloodActive, bloodCost, xpChantProc, reactionProc, iceFlatBonus);
	}

	/** 服务端每 tick：更新站立状态、减速/摔落 Buff 过期、清理过期命中记录与元素印记。 */
	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			PlayerState state = state(player);
			if (!state.hasLastPos) {
				state.lastX = player.getX();
				state.lastY = player.getY();
				state.lastZ = player.getZ();
				state.hasLastPos = true;
			} else {
				double dx = player.getX() - state.lastX;
				double dy = player.getY() - state.lastY;
				double dz = player.getZ() - state.lastZ;
				if (dx * dx + dy * dy + dz * dz <= 0.0025) {
					state.stationaryTicks++;
				} else {
					state.stationaryTicks = 0;
				}
				state.lastX = player.getX();
				state.lastY = player.getY();
				state.lastZ = player.getZ();
			}
			if (now >= state.slowUntil && state.slowApplied) {
				AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
				if (speed != null) {
					speed.removeModifier(SLOW_ID);
				}
				state.slowApplied = false;
				state.slowAmount = 0.0;
			}
			if (now >= state.fallGuardUntil && state.fallApplied) {
				AttributeInstance fall = player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
				if (fall != null) {
					fall.removeModifier(FALL_ID);
				}
				state.fallApplied = false;
			}
			if (now >= state.rageUntil && state.rageDamageBonus != 0.0) {
				state.rageDamageBonus = 0.0;
			}
			if (now % 40L == 0L) {
				state.lastHitTargets.entrySet().removeIf(entry -> now - entry.getValue() > 200L);
			}
		}
		if (now % 20L == 0L) {
			MARKS.entrySet().removeIf(entry -> entry.getValue().expireTick() < now);
		}
	}

	/** 投射物命中前计算元素印记 / 低耗回响加成并更新记录。 */
	public static double modifyProjectileDamage(ServerPlayer caster, LivingEntity target, CastRuntime runtime, double damage) {
		PlayerState state = state(caster);
		long now = now(caster);
		double result = damage;
		Set<String> attrs = runtime.attrs();
		if (attrs.contains(WandSpecialAttr.ELEMENT_MARK)) {
			Mark mark = MARKS.get(target.getUUID());
			if (mark != null && mark.expireTick() >= now && mark.element().equals(runtime.element())) {
				result *= 1.03;
				MARKS.remove(target.getUUID());
			} else if (mark == null || mark.expireTick() < now || !mark.element().equals(runtime.element())) {
				MARKS.put(target.getUUID(), new Mark(runtime.element(), now + 20));
			}
		}
		if (attrs.contains(WandSpecialAttr.LOW_COST_ECHO)) {
			Long last = state.lastHitTargets.get(target.getUUID());
			if (last != null && now - last <= 60 && ready(state, WandSpecialAttr.LOW_COST_ECHO, now)) {
				result *= 1.04;
				startCooldown(state, WandSpecialAttr.LOW_COST_ECHO, now, 120);
			}
			state.lastHitTargets.put(target.getUUID(), now);
		}
		com.zeroday.aozhe.api.AozheElement element = com.zeroday.aozhe.api.AozheElement.byId(runtime.element());
		if (element != null) {
			result = com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(target, element, result);
		}
		return result;
	}

	/** 伤害结算前记录“法杖法术击杀”经验加成，供 AozheEvents 死亡结算读取。 */
	public static void markSpellKillXp(ServerPlayer caster, LivingEntity target, CastRuntime runtime) {
		if (!runtime.attrs().contains(WandSpecialAttr.XP_GAIN)) {
			return;
		}
		if (target instanceof Mob mob && AozheMobLeveling.isBoss(mob.getType())) {
			return;
		}
		double bonus = 1.0 + Math.max(0.0, Math.min(50.0, runtime.wandData().special(WandSpecialAttr.XP_GAIN))) / 100.0;
		SPELL_KILL_XP_BONUS.put(target.getUUID(), bonus);
	}

	public static double consumeSpellKillXpMultiplier(LivingEntity target) {
		Double bonus = SPELL_KILL_XP_BONUS.remove(target.getUUID());
		return bonus == null ? 1.0 : bonus;
	}

	/** 投射物命中伤害结算后：击退、命中回蓝、经验咏唱/元素反应追加特效、击杀回魔与血契返还。 */
	public static void onProjectileHitResolved(ServerPlayer caster, LivingEntity target, CastRuntime runtime, boolean killed,
			ServerLevel level, Vec3 hitPos) {
		if (!killed) {
			SPELL_KILL_XP_BONUS.remove(target.getUUID());
		}
		PlayerState state = state(caster);
		long now = now(caster);
		Set<String> attrs = runtime.attrs();
		boolean boss = target instanceof Mob mob && AozheMobLeveling.isBoss(mob.getType());

		if (attrs.contains(WandSpecialAttr.KNOCKBACK)) {
			Vec3 push = target.position().subtract(hitPos);
			if (push.lengthSqr() < 1.0E-4) {
				push = target.position().subtract(caster.position());
			}
			if (push.lengthSqr() > 1.0E-6) {
				push = push.normalize();
				double strength = 0.30 * (1.0 + Math.max(0.0, Math.min(100.0, runtime.wandData().special(WandSpecialAttr.KNOCKBACK))) / 100.0)
						* (boss ? 0.5 : 1.0);
				target.addDeltaMovement(new Vec3(push.x * strength, 0.08, push.z * strength));
			}
		}

		double maxMana = AozheLevelService.maxMana(AozheLevelService.data(caster));
		if (attrs.contains(WandSpecialAttr.MANA_TUNE) && ready(state, WandSpecialAttr.MANA_TUNE, now)) {
			double percent = Math.max(0.0, Math.min(20.0, runtime.wandData().special(WandSpecialAttr.MANA_TUNE)));
			AozheLevelService.addMana(caster, maxMana * percent / 100.0);
			startCooldown(state, WandSpecialAttr.MANA_TUNE, now, 160);
		}
		if (attrs.contains(WandSpecialAttr.HIT_MANA) && ready(state, WandSpecialAttr.HIT_MANA, now)) {
			double percent = Math.max(0.0, Math.min(20.0, runtime.wandData().special(WandSpecialAttr.HIT_MANA)));
			AozheLevelService.addMana(caster, maxMana * percent / 100.0);
			startCooldown(state, WandSpecialAttr.HIT_MANA, now, 100);
		}
		if (runtime.xpChantProc() || runtime.reactionProc()) {
			SpellVisuals.bladeHit(level, target.position().add(0.0, 0.6, 0.0));
		}
		if (killed) {
			if (attrs.contains(WandSpecialAttr.KILL_MANA) && !boss) {
				double percent = Math.max(0.0, Math.min(50.0, runtime.wandData().special(WandSpecialAttr.KILL_MANA)));
				AozheLevelService.addMana(caster, maxMana * percent / 100.0);
			}
			double extKillMana = extendedValue(runtime.wandData(), WandSpecialAttr.FAM_KILLMANA);
			if (extKillMana > 0.0) {
				AozheLevelService.addMana(caster, maxMana * extKillMana / 100.0);
			}
			if (runtime.bloodPactActive()) {
				float refund = runtime.takeBloodRefund();
				if (refund > 0.0F) {
					caster.setHealth(Math.min(caster.getMaxHealth(), caster.getHealth() + refund));
				}
			}
		}
	}

	/** 玩家受伤后清除摔落微缓解除效果（本次摔落伤害已先吃到 -5%）。 */
	public static void onPlayerDamaged(ServerPlayer player) {
		PlayerState state = STATES.get(player.getUUID());
		if (state == null || !state.fallApplied) {
			return;
		}
		AttributeInstance fall = player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
		if (fall != null) {
			fall.removeModifier(FALL_ID);
		}
		state.fallApplied = false;
		state.fallGuardUntil = 0L;
	}

	private static void applySlow(ServerPlayer player, PlayerState state, long until, double amount) {
		long now = now(player);
		if (now >= state.slowUntil || amount < state.slowAmount) {
			state.slowAmount = amount;
			state.slowUntil = until;
			AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) {
				speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				state.slowApplied = true;
			}
		} else {
			state.slowUntil = Math.max(state.slowUntil, until);
		}
	}

	private static void applyFallGuard(ServerPlayer player, PlayerState state) {
		AttributeInstance fall = player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
		if (fall != null) {
			fall.addOrUpdateTransientModifier(new AttributeModifier(FALL_ID, -0.05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			state.fallApplied = true;
		}
	}
}
