package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.api.AozheElement;
import com.zeroday.aozhe.element.ElementResistanceRegistry;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 史诗·自然领域：60格吟唱法阵/敌方法力生命吸取/中断淡出；100格天空领域/1秒后持续压制3分钟。 */
public final class NatureDomainManager {
	private static final Identifier MOD_SLOW = Identifier.fromNamespaceAndPath(AozheMod.MOD_ID, "nature_domain_slow");
	private static final Identifier MOD_ATTACK = Identifier.fromNamespaceAndPath(AozheMod.MOD_ID, "nature_domain_attack_down");
	private static final Map<UUID, ChantState> CHANTS = new HashMap<>();
	private static final java.util.Set<UUID> SKIP_RELEASE = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static final List<DomainState> DOMAINS = new ArrayList<>();
	private static final List<FadeVfx> FADING = new ArrayList<>();

	private NatureDomainManager() {
	}

	private static final class ChantState {
		private final UUID playerId;
		private final CastRuntime runtime;
		private final double spellPowerPercent;
		private final long requiredTicks;
		private final long cooldownTicks;
		private long nextPulseTick;
		private SpellVfxEntity vfx;

		private ChantState(UUID playerId, CastRuntime runtime, double spellPowerPercent, long requiredTicks, long cooldownTicks) {
			this.playerId = playerId;
			this.runtime = runtime;
			this.spellPowerPercent = spellPowerPercent;
			this.requiredTicks = requiredTicks;
			this.cooldownTicks = cooldownTicks;
		}
	}

	private static final class DomainState {
		private final ServerLevel level;
		private final ServerPlayer caster;
		private final CastRuntime runtime;
		private final double spellPowerPercent;
		private final UUID casterId;
		private final Vec3 center;
		private final long activateTick;
		private final long endTick;
		private long nextPulseTick;
		private SpellVfxEntity vfx;
		private final Map<UUID, LivingEntity> affected = new HashMap<>();

		private DomainState(ServerLevel level, ServerPlayer caster, CastRuntime runtime, double spellPowerPercent,
				Vec3 center, long activateTick, long endTick) {
			this.level = level;
			this.caster = caster;
			this.casterId = caster.getUUID();
			this.runtime = runtime;
			this.spellPowerPercent = spellPowerPercent;
			this.center = center;
			this.activateTick = activateTick;
			this.endTick = endTick;
			this.nextPulseTick = activateTick;
		}
	}

	private static final class FadeVfx {
		private final SpellVfxEntity entity;
		private final long expireTick;
		private FadeVfx(SpellVfxEntity entity, long expireTick) {
			this.entity = entity;
			this.expireTick = expireTick;
		}
	}

