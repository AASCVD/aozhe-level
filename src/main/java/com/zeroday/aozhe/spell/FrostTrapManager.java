package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 冰霜陷阱运行时管理：
 * - 放置隐藏陷阱（无可见方块/无实体渲染），持续 10 分钟（12000t），触发半径 6 格；
 * - 触发时对半径 6 格内所有有效敌人施加：80% 减速 10 秒（200t）+ 冰霜效果 5 秒（100t，吟唱速度 -30%）；
 * - 冰霜效果影响 requiredChantTicks（吟唱时间 ÷ 0.70）。
 */
public final class FrostTrapManager {
	public static final int TRAP_TICKS = 12000;
	public static final double TRIGGER_RADIUS = 6.0;
	public static final int SLOW_TICKS = 200;
	public static final double SLOW_AMOUNT = -0.80;
	public static final int CHILL_TICKS = 100;
	/** 冰霜效果期间吟唱速度倍率：-30% → 0.70。 */
	public static final double CHILL_CHANT_SPEED_MULTIPLIER = 0.70;

	public static final Identifier SLOW_ID = AozheMod.id("frost_trap_slow");

	private static final List<TrapState> TRAPS = new ArrayList<>();
	private static final Map<UUID, SlowState> SLOWED = new HashMap<>();
	private static final Map<UUID, ChillState> CHILLED = new HashMap<>();

	private FrostTrapManager() {
	}

	private static final class TrapState {
		private final ServerLevel level;
		private final Vec3 pos;
		private final long expiresAtTick;
		private final boolean fromPlayer;
		private final UUID ownerId;
		private final int casterLevel;

		private TrapState(ServerLevel level, Vec3 pos, long expiresAtTick, boolean fromPlayer, UUID ownerId, int casterLevel) {
			this.level = level;
			this.pos = pos;
			this.expiresAtTick = expiresAtTick;
			this.fromPlayer = fromPlayer;
			this.ownerId = ownerId;
			this.casterLevel = casterLevel;
		}
	}

	private static final class SlowState {
		private final LivingEntity entity;
		private final long expiresAtTick;

