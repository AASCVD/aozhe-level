package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 寒霜护甲运行时：
 * - 激活 1 分钟（1200t），期间跟随显示寒霜护甲特效；
 * - 受击时（AFTER_DAMAGE）对攻击者（causingEntity / 弹射物射手）施加 10% 缓慢，持续 2 秒（40t）；
 * - 每次受击都会触发，不消耗护甲次数；到期/死亡/服务器关闭清理护甲与减速修饰符。
 */
public final class FrostArmorManager {
	public static final int DURATION_TICKS = 1200;
	public static final int SLOW_TICKS = 40;
	public static final double SLOW_AMOUNT = -0.10;
	public static final Identifier ARMOR_SLOW_ID = AozheMod.id("frost_armor_slow");

	private static final Map<UUID, ArmorState> ARMORS = new HashMap<>();
	private static final Map<UUID, SlowState> SLOWED = new HashMap<>();

	private FrostArmorManager() {
	}

	private static final class ArmorState {
		private final LivingEntity entity;
		private long expiresAtTick;
		private SpellVfxEntity vfx;

		private ArmorState(LivingEntity entity, long expiresAtTick, SpellVfxEntity vfx) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
			this.vfx = vfx;
		}
	}

	private static final class SlowState {
		private final LivingEntity entity;
		private long expiresAtTick;

		private SlowState(LivingEntity entity, long expiresAtTick) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
		}
	}

	public static boolean activate(LivingEntity entity, int ticks) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return false;
		}
		long now = level.getServer().getTickCount();
		ArmorState existing = ARMORS.get(entity.getUUID());
		if (existing != null && existing.entity == entity) {
			existing.expiresAtTick = now + Math.max(1, ticks);
			return true;
		}
		if (existing != null && existing.vfx != null && !existing.vfx.isRemoved()) {
			existing.vfx.discard();
		}
		SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.FROST_ARMOR_VFX, level);
		vfx.setPos(entity.getX(), entity.getY(), entity.getZ());
		vfx.owner = entity.getUUID();
		vfx.ownerRef = entity;
		level.addFreshEntity(vfx);
		ARMORS.put(entity.getUUID(), new ArmorState(entity, now + Math.max(1, ticks), vfx));
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.ARMOR_EQUIP_DIAMOND, SoundSource.PLAYERS, 0.85F, 1.15F);
		level.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 1.45F);
		return true;
	}

	public static boolean hasArmor(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		ArmorState state = ARMORS.get(entity.getUUID());
		if (state == null || state.entity != entity) {
			return false;
		}
		return !(entity.level() instanceof ServerLevel level) || level.getServer().getTickCount() < state.expiresAtTick;
	}

	/** 受击回调：护甲有效时对攻击者施加 10% 缓慢 2 秒；不消耗护甲。 */
	public static boolean onDamageTaken(LivingEntity victim, DamageSource source, float amount) {
		if (victim == null || source == null || !(victim.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!hasArmor(victim)) {
			ArmorState expired = ARMORS.get(victim.getUUID());
			if (expired != null) {
				removeArmor(expired, victim.getUUID());
			}
			return false;
		}
		Entity attackerEntity = source.getEntity();
		if (!(attackerEntity instanceof LivingEntity attacker) || attacker == victim || !attacker.isAlive()) {
			return false;
		}
		if (attacker instanceof Player p && (p.isCreative() || p.isSpectator())) {
			return false;
		}
		long now = level.getServer().getTickCount();
		applySlow(attacker, SLOW_TICKS, now);
		level.playSound(null, attacker.getX(), attacker.getY() + 0.8, attacker.getZ(), SoundEvents.POWDER_SNOW_STEP, SoundSource.PLAYERS, 0.8F, 1.15F);
		SpellVisuals.frostArmorTrigger(level, attacker.position().add(0.0, attacker.getBbHeight() * 0.5, 0.0));
		return true;
	}

	private static void applySlow(LivingEntity entity, int ticks, long now) {
		AttributeInstance instance = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (instance != null) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(ARMOR_SLOW_ID, SLOW_AMOUNT, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		SlowState existing = SLOWED.get(entity.getUUID());
		if (existing != null && existing.entity == entity) {
			existing.expiresAtTick = now + ticks;
		} else {
			SLOWED.put(entity.getUUID(), new SlowState(entity, now + ticks));
		}
	}

	private static void removeSlow(LivingEntity entity) {
		AttributeInstance instance = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (instance != null) {
			instance.removeModifier(ARMOR_SLOW_ID);
		}
	}

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		if (!ARMORS.isEmpty()) {
			for (Map.Entry<UUID, ArmorState> entry : new ArrayList<>(ARMORS.entrySet())) {
				ArmorState state = entry.getValue();
				LivingEntity entity = state.entity;
				if (entity == null || !entity.isAlive() || entity.isRemoved() || now >= state.expiresAtTick) {
					removeArmor(state, entry.getKey());
				}
			}
		}
		if (!SLOWED.isEmpty()) {
			for (Map.Entry<UUID, SlowState> entry : new ArrayList<>(SLOWED.entrySet())) {
				SlowState state = entry.getValue();
				if (state.entity == null || !state.entity.isAlive() || state.entity.isRemoved() || now >= state.expiresAtTick) {
					if (state.entity != null) {
						removeSlow(state.entity);
					}
					SLOWED.remove(entry.getKey());
				}
			}
		}
	}

	private static void removeArmor(ArmorState state, UUID id) {
		ARMORS.remove(id);
		if (state.vfx != null && !state.vfx.isRemoved()) {
			state.vfx.discard();
		}
	}

	public static void clearAll() {
		for (ArmorState state : ARMORS.values()) {
			if (state.vfx != null && !state.vfx.isRemoved()) {
				state.vfx.discard();
			}
		}
		ARMORS.clear();
		for (SlowState state : SLOWED.values()) {
			if (state.entity != null) {
				removeSlow(state.entity);
			}
		}
		SLOWED.clear();
	}
}
