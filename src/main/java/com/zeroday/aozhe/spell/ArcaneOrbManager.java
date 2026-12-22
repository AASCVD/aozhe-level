package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.guild.GuildManager;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 史诗·奥能球：吟唱/长按蓄力/奥能球飞行/命中爆炸破坏地形。 */
public final class ArcaneOrbManager {
	private static final Map<UUID, ChargeState> CHARGES = new HashMap<>();
	private static final java.util.Set<UUID> SKIP_RELEASE = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static final List<Orb> ORBS = new ArrayList<>();

	private ArcaneOrbManager() {
	}

	private static final class ChargeState {
		private final UUID playerId;
		private final CastRuntime runtime;
		private final double spellPowerPercent;
		private boolean channeling;
		private long channelStartTick;
		private long nextChargeTick;
		private int chargePercent;
		private double chargeValue;
		private SpellVfxEntity chargeVfx;

		private ChargeState(UUID playerId, CastRuntime runtime, double spellPowerPercent) {
			this.playerId = playerId;
			this.runtime = runtime;
			this.spellPowerPercent = spellPowerPercent;
		}
	}

	private static final class Orb {
		private final ServerLevel level;
		private final UUID ownerUuid;
		private final ServerPlayer caster;
		private final CastRuntime runtime;
		private final double damage;
		private final int chargePercent;
		private final double sizeScale;
		private final double chargeValue;
		private final double radius;
		private final double speed;
		private Vec3 pos;
		private final Vec3 dir;
		private int age;
		private SpellVfxEntity vfx;

		private Orb(ServerLevel level, ServerPlayer caster, CastRuntime runtime,
				double spellPowerPercent, double chargeValue, int chargePercent, Vec3 start, Vec3 dir) {
			this.level = level;
			this.caster = caster;
			this.ownerUuid = caster.getUUID();
			this.runtime = runtime;
			this.chargeValue = Math.max(0.0, chargeValue);
			this.chargePercent = chargePercent;
			this.sizeScale = ArcaneOrbManager.chargeScale(chargePercent);
			// 2%最大法力数值（例：2000法力=40点）直接加到伤害；距离/速度/爆炸范围按40个百分点增长
			double manaValueFactor = 1.0 + this.chargeValue / 100.0;
			this.damage = scaledBaseDamage(spellPowerPercent, runtime, this.chargeValue);
			this.radius = ArcaneOrbSpell.BASE_RADIUS * manaValueFactor;
			this.speed = ArcaneOrbSpell.BASE_SPEED * manaValueFactor;
			this.pos = start;
			this.dir = dir.lengthSqr() > 1.0E-9 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
		}
	}

