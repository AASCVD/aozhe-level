package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.List;

/**
 * 落冰（优秀品质，可升级，无限等级）：在目标头顶生成下落冰柱，砸地范围伤害。
 * 基础伤害 = 30 点固定 + 目标最大生命 2%；可升级，上限 = 1500 亿固定 + 40% 最大生命。
 * 每次施放：60% 下落 1 次、30% 下落 2 次、10% 下落 3 次（多次依次间隔 8 tick）。
 * 作为极冰法杖专属法术由冰魔使用；玩家可学习/装配（技能书固定优秀品质）。
 */
public final class FallingIceSpell implements Spell {
	public static final Identifier ID = AozheMod.id("falling_ice");
	public static final double BASE_FLAT_DAMAGE = 30.0;
	public static final double BASE_PERCENT_DAMAGE = 0.02;
	public static final double FLAT_CAP = 150_000_000_000.0;
	public static final double PERCENT_CAP = 0.40;
	public static final double TWO_HITS_CHANCE = 0.30;
	public static final double THREE_HITS_CHANCE = 0.10;
	public static final int HIT_INTERVAL_TICKS = 8;

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 100.0;
	}

	@Override
	public double baseChantTicks() {
		return 50.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 600.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.UNCOMMON;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		LivingEntity target = findTarget(player);
		if (target == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.falling_ice.no_target"), true);
			return;
		}
		CastRuntime runtime = context.runtime();
		double damageMultiplier = runtime != null ? runtime.damageMultiplier() : 1.0;
		double flat = Math.min(FLAT_CAP, BASE_FLAT_DAMAGE * damageMultiplier + (runtime != null ? runtime.flatDamageBonus() : 0.0));
		double percent = Math.min(PERCENT_CAP, BASE_PERCENT_DAMAGE * damageMultiplier);
		int hits = rollHits(player.getRandom());
		ServerLevel level = player.level();
		for (int i = 0; i < hits; i++) {
			FallingIceManager.schedule(level, player, target, true, flat, percent, runtime, (long) i * HIT_INTERVAL_TICKS);
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.falling_ice.cast",
				hits, WandServiceFmt.fmt(flat), WandServiceFmt.fmt(percent * 100.0)));
	}

	public static LivingEntity findTarget(ServerPlayer player) {
		List<LivingEntity> candidates = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(20.0),
				entity -> SpellTargeting.isAutoTargetCandidate(player, entity));
		// 1) 准星明确瞄准的生物优先（无论是否 Enemy，含自然精灵/模组中立生物），便于主动选择目标
		LivingEntity aimed = pickAimedTarget(player, candidates);
		if (aimed != null) {
			return aimed;
		}
		// 2) 否则自动索敌：Enemy 优先，其次其他 Mob（含中立/模组生物），同级取最近
		return pickTarget(player, candidates);
	}

	/** 准星锥形（约 20°）内、20 格内且无遮挡的最近候选；无则返回 null。 */
	public static LivingEntity pickAimedTarget(LivingEntity viewer, java.util.Collection<LivingEntity> candidates) {
		if (viewer == null || candidates == null) {
			return null;
		}
		net.minecraft.world.phys.Vec3 eye = viewer.getEyePosition();
		net.minecraft.world.phys.Vec3 look = viewer.getViewVector(1.0F);
		if (look.lengthSqr() < 1.0E-9) {
			return null;
		}
		look = look.normalize();
		LivingEntity best = null;
		double bestDot = Math.cos(Math.toRadians(20.0));
		for (LivingEntity candidate : candidates) {
			if (candidate == viewer || !candidate.isAlive() || candidate.isRemoved() || candidate.isSpectator()) {
				continue;
			}
			net.minecraft.world.phys.Vec3 to = candidate.getBoundingBox().getCenter().subtract(eye);
			double distance = to.length();
			if (distance < 0.4 || distance > 20.0 || to.lengthSqr() < 1.0E-9) {
				continue;
			}
			double dot = to.normalize().dot(look);
			if (dot < bestDot) {
				continue;
			}
			if (!viewer.hasLineOfSight(candidate)) {
				continue;
			}
			bestDot = dot;
			best = candidate;
		}
		return best;
	}

	/** 从候选列表选落冰目标：排除施法者/创造旁观/盔甲架/村民；敌对 Enemy 优先，其次包括自然精灵在内的所有中立/模组 Mob；同优先级取最近。 */
	public static LivingEntity pickTarget(LivingEntity caster, java.util.Collection<LivingEntity> candidates) {
		if (caster == null || candidates == null) {
			return null;
		}
		return candidates.stream()
				.filter(entity -> SpellTargeting.isAutoTargetCandidate(caster.getUUID(), entity))
				.min(Comparator.comparingInt((LivingEntity entity) -> SpellTargeting.autoTargetPriority(entity))
						.thenComparingDouble(entity -> entity.distanceToSqr(caster)))
				.orElse(null);
	}

	/** 60% 一次、30% 两次、10% 三次（互斥抽签）。 */
	public static int rollHits(RandomSource random) {
		double roll = random.nextDouble();
		if (roll < THREE_HITS_CHANCE) {
			return 3;
		}
		if (roll < THREE_HITS_CHANCE + TWO_HITS_CHANCE) {
			return 2;
		}
		return 1;
	}

	/** 冰魔使用极冰法杖释放专属落冰：目标为冰魔当前仇恨目标。 */
	public static boolean castFromIceDemon(LivingEntity demon, LivingEntity target, ItemStack wandStack) {
		if (!(demon.level() instanceof ServerLevel level) || target == null || !target.isAlive()) {
			return false;
		}
		WandData wandData = WandComponents.get(wandStack);
		int wandLevel = wandData != null ? wandData.level() : 1;
		int qualityTier = wandData != null ? wandData.quality() : 0;
		int mobLevel = 1;
		if (demon instanceof net.minecraft.world.entity.Mob mob) {
			Integer stored = com.zeroday.aozhe.AozheAttachments.mobLevel(mob);
			if (stored != null) {
				mobLevel = Math.max(1, stored);
			}
		}
		double factor = (1.0 + 0.02 * (mobLevel - 1)) * (1.0 + 0.05 * Math.max(0, wandLevel - 1) + 0.02 * qualityTier);
		double flat = Math.min(FLAT_CAP, BASE_FLAT_DAMAGE * factor);
		double percent = Math.min(PERCENT_CAP, BASE_PERCENT_DAMAGE * factor);
		int hits = rollHits(level.getRandom());
		for (int i = 0; i < hits; i++) {
			FallingIceManager.schedule(level, demon, target, false, flat, percent, null, (long) i * HIT_INTERVAL_TICKS);
		}
		return true;
	}
}
