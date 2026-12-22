package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.element.ElementResistanceRegistry;
import com.zeroday.aozhe.guild.GuildManager;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 自然元素攻击法术（传说以下，共8种）：
 * 普通·藤刺系（quick，4副效果）；
 * 稀有·寄生/孢子/花语系（trick，4副效果，吸取生命+缠绕中毒机制）。
 * 传说（ultra）暂不设计。
 */
public final class NatureAttackSpells {
	private static final List<NatureAttackSpell> ALL = new ArrayList<>();
	private static final java.util.Map<Identifier, NatureAttackSpell> BY_ID = new java.util.LinkedHashMap<>();

	static {
		// 普通·藤刺系（quick）
		add(Variant.THORN_LONG, "nature_thorn_long", "普通", 38.0, 8.0, 2.0, 140.0,
				WandQuality.COMMON, 36.0, 0.0, true, 0,
				1.5, 80, 1, 1);
		add(Variant.THORN_SHORT, "nature_thorn_short", "普通", 50.0, 8.0, 2.0, 120.0,
				WandQuality.COMMON, 12.0, 0.0, false, 1,
				2.0, 100, 1, 2);
		add(Variant.THORN_LONG_AOE, "nature_thorn_long_aoe", "普通", 36.0, 8.0, 2.0, 160.0,
				WandQuality.COMMON, 32.0, 6.0, true, 2,
				1.5, 80, 1, 1);
		add(Variant.THORN_SHORT_AOE, "nature_thorn_short_aoe", "普通", 40.0, 8.0, 2.0, 140.0,
				WandQuality.COMMON, 14.0, 5.0, true, 3,
				2.0, 100, 1, 2);
		// 稀有·寄生/孢子/花语系（trick）
		add(Variant.PARASITE_LONG, "nature_parasite_long", "稀有", 80.0, 22.0, 5.0, 400.0,
				WandQuality.RARE, 40.0, 0.0, false, 4,
				4.0, 160, 2, 1);
		add(Variant.PARASITE_SHORT, "nature_parasite_short", "稀有", 105.0, 22.0, 5.0, 360.0,
				WandQuality.RARE, 12.0, 0.0, false, 5,
				3.0, 160, 3, 2);
		add(Variant.SPORE_LONG_AOE, "nature_spore_long_aoe", "稀有", 70.0, 22.0, 5.0, 480.0,
				WandQuality.RARE, 34.0, 8.0, true, 6,
				6.0, 160, 2, 1);
		add(Variant.BLOOM_SHORT_AOE, "nature_bloom_short_aoe", "稀有", 75.0, 20.0, 5.0, 440.0,
				WandQuality.RARE, 14.0, 6.0, true, 7,
				5.0, 160, 2, 2);
	}

	private NatureAttackSpells() {
	}

	public static List<NatureAttackSpell> all() {
		return Collections.unmodifiableList(ALL);
	}

	public static NatureAttackSpell byId(Identifier id) {
		return id == null ? null : BY_ID.get(id);
	}

	public static void registerAll() {
		for (NatureAttackSpell spell : ALL) {
			SpellRegistry.register(spell);
		}
	}

	private static void add(Variant variant, String path, String qualityZh, double damage, double chantTicks,
			double manaPercent, double cooldownTicks, WandQuality quality, double range, double radius, boolean pierce,
			int iconIndex, double slowSeconds, int slowTicks, int slowAmp, int poisonAmp) {
		NatureAttackSpell spell = new NatureAttackSpell(variant, path, damage, chantTicks, manaPercent,
				cooldownTicks, quality, range, radius, pierce, iconIndex, slowSeconds, slowTicks, slowAmp, poisonAmp);
		ALL.add(spell);
		BY_ID.put(spell.id(), spell);
	}

	public enum Variant {
		THORN_LONG, THORN_SHORT, THORN_LONG_AOE, THORN_SHORT_AOE,
		PARASITE_LONG, PARASITE_SHORT, SPORE_LONG_AOE, BLOOM_SHORT_AOE
	}

