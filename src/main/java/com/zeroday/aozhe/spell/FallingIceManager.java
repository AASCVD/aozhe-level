package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 落冰延时调度：按 tick 到期在目标当前位置生成 FALLING_ICE_VFX（服务端在下降砸地 tick 结算范围伤害）。
 */
public final class FallingIceManager {
	private static final List<PendingFall> PENDING = new ArrayList<>();

	private FallingIceManager() {
	}

	private static final class PendingFall {
		private final ServerLevel level;
		private final LivingEntity target;
		private final LivingEntity owner;
		private final UUID ownerId;
		private final boolean fromPlayer;
		private final double flatDamage;
		private final double percentDamage;
		private final CastRuntime runtime;
		private final long dueTick;

		private PendingFall(ServerLevel level, LivingEntity target, LivingEntity owner, UUID ownerId, boolean fromPlayer,
				double flatDamage, double percentDamage, CastRuntime runtime, long dueTick) {
			this.level = level;
			this.target = target;
			this.owner = owner;
			this.ownerId = ownerId;
			this.fromPlayer = fromPlayer;
			this.flatDamage = flatDamage;
			this.percentDamage = percentDamage;
			this.runtime = runtime;
			this.dueTick = dueTick;
		}
	}

	public static void schedule(ServerLevel level, LivingEntity owner, LivingEntity target, boolean fromPlayer,
			double flatDamage, double percentDamage, CastRuntime runtime, long delayTicks) {
		long now = level.getServer().getTickCount();
		PENDING.add(new PendingFall(level, target, owner, owner != null ? owner.getUUID() : null, fromPlayer,
				Math.max(1.0, flatDamage), Math.max(0.0, percentDamage), runtime, now + Math.max(0L, delayTicks)));
	}

	public static void tick(MinecraftServer server) {
		if (PENDING.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (PendingFall fall : new ArrayList<>(PENDING)) {
			if (now < fall.dueTick) {
				continue;
			}
			PENDING.remove(fall);
			LivingEntity target = fall.target;
			if (target == null || !target.isAlive() || target.isRemoved() || target.level() != fall.level) {
				continue;
			}
			SpellVfxEntity vfx = new SpellVfxEntity(SpellVfxEntities.FALLING_ICE_VFX, fall.level);
			vfx.setPos(target.getX(), target.getY(), target.getZ());
			vfx.damage = fall.flatDamage;
			vfx.secondaryDamage = fall.percentDamage;
			vfx.owner = fall.ownerId;
			vfx.ownerRef = fall.owner;
			vfx.castRuntime = fall.runtime;
			vfx.vfxStyle = fall.fromPlayer ? 1 : 0;
			fall.level.addFreshEntity(vfx);
		}
	}

	public static void clearAll() {
		PENDING.clear();
	}
}