	private static Orb createOrb(ServerLevel level, ServerPlayer caster, CastRuntime runtime,
			double spellPowerPercent, double chargeValue, int chargePercent, Vec3 start, Vec3 dir) {
		Orb orb = new Orb(level, caster, runtime, spellPowerPercent, chargeValue, chargePercent, start, dir);
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.ARCANE_ORB_VFX, level);
		vfx.setVfxStyle(chargePercent);
		vfx.ownerRef = caster;
		vfx.setPos(orb.pos.x, orb.pos.y, orb.pos.z);
		level.addFreshEntity(vfx);
		orb.vfx = vfx;
		ORBS.add(orb);
		return orb;
	}

	/** G 界面/API 立即施放：0 充能直接发射（已由调用方处理吟唱/冷却/法力）。 */
	public static void fireImmediate(SpellCastContext context) {
		ServerPlayer player = context.player();
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 start = player.getEyePosition().add(player.getViewVector(1.0F).normalize().scale(1.3));
		createOrb(level, player, context.runtime(), context.spellPowerPercent(), 0.0, 0, start,
				player.getViewVector(1.0F));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_CAST_SPELL,
				SoundSource.PLAYERS, 0.8F, 0.75F);
		GuildManager.onSpellCast(player, ArcaneOrbSpell.ID, context.runtime());
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_orb.cast_immediate"));
	}

	private static double scaledBaseDamage(double spellPowerPercent, CastRuntime runtime, double chargeValue) {
		double runtimeDamage = runtime != null ? runtime.damageMultiplier() : 1.0;
		double flat = runtime != null ? runtime.flatDamageBonus() : 0.0;
		return (ArcaneOrbSpell.BASE_DAMAGE + Math.max(0.0, chargeValue))
				* (1.0 + spellPowerPercent / 100.0) * runtimeDamage + flat;
	}

	public static void onWandUseTick(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (player == null || stack == null) {
			return;
		}
		Spell spell = SpellRegistry.get(ArcaneOrbSpell.ID);
		if (spell == null) {
			return;
		}
		WandData data = WandComponents.getOrDefault(stack);
		long required = SpellCastManager.requiredChantTicksFor(spell, data, true, player);
		ChargeState cs = CHARGES.get(player.getUUID());
		if (cs == null) {
			if (ticksUsed < required) {
				if (ticksUsed <= 1 || ticksUsed % 4 == 0) {
					player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_orb.chanting",
							WandServiceFmt.fmt(ticksUsed / 20.0), WandServiceFmt.fmt(required / 20.0)), true);
				}
				return;
			}
			cs = tryBeginAwaiting(player, stack, data, ticksUsed);
			if (cs == null) {
				return;
			}
		}
		if (!cs.channeling) {
			if (ticksUsed >= required + ArcaneOrbSpell.GRACE_TICKS) {
				cs.channeling = true;
				MinecraftServer server = player.level().getServer();
				cs.channelStartTick = server.getTickCount();
				cs.nextChargeTick = cs.channelStartTick + ArcaneOrbSpell.CHARGE_INTERVAL_TICKS;
				spawnChargeVfx(player, cs);
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_orb.charge_start"), true);
			} else if (ticksUsed % 2 == 0) {
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_orb.ready_hold"), true);
			}
		}
	}

	private static ChargeState tryBeginAwaiting(ServerPlayer player, ItemStack stack, WandData data, int ticksUsed) {
		if (FlashTrapManager.isBlinded(player)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_blinded"), true);
			abortUse(player);
			return null;
		}
		if (!AozheLevelService.hasLearnedSpell(player, ArcaneOrbSpell.ID.toString())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.not_learned",
					SpellRegistry.displayName(ArcaneOrbSpell.ID)));
			abortUse(player);
			return null;
		}
		Spell spell = SpellRegistry.get(ArcaneOrbSpell.ID);
		if (spell == null) {
			abortUse(player);
			return null;
		}
		MinecraftServer server = player.level().getServer();
		long now = server.getTickCount();
		long remaining = SpellCastManager.remainingCooldownTicks(player, ArcaneOrbSpell.ID);
		if (remaining > 0L) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.cooldown",
					WandServiceFmt.fmt(remaining / 20.0)), true);
			SpellCastManager.notifyCooldown(player, ArcaneOrbSpell.ID, remaining);
			abortUse(player);
			return null;
		}
		double cost = SpellCastManager.spellCost(player, spell, data, true);
		if (!AozheLevelService.consumeMana(player, cost)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.no_mana",
					WandServiceFmt.fmt(cost)), true);
			abortUse(player);
			return null;
		}
		CastRuntime runtime = SpecialAttrEngine.prepareCast(player, spell, data, Math.max(30, ticksUsed), true);
		long cooldownTicks = Math.max(1L, Math.round(SpellCastManager.cooldownTicks(spell, data) * runtime.cooldownMultiplier()));
		SpellCastManager.setCooldown(player, ArcaneOrbSpell.ID, now + cooldownTicks);
		SpellCastManager.notifyCooldown(player, ArcaneOrbSpell.ID, cooldownTicks);
		ChargeState state = new ChargeState(player.getUUID(), runtime, SpellCastManager.totalSpellPower(data));
		CHARGES.put(player.getUUID(), state);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_orb.ready_hold"), true);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT,
				SoundSource.PLAYERS, 1.0F, 0.8F);
		return state;
	}

	private static void spawnChargeVfx(ServerPlayer player, ChargeState cs) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.ARCANE_ORB_VFX, level);
		vfx.setVfxStyle(cs.chargePercent);
		vfx.ownerRef = player;
		Vec3 pos = chargeOrbPosition(player).orElse(player.getEyePosition());
		vfx.setPos(pos.x, pos.y, pos.z);
		level.addFreshEntity(vfx);
		cs.chargeVfx = vfx;
	}

	private static java.util.Optional<Vec3> chargeOrbPosition(ServerPlayer player) {
		if (player == null) {
			return java.util.Optional.empty();
		}
		return java.util.Optional.of(player.getEyePosition().add(player.getViewVector(1.0F).normalize().scale(1.6)));
	}

	/** 松手回调（WandItem.releaseUsing 对奥能球专用入口）。 */
	public static void onWandRelease(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (player == null) {
			return;
		}
		if (SKIP_RELEASE.remove(player.getUUID())) {
			return;
		}
		ChargeState cs = CHARGES.remove(player.getUUID());
		if (cs != null) {
			launchFromCharge(player, cs);
			return;
		}
		// 极端情况兜底：吟唱完成但仍在使用中触发松手
		Spell spell = SpellRegistry.get(ArcaneOrbSpell.ID);
		if (spell == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		WandData data = WandComponents.getOrDefault(stack);
		long required = SpellCastManager.requiredChantTicksFor(spell, data, true, player);
		if ((long) ticksUsed + 1L < required) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.release_early",
					WandServiceFmt.fmt(ticksUsed / 20.0), WandServiceFmt.fmt(required / 20.0)), true);
			return;
		}
		ChargeState created = tryBeginAwaiting(player, stack, data, ticksUsed);
		if (created != null) {
			CHARGES.remove(player.getUUID());
			launchFromCharge(player, created);
		}
	}

	private static void launchFromCharge(ServerPlayer player, ChargeState cs) {
		if (cs.chargeVfx != null && !cs.chargeVfx.isRemoved()) {
			cs.chargeVfx.discard();
			cs.chargeVfx = null;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 look = player.getViewVector(1.0F).normalize();
		Vec3 start = chargeOrbPosition(player).orElse(player.getEyePosition().add(look.scale(1.3)));
		createOrb(level, player, cs.runtime, cs.spellPowerPercent, cs.chargeValue, cs.chargePercent, start, look);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_CAST_SPELL,
				SoundSource.PLAYERS, 0.9F, 0.7F);
		GuildManager.onSpellCast(player, ArcaneOrbSpell.ID, cs.runtime);
		double actualDamage = scaledBaseDamage(cs.spellPowerPercent, cs.runtime, cs.chargeValue);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_orb.cast_charged",
				WandServiceFmt.fmt(cs.chargeValue), cs.chargePercent, WandServiceFmt.fmt(actualDamage)));
	}

	private static void abortUse(ServerPlayer player) {
		SKIP_RELEASE.add(player.getUUID());
		if (player.isUsingItem() && player.getMainHandItem().getItem() instanceof com.zeroday.aozhe.wand.WandItem) {
			player.stopUsingItem();
		}
	}

	private static void stopUseSilently(ServerPlayer player) {
		SKIP_RELEASE.add(player.getUUID());
		if (player.isUsingItem() && player.getMainHandItem().getItem() instanceof com.zeroday.aozhe.wand.WandItem) {
			player.stopUsingItem();
		}
	}

	public static void tick(MinecraftServer server) {
		// 先推进玩家蓄力
		for (UUID id : new ArrayList<>(CHARGES.keySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			ChargeState cs = CHARGES.get(id);
			if (cs == null) {
				continue;
			}
			if (player == null || !player.isAlive() || player.isRemoved()) {
				CHARGES.remove(id);
				if (cs.chargeVfx != null && !cs.chargeVfx.isRemoved()) {
					cs.chargeVfx.discard();
				}
				continue;
			}
			if (!cs.channeling) {
				if (!player.isUsingItem()) {
					CHARGES.remove(id);
					launchFromCharge(player, cs);
				}
				continue;
			}
			if (!player.isUsingItem() || !(player.getMainHandItem().getItem() instanceof com.zeroday.aozhe.wand.WandItem)) {
				CHARGES.remove(id);
				launchFromCharge(player, cs);
				continue;
			}
			long now = server.getTickCount();
			if (now >= cs.nextChargeTick) {
				double cost = AozheLevelService.maxMana(AozheLevelService.data(player))
						* ArcaneOrbSpell.CHARGE_MANA_PERCENT_PER_STEP / 100.0;
				if (cost > 0.0 && AozheLevelService.consumeMana(player, cost)) {
					cs.chargeValue += cost;
					cs.chargePercent += (int) ArcaneOrbSpell.CHARGE_BONUS_PERCENT_PER_STEP;
					cs.nextChargeTick = now + ArcaneOrbSpell.CHARGE_INTERVAL_TICKS;
					if (cs.chargeVfx != null && !cs.chargeVfx.isRemoved()) {
						cs.chargeVfx.setVfxStyle(cs.chargePercent);
						Vec3 pos = chargeOrbPosition(player).orElse(player.getEyePosition());
						cs.chargeVfx.setPos(pos.x, pos.y, pos.z);
					}
					player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_orb.charging",
							cs.chargePercent, WandServiceFmt.fmt(cost), WandServiceFmt.fmt(cs.chargeValue)), true);
				} else {
					// 法力耗尽：结束充能立即发射
					CHARGES.remove(id);
					launchFromCharge(player, cs);
					stopUseSilently(player);
				}
			} else if (cs.chargeVfx != null && !cs.chargeVfx.isRemoved()) {
				Vec3 pos = chargeOrbPosition(player).orElse(player.getEyePosition());
				cs.chargeVfx.setPos(pos.x, pos.y, pos.z);
			}
		}
		if (ORBS.isEmpty()) {
			return;
		}
		for (Orb orb : new ArrayList<>(ORBS)) {
			if (!ORBS.contains(orb) || orb.level.getServer() != server) {
				continue;
			}
			try {
				if (!tickOrb(orb)) {
					discardVfx(orb);
					ORBS.remove(orb);
				}
			} catch (RuntimeException ex) {
				discardVfx(orb);
				ORBS.remove(orb);
				com.zeroday.aozhe.AozheMod.LOGGER.error("Arcane orb tick failed; orb discarded", ex);
			}
		}
	}

	private static boolean tickOrb(Orb orb) {
		orb.age++;
		if (orb.age > ArcaneOrbSpell.FLIGHT_TICKS) {
			explode(orb, orb.pos);
			return false;
		}
		Vec3 next = orb.pos.add(orb.dir.scale(orb.speed));
		GuildManager.ShieldBlock block = GuildManager.interceptProjectile(orb.level, orb.ownerUuid, orb.caster,
				orb.pos, next, orb.damage);
		if (block != null) {
			playShieldBlockBurst(orb, block.point());
			return false;
		}
		BlockPos blockPos = BlockPos.containing(next);
		if (!orb.level.getBlockState(blockPos).isAir() && !orb.level.getBlockState(blockPos).canBeReplaced()) {
			explode(orb, orb.pos);
			return false;
		}
		orb.pos = next;
		if (orb.vfx != null && !orb.vfx.isRemoved()) {
			orb.vfx.setPos(orb.pos.x, orb.pos.y, orb.pos.z);
		}
		double hitRadius = Math.max(0.6, 0.45 * orb.sizeScale);
		AABB hitBox = new AABB(orb.pos.x - hitRadius, orb.pos.y - hitRadius, orb.pos.z - hitRadius,
				orb.pos.x + hitRadius, orb.pos.y + hitRadius, orb.pos.z + hitRadius);
		for (LivingEntity candidate : orb.level.getEntitiesOfClass(LivingEntity.class, hitBox, e -> isValidTarget(orb, e))) {
			explode(orb, orb.pos);
			return false;
		}
		return true;
	}

	private static boolean isValidTarget(Orb orb, LivingEntity candidate) {
		if (!candidate.isAlive() || candidate.isSpectator() || candidate == orb.caster) {
			return false;
		}
		if (candidate.getUUID().equals(orb.ownerUuid)) {
			return false;
		}
		if (candidate instanceof Player player && player.isCreative()) {
			return false;
		}
		return true;
	}

	private static void explode(Orb orb, Vec3 at) {
		double radius = orb.radius;
		double damage = orb.damage;
		AABB area = new AABB(at.x - radius, at.y - radius, at.z - radius,
				at.x + radius, at.y + radius, at.z + radius);
		DamageSource source = orb.level.damageSources().indirectMagic(orb.caster, orb.caster);
		for (LivingEntity target : orb.level.getEntitiesOfClass(LivingEntity.class, area, e -> isValidTarget(orb, e))) {
			if (target.distanceToSqr(at) > radius * radius) {
				continue;
			}
			double finalDamage = SpecialAttrEngine.modifyProjectileDamage(orb.caster, target, orb.runtime, damage);
			SpecialAttrEngine.markSpellKillXp(orb.caster, target, orb.runtime);
			if (finalDamage > 0.0) {
				target.hurtServer(orb.level, source, (float) Math.min(finalDamage, Float.MAX_VALUE));
			}
		}
		// 地形破坏量封顶半径24，避免高法力/高充能时一次改数百万方块卡死服务端；实体伤害/视觉仍按真实爆炸范围
		destroyTerrain(orb.level, at, Math.min(radius, 24.0));
		discardVfx(orb);
		SpellVfxEntity burst = new SpellVfxEntity(SpellVfxEntities.ARCANE_ORB_VFX, orb.level);
		burst.setVfxStyle(-(vfxChargeValue(orb) + 2));
		burst.setPos(at.x, at.y, at.z);
		orb.level.addFreshEntity(burst);
		orb.level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		orb.level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0F, 0.75F);
	}

	private static void destroyTerrain(ServerLevel level, Vec3 center, double radius) {
		int r = (int) Math.ceil(radius);
		BlockPos c = BlockPos.containing(center);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (pos.distToCenterSqr(center.x, center.y, center.z) > radius * radius) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || !state.getFluidState().isEmpty()) {
				continue;
			}
			if (state.getDestroySpeed(level, pos) < 0.0F) {
				continue;
			}
			if (state.hasBlockEntity()) {
				continue;
			}
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		}
	}

	private static void playShieldBlockBurst(Orb orb, Vec3 at) {
		discardVfx(orb);
		SpellVfxEntity burst = new SpellVfxEntity(SpellVfxEntities.ARCANE_ORB_VFX, orb.level);
		burst.setVfxStyle(-(vfxChargeValue(orb) + 2));
		burst.setPos(at.x, at.y, at.z);
		orb.level.addFreshEntity(burst);
		orb.level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 0.7F);
	}

	private static void discardVfx(Orb orb) {
		if (orb.vfx != null && !orb.vfx.isRemoved()) {
			orb.vfx.discard();
		}
	}

	public static void onPlayerLeave(UUID playerId) {
		ChargeState cs = CHARGES.remove(playerId);
		if (cs != null && cs.chargeVfx != null && !cs.chargeVfx.isRemoved()) {
			cs.chargeVfx.discard();
		}
		SKIP_RELEASE.remove(playerId);
	}

	public static void clearAll() {
		for (ChargeState cs : CHARGES.values()) {
			if (cs.chargeVfx != null && !cs.chargeVfx.isRemoved()) {
				cs.chargeVfx.discard();
			}
		}
		CHARGES.clear();
		SKIP_RELEASE.clear();
		for (Orb orb : ORBS) {
			discardVfx(orb);
		}
		ORBS.clear();
	}

	public static int activeOrbCount() {
		return ORBS.size();
	}

	/** 测试/展示用：充能后数值倍率。 */
	public static double chargeScale(int chargePercent) {
		return Math.pow(1.02, Math.max(0, chargePercent) / 2.0);
	}

	private static int vfxChargeValue(Orb orb) {
		return (int) Math.round(Math.max(0.0, Math.min(100000.0, orb.chargeValue)));
	}
}