	public static final class NatureAttackSpell implements Spell {
		private final Variant variant;
		private final Identifier id;
		private final double baseDamage;
		private final double chantTicks;
		private final double manaPercent;
		private final double cooldownTicks;
		private final WandQuality quality;
		private final double range;
		private final double radius;
		private final boolean pierce;
		private final int iconIndex;
		private final double slowSeconds;
		private final int slowTicks;
		private final int slowAmp;
		private final int poisonAmp;
		private final String path;

		NatureAttackSpell(Variant variant, String path, double baseDamage, double chantTicks, double manaPercent,
				double cooldownTicks, WandQuality quality, double range, double radius, boolean pierce, int iconIndex,
				double slowSeconds, int slowTicks, int slowAmp, int poisonAmp) {
			this.variant = variant;
			this.path = path;
			this.id = Identifier.fromNamespaceAndPath(AozheMod.MOD_ID, path);
			this.baseDamage = baseDamage;
			this.chantTicks = chantTicks;
			this.manaPercent = manaPercent;
			this.cooldownTicks = cooldownTicks;
			this.quality = quality;
			this.range = range;
			this.radius = radius;
			this.pierce = pierce;
			this.iconIndex = iconIndex;
			this.slowSeconds = slowSeconds;
			this.slowTicks = slowTicks;
			this.slowAmp = slowAmp;
			this.poisonAmp = poisonAmp;
		}

		public Variant variant() {
			return variant;
		}

		public String path() {
			return path;
		}

		public int iconIndex() {
			return iconIndex;
		}

		public double range() {
			return range;
		}

		public double radius() {
			return radius;
		}

		public double slowSeconds() {
			return slowSeconds;
		}

		@Override
		public Identifier id() {
			return id;
		}

		@Override
		public double baseManaCost() {
			return 0.0;
		}

		@Override
		public double manaCostPercentOfMax() {
			return manaPercent;
		}

		@Override
		public double baseChantTicks() {
			return chantTicks;
		}

		@Override
		public double baseCooldownTicks() {
			return cooldownTicks;
		}

		@Override
		public WandQuality maxQuality() {
			return quality;
		}

		@Override
		public void execute(SpellCastContext context) {
			cast(context, this);
		}
	}

