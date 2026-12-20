package com.zeroday.aozhe.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 石墙法术运行时管理：在施法者周围随机位置生成 6 段临时石砖墙（每段 3 格长 × 2 格高，只替换空气），
 * 持续指定 tick（基础 15 秒=300t）后恢复原状；若期间被玩家破坏/替换则不覆盖玩家改动。
 */
public final class StoneWallManager {
	public static final int WALL_COUNT = 6;
	public static final int WALL_LENGTH = 3;
	public static final int WALL_HEIGHT = 2;
	public static final double MIN_RADIUS = 3.5;
	public static final double MAX_RADIUS = 6.5;
	public static final int BASE_DURATION_TICKS = 300;
	public static final int MAX_DURATION_TICKS = 1200;

	private static final List<WallState> WALLS = new ArrayList<>();

	private StoneWallManager() {
	}

	private static final class PlacedBlock {
		private final BlockPos pos;
		private final BlockState placed;
		private final BlockState original;

		private PlacedBlock(BlockPos pos, BlockState placed, BlockState original) {
			this.pos = pos;
			this.placed = placed;
			this.original = original;
		}
	}

	private static final class WallState {
		private final ServerLevel level;
		private final long expireTick;
		private final List<PlacedBlock> blocks;

		private WallState(ServerLevel level, long expireTick, List<PlacedBlock> blocks) {
			this.level = level;
			this.expireTick = expireTick;
			this.blocks = blocks;
		}
	}

	public static void cast(LivingEntity caster, int durationTicks) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getServer().getTickCount();
		RandomSource random = level.getRandom();
		BlockState wallState = Blocks.STONE_BRICKS.defaultBlockState();
		List<PlacedBlock> placed = new ArrayList<>();
		Set<BlockPos> occupied = new HashSet<>();
		double baseAngle = random.nextDouble() * Math.PI * 2.0;
		int made = 0;
		for (int i = 0; i < WALL_COUNT; i++) {
			boolean built = false;
			for (int attempt = 0; attempt < 6 && !built; attempt++) {
				double angle = baseAngle + i * (Math.PI * 2.0 / WALL_COUNT) + (random.nextDouble() - 0.5) * 0.7;
				double radius = MIN_RADIUS + random.nextDouble() * (MAX_RADIUS - MIN_RADIUS);
				double cx = caster.getX() + Math.cos(angle) * radius;
				double cz = caster.getZ() + Math.sin(angle) * radius;
				double tx = -Math.sin(angle);
				double tz = Math.cos(angle);
				int cy = findGroundY(level, cx, caster.getY(), cz);
				if (cy == Integer.MIN_VALUE) {
					continue;
				}
				List<BlockPos> columns = new ArrayList<>();
				boolean valid = true;
				for (int d = -(WALL_LENGTH / 2); d <= WALL_LENGTH / 2 && valid; d++) {
					int bx = (int) Math.floor(cx + tx * d);
					int bz = (int) Math.floor(cz + tz * d);
					for (int h = 0; h < WALL_HEIGHT; h++) {
						BlockPos pos = new BlockPos(bx, cy + h, bz);
						BlockState existing = level.getBlockState(pos);
						if (!existing.isAir() || occupied.contains(pos)) {
							valid = false;
							break;
						}
					}
					if (valid) {
						BlockState below = level.getBlockState(new BlockPos(bx, cy - 1, bz));
						if (below.isAir() || !below.getFluidState().isEmpty()) {
							valid = false;
						}
					}
					if (valid) {
						columns.add(new BlockPos(bx, cy, bz));
					}
				}
				if (!valid) {
					continue;
				}
				for (BlockPos column : columns) {
					for (int h = 0; h < WALL_HEIGHT; h++) {
						BlockPos pos = column.above(h);
						BlockState original = level.getBlockState(pos);
						if (!original.isAir()) {
							continue;
						}
						if (level.setBlock(pos, wallState, 3)) {
							placed.add(new PlacedBlock(pos.immutable(), wallState, original));
							occupied.add(pos.immutable());
						}
					}
				}
				level.playSound(null, cx, cy + 0.5, cz, SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.6F, 0.9F);
				SpellVisuals.stoneWallBurst(level, new net.minecraft.world.phys.Vec3(cx, cy + 0.1, cz));
				built = true;
				made++;
			}
			if (!built) {
				// 少数位置被地形阻挡时继续下一个角度尝试
				continue;
			}
		}
		if (!placed.isEmpty()) {
			int ticks = Math.max(20, Math.min(MAX_DURATION_TICKS, durationTicks));
			WALLS.add(new WallState(level, now + ticks, placed));
		}
	}

	private static int findGroundY(ServerLevel level, double x, double startY, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		int top = (int) Math.floor(startY + 4.0);
		int bottom = (int) Math.floor(startY - 8.0);
		for (int y = top; y >= bottom; y--) {
			BlockPos pos = new BlockPos(bx, y, bz);
			BlockState state = level.getBlockState(pos);
			if (!state.isAir() && state.getFluidState().isEmpty()) {
				return y + 1;
			}
		}
		return Integer.MIN_VALUE;
	}

	public static void tick(net.minecraft.server.MinecraftServer server) {
		if (WALLS.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		for (WallState wall : new ArrayList<>(WALLS)) {
			if (now >= wall.expireTick) {
				restore(wall);
				WALLS.remove(wall);
			}
		}
	}

	/** 服务器关闭/清理时把尚未到期的石墙恢复原状，避免残留。 */
	public static void clearAll() {
		for (WallState wall : new ArrayList<>(WALLS)) {
			restore(wall);
		}
		WALLS.clear();
	}

	private static void restore(WallState wall) {
		for (int i = wall.blocks.size() - 1; i >= 0; i--) {
			PlacedBlock block = wall.blocks.get(i);
			if (wall.level.getBlockState(block.pos).equals(block.placed)) {
				wall.level.setBlock(block.pos, block.original, 3);
			}
		}
	}
}