		private SlowState(LivingEntity entity, long expiresAtTick) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
		}
	}

	private static final class ChillState {
		private final LivingEntity entity;
		private long expiresAtTick;
		private SpellVfxEntity vfx;

		private ChillState(LivingEntity entity, long expiresAtTick, SpellVfxEntity vfx) {
			this.entity = entity;
			this.expiresAtTick = expiresAtTick;
			this.vfx = vfx;
		}
	}

	public static void place(LivingEntity caster) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		double y = findGroundY(level, caster.getX(), caster.getY(), caster.getZ());
		Vec3 pos = new Vec3(caster.getX(), y, caster.getZ());
		int casterLevel;
		if (caster instanceof ServerPlayer serverPlayer) {
			casterLevel = com.zeroday.aozhe.AozheLevelService.data(serverPlayer).level;
		} else if (caster instanceof net.minecraft.world.entity.Mob mob) {
			Integer stored = com.zeroday.aozhe.AozheAttachments.mobLevel(mob);
			casterLevel = stored != null ? stored : 1;
		} else {
			casterLevel = 1;
		}
		TRAPS.add(new TrapState(level, pos, now + TRAP_TICKS, caster instanceof Player, caster.getUUID(), casterLevel));
		if (caster instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.frost_trap.cast"));
		}
	}

	private static double findGroundY(ServerLevel level, double x, double startY, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		int top = (int) Math.floor(startY + 3.0);
		int bottom = (int) Math.floor(startY - 6.0);
		for (int y = top; y >= bottom; y--) {
			BlockPos pos = new BlockPos(bx, y, bz);
			if (!level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()) {
				return y + 1.0;
			}
		}
		return startY;
	}

	private static boolean isValidTarget(boolean fromPlayer, UUID ownerId, LivingEntity entity) {
		// 玩家法术：任何存活生物（含中立/模组生物）除施法者、创造/旁观玩家、盔甲架；怪物法术沿用玩家/村民规则
		return SpellTargeting.isValidSpellTarget(fromPlayer, ownerId, entity);
	}

	public static boolean isChilled(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		ChillState state = CHILLED.get(entity.getUUID());
		if (state == null || state.entity != entity) {
			return false;
		}
		return !(entity.level() instanceof ServerLevel level) || level.getServer().getTickCount() < state.expiresAtTick;
	}

	/** 冰霜效果：返回 0.70（吟唱速度 -30%），否则 1.0。 */
	public static double chantSpeedMultiplier(LivingEntity entity) {
		return isChilled(entity) ? CHILL_CHANT_SPEED_MULTIPLIER : 1.0;
	}

	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		// 陷阱到期/触发检查
		if (!TRAPS.isEmpty()) {
			for (TrapState trap : new ArrayList<>(TRAPS)) {
				if (now >= trap.expiresAtTick) {
					TRAPS.remove(trap);
					continue;
				}
				AABB box = new AABB(trap.pos.x - TRIGGER_RADIUS, trap.pos.y - 4.0, trap.pos.z - TRIGGER_RADIUS,
						trap.pos.x + TRIGGER_RADIUS, trap.pos.y + 6.0, trap.pos.z + TRIGGER_RADIUS);
				List<LivingEntity> nearby = trap.level.getEntitiesOfClass(LivingEntity.class, box,
						entity -> isValidTarget(trap.fromPlayer, trap.ownerId, entity)
								&& horizontalDistanceSq(entity, trap.pos) <= TRIGGER_RADIUS * TRIGGER_RADIUS
								&& Math.abs(entity.getY() - trap.pos.y) <= 5.0);
				if (!nearby.isEmpty()) {
					for (LivingEntity target : nearby) {
						applySlow(target, SLOW_TICKS, now);
						applyChill(target, CHILL_TICKS, now);
					}
					trap.level.playSound(null, trap.pos.x, trap.pos.y + 0.4, trap.pos.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 0.65F);
					trap.level.playSound(null, trap.pos.x, trap.pos.y + 0.4, trap.pos.z, SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
					trap.level.playSound(null, trap.pos.x, trap.pos.y + 0.4, trap.pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.2F);
					SpellVisuals.bladeHit(trap.level, trap.pos.add(0.0, 0.5, 0.0));
					SpellVisuals.frostBurst(trap.level, trap.pos.add(0.0, 0.1, 0.0));
					TRAPS.remove(trap);
				}
			}
		}
		// 80% 减速到期
		if (!SLOWED.isEmpty()) {
			for (Map.Entry<UUID, SlowState> entry : new ArrayList<>(SLOWED.entrySet())) {
				SlowState state = entry.getValue();
				if (state.entity == null || !state.entity.isAlive() || state.entity.isRemoved() || now >= state.expiresAtTick) {
					if (state.entity != null) {
						removeSlowModifier(state.entity);
					}
					SLOWED.remove(entry.getKey());
				}
			}
		}
		// 冰霜效果到期
		if (!CHILLED.isEmpty()) {
			for (Map.Entry<UUID, ChillState> entry : new ArrayList<>(CHILLED.entrySet())) {
				ChillState state = entry.getValue();
				if (state.entity == null || !state.entity.isAlive() || state.entity.isRemoved() || now >= state.expiresAtTick) {
					if (state.vfx != null && !state.vfx.isRemoved()) {
						state.vfx.discard();
					}
					CHILLED.remove(entry.getKey());
				}
			}
		}
	}

	/**
	 * 洞察之眼：扫描目标玩家附近 radius 格内、同维度的隐藏陷阱，对每个陷阱独立判定：
	 * 陷阱施法者等级 > 观察者等级时概率 higherChance，否则 normalChance。
	 * 判定成功的陷阱位置通过 S2C 包只发给该玩家显示（客户端本地标记，持续 durationTicks）。
	 * 返回成功显示的陷阱数量。
	 */
	public static int revealTraps(ServerPlayer viewer, double radius, double normalChance, double higherChance, int durationTicks) {
		return TrapRegistry.revealTraps(viewer, radius, normalChance, higherChance, durationTicks);
	}

	/** 以公共 AozheTrap 接口暴露内置冰霜陷阱快照，供 TrapRegistry 统一扫描。 */
	public static List<com.zeroday.aozhe.api.AozheTrap> snapshotHiddenTraps() {
		List<com.zeroday.aozhe.api.AozheTrap> result = new ArrayList<>();
		for (final TrapState trap : TRAPS) {
			result.add(new com.zeroday.aozhe.api.AozheTrap() {
				@Override
				public ServerLevel level() {
					return trap.level;
				}

				@Override
				public Vec3 position() {
					return trap.pos;
				}

				@Override
				public int casterLevel() {
					return trap.casterLevel;
				}

				@Override
				public long expiresAtGameTick() {
					return trap.expiresAtTick;
				}

				@Override
				public boolean isActive() {
					return TRAPS.contains(trap);
				}

				@Override
				public UUID casterId() {
					return trap.ownerId;
				}
			});
		}
		return result;
	}

	private static void applySlow(LivingEntity entity, int ticks, long now) {
		AttributeInstance instance = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (instance != null) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(SLOW_ID, SLOW_AMOUNT, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		SLOWED.put(entity.getUUID(), new SlowState(entity, now + ticks));
	}

	private static void removeSlowModifier(LivingEntity entity) {
		AttributeInstance instance = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (instance != null) {
			instance.removeModifier(SLOW_ID);
		}
	}

	private static void applyChill(LivingEntity entity, int ticks, long now) {
		ChillState existing = CHILLED.get(entity.getUUID());
		if (existing != null && existing.entity == entity) {
			existing.expiresAtTick = now + ticks;
			return;
		}
		if (existing != null && existing.vfx != null && !existing.vfx.isRemoved()) {
			existing.vfx.discard();
		}
		SpellVfxEntity vfx = null;
		if (entity.level() instanceof ServerLevel level) {
			vfx = new SpellVfxEntity(SpellVfxEntities.FROST_CHILL_VFX, level);
			vfx.setPos(entity.getX(), entity.getY(), entity.getZ());
			vfx.owner = entity.getUUID();
			vfx.ownerRef = entity;
			level.addFreshEntity(vfx);
		}
		CHILLED.put(entity.getUUID(), new ChillState(entity, now + ticks, vfx));
	}

	private static double horizontalDistanceSq(LivingEntity entity, Vec3 center) {
		double dx = entity.getX() - center.x;
		double dz = entity.getZ() - center.z;
		return dx * dx + dz * dz;
	}

	/** 服务器关闭清理：移除减速修饰符与冰霜特效，丢弃陷阱。 */
	public static void clearAll() {
		for (SlowState state : SLOWED.values()) {
			if (state.entity != null) {
				removeSlowModifier(state.entity);
			}
		}
		SLOWED.clear();
		for (ChillState state : CHILLED.values()) {
			if (state.vfx != null && !state.vfx.isRemoved()) {
				state.vfx.discard();
			}
		}
		CHILLED.clear();
		TRAPS.clear();
	}
}