	private static void cast(SpellCastContext context, NatureAttackSpell spell) {
		ServerPlayer caster = context.player();
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		CastRuntime runtime = context.runtime();
		double runtimeMult = runtime != null ? runtime.damageMultiplier() : 1.0;
		double flat = runtime != null ? runtime.flatDamageBonus() : 0.0;
		double damage = spell.baseDamage * (1.0 + context.spellPowerPercent() / 100.0) * runtimeMult + flat;
		double typeBonus = spell.quality == WandQuality.EPIC ? 1.35 : (spell.quality == WandQuality.RARE ? 1.10 : 1.0);
		damage *= typeBonus;

		Vec3 start = caster.getEyePosition();
		Vec3 dir = caster.getViewVector(1.0F).normalize();
		Vec3 end = start.add(dir.scale(spell.range));
		BlockHitResult blockHit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		double maxDist = blockHit.getType() == HitResult.Type.MISS ? spell.range : blockHit.getLocation().distanceTo(start);
		List<LivingEntity> lineHits = findEntitiesOnRay(level, caster, start, dir, maxDist);
		LivingEntity primary = lineHits.isEmpty() ? null : lineHits.get(0);
		Vec3 impact = primary != null ? primary.getBoundingBox().getCenter()
				: (blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getLocation());
		double impactDist = impact.distanceTo(start);

		GuildManager.ShieldBlock shield = GuildManager.interceptProjectile(level, caster.getUUID(), caster, start,
				start.add(dir.scale(impactDist)), damage);
		if (shield != null) {
			spawnNatureVfx(level, spell.iconIndex(), start, shield.point(), spell.radius, false);
			level.playSound(null, shield.point().x, shield.point().y, shield.point().z, SoundEvents.SHIELD_BLOCK,
					SoundSource.PLAYERS, 1.0F, 0.7F);
			return;
		}
		spawnNatureVfx(level, spell.iconIndex(), start, impact, spell.radius, true);
		drawNatureTrail(level, start, impact, spell.quality);

		DamageSource source = level.damageSources().indirectMagic(caster, caster);
		List<LivingEntity> hitTargets = new ArrayList<>();
		if (primary != null) {
			hitTargets.add(primary);
		}
		if (spell.pierce) {
			for (LivingEntity e : lineHits) {
				if (!hitTargets.contains(e)) {
					hitTargets.add(e);
				}
			}
		}
		if (spell.radius > 0.0) {
			double effectiveRadius = spell.radius;
			AABB area = new AABB(impact.x - effectiveRadius, impact.y - effectiveRadius, impact.z - effectiveRadius,
					impact.x + effectiveRadius, impact.y + effectiveRadius, impact.z + effectiveRadius);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> isValidTarget(caster, e))) {
				if (!hitTargets.contains(target) && target.distanceToSqr(impact) <= effectiveRadius * effectiveRadius) {
					hitTargets.add(target);
				}
			}
		}
		double totalDealt = 0.0;
		for (LivingEntity target : hitTargets) {
			double finalDamage = ElementResistanceRegistry.modifyDamage(target, AozheElement.NATURE, damage);
			if (runtime != null) {
				finalDamage = SpecialAttrEngine.modifyProjectileDamage(caster, target, runtime, finalDamage);
				SpecialAttrEngine.markSpellKillXp(caster, target, runtime);
			}
			if (finalDamage > 0.0) {
				target.hurtServer(level, source, (float) Math.min(finalDamage, Float.MAX_VALUE));
				totalDealt += finalDamage;
			}
			applyNatureEffects(caster, target, spell, damage, source);
		}
		applyNatureReward(caster, spell, hitTargets.size(), totalDealt);
		playNatureImpact(level, impact, spell.quality, spell.radius);
	}

	private static void applyNatureEffects(ServerPlayer caster, LivingEntity target, NatureAttackSpell spell,
			double damage, DamageSource source) {
		switch (spell.variant) {
			case THORN_LONG -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0, true, true));
			case THORN_SHORT -> {
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, true, true));
				Vec3 push = target.position().subtract(caster.position());
				if (push.lengthSqr() > 1.0E-6) {
					target.push(push.normalize().x * 0.28, 0.10, push.normalize().z * 0.28);
				}
			}
			case THORN_LONG_AOE -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0, true, true));
			case THORN_SHORT_AOE -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, true, true));
			case PARASITE_LONG -> {
				target.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 1, true, true));
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2, true, true));
			}
			case PARASITE_SHORT -> {
				target.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 2, true, true));
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 4, true, true));
				Vec3 push = target.position().subtract(caster.position());
				if (push.lengthSqr() > 1.0E-6) {
					target.push(push.normalize().x * 0.45, 0.15, push.normalize().z * 0.45);
				}
			}
			case SPORE_LONG_AOE -> {
				target.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 1, true, true));
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 0, true, true));
			}
			case BLOOM_SHORT_AOE -> {
				target.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 0, true, true));
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2, true, true));
			}
		}
	}

	private static void applyNatureReward(ServerPlayer caster, NatureAttackSpell spell, int hits, double totalDealt) {
		float maxHp = caster.getMaxHealth();
		switch (spell.variant) {
			case PARASITE_LONG -> {
				caster.heal((float) Math.min(maxHp * 0.20, totalDealt * 0.40));
				caster.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, true));
			}
			case PARASITE_SHORT -> {
				caster.heal((float) Math.min(maxHp * 0.25, totalDealt * 0.50));
				caster.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 0, true, true));
			}
			case SPORE_LONG_AOE -> {
				caster.heal((float) Math.min(maxHp * 0.25, totalDealt * 0.25));
				if (hits >= 2) {
					caster.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1, true, true));
				}
			}
			case BLOOM_SHORT_AOE -> {
				caster.heal(maxHp * 0.15F);
				caster.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, true));
			}
			default -> {
			}
		}
	}

	private static List<LivingEntity> findEntitiesOnRay(ServerLevel level, ServerPlayer caster, Vec3 start, Vec3 dir, double maxDist) {
		Vec3 end = start.add(dir.scale(maxDist));
		AABB box = new AABB(start, end).inflate(1.4);
		List<LivingEntity> found = new ArrayList<>();
		List<Double> dist = new ArrayList<>();
		for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box, e -> isValidTarget(caster, e))) {
			Vec3 center = candidate.getBoundingBox().getCenter();
			double t = center.subtract(start).dot(dir);
			if (t < 0.0 || t > maxDist) {
				continue;
			}
			Vec3 closest = start.add(dir.scale(t));
			double pad = 0.35 + candidate.getBbWidth() * 0.35;
			if (center.distanceToSqr(closest) <= pad * pad) {
				int i = 0;
				while (i < dist.size() && dist.get(i) <= t) {
					i++;
				}
				found.add(i, candidate);
				dist.add(i, t);
			}
		}
		return found;
	}

	private static boolean isValidTarget(ServerPlayer caster, LivingEntity candidate) {
		if (!candidate.isAlive() || candidate.isSpectator() || candidate == caster) {
			return false;
		}
		if (candidate.getUUID().equals(caster.getUUID())) {
			return false;
		}
		return !(candidate instanceof Player p && p.isCreative());
	}

	private static void spawnNatureVfx(ServerLevel level, int variantIndex, Vec3 start, Vec3 impact,
			double radius, boolean burst) {
		com.zeroday.aozhe.entity.SpellVfxEntity beam = new com.zeroday.aozhe.entity.SpellVfxEntity(
				com.zeroday.aozhe.entity.SpellVfxEntities.NATURE_ATTACK_VFX, level);
		beam.setVfxStyle(-(variantIndex + 1));
		beam.setPos(start.x, start.y, start.z);
		beam.setLinkEnd(impact.subtract(start));
		level.addFreshEntity(beam);
		if (burst) {
			int r = Math.max(2, (int) Math.round(radius > 0.0 ? radius : (variantIndex >= 8 ? 4.0 : 2.5)));
			com.zeroday.aozhe.entity.SpellVfxEntity b = new com.zeroday.aozhe.entity.SpellVfxEntity(
					com.zeroday.aozhe.entity.SpellVfxEntities.NATURE_ATTACK_VFX, level);
			b.setVfxStyle(variantIndex * 100 + Math.min(99, r));
			b.setPos(impact.x, impact.y, impact.z);
			level.addFreshEntity(b);
		}
	}

	private static void drawNatureTrail(ServerLevel level, Vec3 start, Vec3 end, WandQuality quality) {
		Vec3 delta = end.subtract(start);
		double len = delta.length();
		if (len < 0.05) {
			return;
		}
		int steps = Math.max(3, Math.min(48, (int) (len * 1.5)));
		for (int i = 0; i <= steps; i++) {
			Vec3 p = start.add(delta.scale(i / (double) steps));
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
			if (quality == WandQuality.EPIC && i % 3 == 0) {
				level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.0);
			}
		}
	}

	private static void playNatureImpact(ServerLevel level, Vec3 at, WandQuality quality, double radius) {
		int count = radius > 0.0 ? 20 + (int) (radius * 4) : 12;
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, count,
				Math.max(0.25, radius * 0.35), Math.max(0.25, radius * 0.25), Math.max(0.25, radius * 0.35), 0.02);
		if (quality == WandQuality.EPIC) {
			level.sendParticles(ParticleTypes.HEART, at.x, at.y + 0.5, at.z, 6, 0.4, 0.4, 0.4, 0.02);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8F, 1.15F);
		}
		level.playSound(null, at.x, at.y, at.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS,
				quality == WandQuality.EPIC ? 1.0F : 0.8F, quality == WandQuality.COMMON ? 1.4F : 0.95F);
	}
}
