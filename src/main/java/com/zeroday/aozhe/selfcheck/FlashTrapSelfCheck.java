package com.zeroday.aozhe.selfcheck;

import com.mojang.authlib.GameProfile;
import com.zeroday.aozhe.entity.AozheNatureEntities;
import com.zeroday.aozhe.entity.NatureSpiritEntity;
import com.zeroday.aozhe.spell.FlashTrapManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 闪光陷阱归属自检：放置者绝不触发自己的陷阱，其他非创造玩家/生物进入范围必须被闪到。 */
public final class FlashTrapSelfCheck {
	private FlashTrapSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	private static ServerPlayer fakePlayer(ServerLevel level, String name) {
		return new ServerPlayer(level.getServer(), level,
				new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault());
	}

	public static AozheSelfCheck.Result run(CommandSourceStack source) {
		List<String> failures = new ArrayList<>();
		int[] total = {0};
		check(failures, total, FlashTrapManager.RADIUS == 3.0 && FlashTrapManager.BLIND_TICKS == 100,
				"flash trap radius 3 / blind 100 ticks constants");
		if (source.getLevel() instanceof ServerLevel level) {
			// ---- 玩家归属纯判定（不把假玩家加入世界，避免其 tick 需要网络连接）----
			ServerPlayer placer = fakePlayer(level, "ft_placer");
			ServerPlayer other = fakePlayer(level, "ft_other");
			check(failures, total, !FlashTrapManager.canTrigger(placer.getUUID(), true, placer),
					"flash trap placer must never be a trigger candidate for own trap");
			check(failures, total, FlashTrapManager.canTrigger(placer.getUUID(), true, other),
					"flash trap must trigger another non-creative player inside its radius");
			check(failures, total, !FlashTrapManager.canTrigger(other.getUUID(), true, other),
					"flash trap ownership follows the placer, not the other player");

			// ---- 真实世界 tick：用两个自然精灵验证放置者不触发、旁侧单位被闪 ----
			FlashTrapManager.clearAll();
			BlockPos spawn = level.getRespawnData().pos();
			level.getChunkAt(spawn);
			NatureSpiritEntity trapPlacer = new NatureSpiritEntity(AozheNatureEntities.NATURE_SPIRIT, level);
			NatureSpiritEntity bystander = new NatureSpiritEntity(AozheNatureEntities.NATURE_SPIRIT, level);
			trapPlacer.setPos(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
			Vec3 trapPos = FlashTrapManager.place(trapPlacer);
			check(failures, total, trapPos != null, "flash trap placement must return its position");
			if (trapPos != null) {
				trapPlacer.setPos(trapPos.x, trapPos.y, trapPos.z);
				bystander.setPos(trapPos.x + 1.5, trapPos.y, trapPos.z);
				boolean addedPlacer = level.addFreshEntity(trapPlacer);
				boolean addedBystander = level.addFreshEntity(bystander);
				FlashTrapManager.tick(level.getServer());
				boolean placerBlinded = FlashTrapManager.isBlinded(trapPlacer);
				boolean bystanderBlinded = FlashTrapManager.isBlinded(bystander);
				check(failures, total, addedPlacer && addedBystander && !placerBlinded && bystanderBlinded,
						"world tick: placer must stay unblinded while bystander inside radius is blinded (added="
								+ addedPlacer + "/" + addedBystander + " placerBlinded=" + placerBlinded
								+ " bystanderBlinded=" + bystanderBlinded + ")");
			}
			FlashTrapManager.clearAll();
			trapPlacer.discard();
			bystander.discard();
		}
		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