	public static void onWandUseTick(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (player == null || stack == null) {
			return;
		}
		ChantState cs = CHANTS.get(player.getUUID());
		if (cs == null) {
			cs = startChant(player, stack, ticksUsed);
			if (cs == null) {
				return;
			}
		}
		if ((long) ticksUsed >= cs.requiredTicks) {
			completeChant(player, cs);
			return;
		}
		if (ticksUsed <= 1 || ticksUsed % 20 == 0) {
			long remain = Math.max(0L, cs.requiredTicks - ticksUsed);
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.chanting",
					WandServiceFmt.fmt(remain / 20.0)), true);
		}
	}

	private static ChantState startChant(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (FlashTrapManager.isBlinded(player)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_blinded"), true);
			abortUse(player);
			return null;
		}
		if (!AozheLevelService.hasLearnedSpell(player, NatureDomainSpell.ID.toString())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.not_learned",
					SpellRegistry.displayName(NatureDomainSpell.ID)));
			abortUse(player);
			return null;
		}
		Spell spell = SpellRegistry.get(NatureDomainSpell.ID);
		if (spell == null) {
			abortUse(player);
			return null;
		}
		long remaining = SpellCastManager.remainingCooldownTicks(player, NatureDomainSpell.ID);
		if (remaining > 0L) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.cooldown",
					WandServiceFmt.fmt(remaining / 20.0)), true);
			SpellCastManager.notifyCooldown(player, NatureDomainSpell.ID, remaining);
			abortUse(player);
			return null;
		}
		WandData data = WandComponents.getOrDefault(stack);
		double cost = SpellCastManager.spellCost(player, spell, data, true);
		if (!AozheLevelService.consumeMana(player, cost)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.no_mana",
					WandServiceFmt.fmt(cost)), true);
			abortUse(player);
			return null;
		}
		CastRuntime runtime = SpecialAttrEngine.prepareCast(player, spell, data, Math.max(20, ticksUsed), true);
		long required = SpellCastManager.requiredChantTicksFor(spell, data, true, player);
		long cooldownTicks = Math.max(1L, Math.round(SpellCastManager.cooldownTicks(spell, data)
				* (runtime != null ? runtime.cooldownMultiplier() : 1.0)));
		ChantState cs = new ChantState(player.getUUID(), runtime, SpellCastManager.totalSpellPower(data), required, cooldownTicks);
		MinecraftServer server = player.level().getServer();
		long now = server != null ? server.getTickCount() : 0L;
		cs.nextPulseTick = now + 20L;
		if (player.level() instanceof ServerLevel level) {
			SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.NATURE_DOMAIN_VFX, level);
			vfx.setVfxStyle(0);
			vfx.setPos(player.getX(), player.getY(), player.getZ());
			level.addFreshEntity(vfx);
			cs.vfx = vfx;
		}
		CHANTS.put(player.getUUID(), cs);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.chant_start"), true);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE,
				SoundSource.PLAYERS, 1.0F, 0.65F);
		return cs;
	}

	private static void completeChant(ServerPlayer player, ChantState cs) {
		if (CHANTS.remove(player.getUUID(), cs) == false) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		long now = server != null ? server.getTickCount() : 0L;
		SpellCastManager.setCooldown(player, NatureDomainSpell.ID, now + cs.cooldownTicks);
		SpellCastManager.notifyCooldown(player, NatureDomainSpell.ID, cs.cooldownTicks);
		fadeVfx(cs.vfx, now);
		cs.vfx = null;
		startDomain(player, cs.runtime, cs.spellPowerPercent);
		SKIP_RELEASE.add(player.getUUID());
		if (player.isUsingItem() && player.getMainHandItem().getItem() instanceof com.zeroday.aozhe.wand.WandItem) {
			player.stopUsingItem();
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.cast"), true);
	}

	public static void onWandRelease(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (player == null) {
			return;
		}
		if (SKIP_RELEASE.remove(player.getUUID())) {
			return;
		}
		ChantState cs = CHANTS.remove(player.getUUID());
		if (cs == null) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		long now = server != null ? server.getTickCount() : 0L;
		SpellCastManager.setCooldown(player, NatureDomainSpell.ID, now + cs.cooldownTicks);
		SpellCastManager.notifyCooldown(player, NatureDomainSpell.ID, cs.cooldownTicks);
		fadeVfx(cs.vfx, now);
		cs.vfx = null;
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.interrupted"), true);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.interrupt_cooldown",
				WandServiceFmt.fmt(cs.cooldownTicks / 20.0)), true);
	}

	public static void startDomainFromContext(SpellCastContext context) {
		startDomain(context.player(), context.runtime(), context.spellPowerPercent());
	}

	private static void startDomain(ServerPlayer caster, CastRuntime runtime, double spellPowerPercent) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return;
		}
		long now = server.getTickCount();
		long activate = now + NatureDomainSpell.DOMAIN_DELAY_TICKS;
		long end = activate + NatureDomainSpell.DOMAIN_DURATION_TICKS;
		Vec3 center = caster.position();
		DomainState domain = new DomainState(level, caster, runtime, spellPowerPercent, center, activate, end);
		SpellVfxEntity sky = new SpellVfxEntity(SpellVfxEntities.NATURE_DOMAIN_VFX, level);
		sky.setVfxStyle(1);
		sky.setPos(center.x, center.y, center.z);
		level.addFreshEntity(sky);
		domain.vfx = sky;
		DOMAINS.add(domain);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.5F);
	}

	private static void abortUse(ServerPlayer player) {
		SKIP_RELEASE.add(player.getUUID());
		if (player.isUsingItem() && player.getMainHandItem().getItem() instanceof com.zeroday.aozhe.wand.WandItem) {
			player.stopUsingItem();
		}
	}

	private static void fadeVfx(SpellVfxEntity vfx, long now) {
		fadeVfx(vfx, now, 0);
	}

	private static void fadeVfx(SpellVfxEntity vfx, long now, int mode) {
		if (vfx == null || vfx.isRemoved()) {
			return;
		}
		if (vfx.level() instanceof ServerLevel level) {
			SpellVfxEntity fade = new SpellVfxEntity(SpellVfxEntities.NATURE_DOMAIN_VFX, level);
			fade.setVfxStyle(mode == 1 ? 3 : 2);
			fade.setPos(vfx.getX(), vfx.getY(), vfx.getZ());
			level.addFreshEntity(fade);
			FADING.add(new FadeVfx(fade, now + 80L));
		}
		vfx.discard();
	}

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		// 吟唱阶段
		for (UUID id : new ArrayList<>(CHANTS.keySet())) {
			ChantState cs = CHANTS.get(id);
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (cs == null) {
				continue;
			}
			if (player == null || !player.isAlive() || player.isRemoved()
					|| !player.isUsingItem() || !(player.getMainHandItem().getItem() instanceof com.zeroday.aozhe.wand.WandItem)) {
				if (CHANTS.remove(id, cs)) {
					if (player != null && player.isAlive() && !player.isRemoved()) {
						SpellCastManager.setCooldown(player, NatureDomainSpell.ID, now + cs.cooldownTicks);
						SpellCastManager.notifyCooldown(player, NatureDomainSpell.ID, cs.cooldownTicks);
						player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.interrupted"), true);
						player.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.interrupt_cooldown",
								WandServiceFmt.fmt(cs.cooldownTicks / 20.0)), true);
					}
					fadeVfx(cs.vfx, now);
					cs.vfx = null;
				}
				continue;
			}
			int used = player.getUseItemRemainingTicks() <= 0 ? 0 : 72000 - player.getUseItemRemainingTicks();
			if (cs.vfx != null && !cs.vfx.isRemoved()) {
				cs.vfx.setPos(player.getX(), player.getY(), player.getZ());
			}
			if (used >= cs.requiredTicks) {
				completeChant(player, cs);
				continue;
			}
			if (now >= cs.nextPulseTick) {
				cs.nextPulseTick = now + 20L;
				pulseChant(cs, player);
			}
		}
		// 已释放领域
		for (DomainState d : new ArrayList<>(DOMAINS)) {
			if (d.level.getServer() != server) {
				continue;
			}
			if (now >= d.endTick) {
				endDomain(d, now);
				DOMAINS.remove(d);
				continue;
			}
			if (now >= d.nextPulseTick && now >= d.activateTick) {
				d.nextPulseTick = now + 20L;
				pulseDomain(d, now);
			}
		}
		// 淡出实体回收
		for (FadeVfx f : new ArrayList<>(FADING)) {
			if (now >= f.expireTick || f.entity.isRemoved()) {
				if (!f.entity.isRemoved()) {
					f.entity.discard();
				}
				FADING.remove(f);
			}
		}
	}

	private static void pulseChant(ChantState cs, ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		double r = NatureDomainSpell.CHANT_RADIUS;
		double r2 = r * r;
		DamageSource source = level.damageSources().indirectMagic(cs.playerId.equals(player.getUUID()) ? player : player, player);
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
				new net.minecraft.world.phys.AABB(player.getX() - r, player.getY() - 32.0, player.getZ() - r,
						player.getX() + r, player.getY() + 32.0, player.getZ() + r), e -> isValidEnemy(player, e))) {
			if (horizontalDistSq(target.position(), player.position()) > r2) {
				continue;
			}
			double drain = target.getMaxHealth() * NatureDomainSpell.CHANT_HEALTH_DRAIN_PERCENT / 100.0;
			double finalDamage = ElementResistanceRegistry.modifyDamage(target, AozheElement.NATURE, drain);
			if (finalDamage > 0.0) {
				target.hurtServer(level, source, (float) Math.min(finalDamage, Float.MAX_VALUE));
			}
			if (target instanceof ServerPlayer sp) {
				double maxMana = AozheLevelService.maxMana(AozheLevelService.data(sp));
				AozheLevelService.consumeMana(sp, maxMana * NatureDomainSpell.CHANT_MANA_DRAIN_PERCENT / 100.0);
			}
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2, true, true));
		}
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, player.getX(),
				player.getY() + 0.2, player.getZ(), 12, r * 0.5, 0.2, r * 0.5, 0.0);
	}

	private static void pulseDomain(DomainState d, long now) {
		double r = NatureDomainSpell.DOMAIN_RADIUS;
		double r2 = r * r;
		java.util.Set<UUID> inside = new java.util.HashSet<>();
		DamageSource source = d.level.damageSources().indirectMagic(d.caster, d.caster);
		for (LivingEntity target : d.level.getEntitiesOfClass(LivingEntity.class,
				new net.minecraft.world.phys.AABB(d.center.x - r, d.center.y - 64.0, d.center.z - r,
						d.center.x + r, d.center.y + 64.0, d.center.z + r), e -> isValidEnemy(d.caster, e))) {
			if (horizontalDistSq(target.position(), d.center) > r2) {
				continue;
			}
			inside.add(target.getUUID());
			double attack = target.getMaxHealth() * NatureDomainSpell.DOMAIN_HEALTH_ATTACK_PERCENT / 100.0;
			double finalDamage = ElementResistanceRegistry.modifyDamage(target, AozheElement.NATURE, attack);
			if (d.runtime != null) {
				finalDamage = SpecialAttrEngine.modifyProjectileDamage(d.caster, target, d.runtime, finalDamage);
			}
			if (finalDamage > 0.0) {
				target.hurtServer(d.level, source, (float) Math.min(finalDamage, Float.MAX_VALUE));
			}
			if (target instanceof ServerPlayer sp) {
				double maxMana = AozheLevelService.maxMana(AozheLevelService.data(sp));
				AozheLevelService.consumeMana(sp, maxMana * NatureDomainSpell.DOMAIN_MANA_DRAIN_PERCENT / 100.0);
			}
			applyDomainModifiers(target);
			d.affected.put(target.getUUID(), target);
		}
		for (UUID id : new ArrayList<>(d.affected.keySet())) {
			if (!inside.contains(id)) {
				LivingEntity entity = d.affected.remove(id);
				if (entity != null) {
					removeDomainModifiers(entity);
				}
			}
		}
	}

	private static void applyDomainModifiers(LivingEntity target) {
		AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(MOD_SLOW);
			speed.addTransientModifier(new AttributeModifier(MOD_SLOW,
					-NatureDomainSpell.DOMAIN_SLOW_PERCENT / 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
		AttributeInstance attack = target.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attack != null) {
			attack.removeModifier(MOD_ATTACK);
			attack.addTransientModifier(new AttributeModifier(MOD_ATTACK,
					-NatureDomainSpell.DOMAIN_ATTACK_REDUCTION_PERCENT / 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
	}

	private static void removeDomainModifiers(LivingEntity target) {
		AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(MOD_SLOW);
		}
		AttributeInstance attack = target.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attack != null) {
			attack.removeModifier(MOD_ATTACK);
		}
	}

	private static void endDomain(DomainState d, long now) {
		fadeVfx(d.vfx, now, 1);
		d.vfx = null;
		for (LivingEntity entity : d.affected.values()) {
			if (entity != null) {
				removeDomainModifiers(entity);
			}
		}
		d.affected.clear();
		ServerPlayer online = d.level.getServer() != null ? d.level.getServer().getPlayerList().getPlayer(d.casterId) : null;
		if (online != null) {
			online.sendSystemMessage(Component.translatable("message.aozhe.spell.nature_domain.ended"), true);
		}
	}

	private static double horizontalDistSq(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return dx * dx + dz * dz;
	}

	private static boolean isValidEnemy(ServerPlayer caster, LivingEntity candidate) {
		if (!candidate.isAlive() || candidate.isSpectator() || candidate == caster) {
			return false;
		}
		if (candidate.getUUID().equals(caster.getUUID())) {
			return false;
		}
		if (candidate instanceof Player p && p.isCreative()) {
			return false;
		}
		return true;
	}

	public static void onPlayerLeave(UUID playerId) {
		ChantState cs = CHANTS.remove(playerId);
		if (cs != null && cs.vfx != null && !cs.vfx.isRemoved()) {
			MinecraftServer server = cs.vfx.level().getServer();
			fadeVfx(cs.vfx, server != null ? server.getTickCount() : 0L);
			cs.vfx = null;
		}
		SKIP_RELEASE.remove(playerId);
	}

	public static void clearAll() {
		for (ChantState cs : CHANTS.values()) {
			if (cs.vfx != null && !cs.vfx.isRemoved()) {
				cs.vfx.discard();
			}
		}
		CHANTS.clear();
		SKIP_RELEASE.clear();
		for (DomainState d : DOMAINS) {
			if (d.vfx != null && !d.vfx.isRemoved()) {
				d.vfx.discard();
			}
			for (LivingEntity entity : d.affected.values()) {
				if (entity != null) {
					removeDomainModifiers(entity);
				}
			}
		}
		DOMAINS.clear();
		for (FadeVfx f : FADING) {
			if (!f.entity.isRemoved()) {
				f.entity.discard();
			}
		}
		FADING.clear();
	}

	public static int activeDomainCount() {
		return DOMAINS.size();
	}
}
