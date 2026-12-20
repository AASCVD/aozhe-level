package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 暗影步（精良品质，不可升级 Lv.1）：吟唱 5.0 秒（100t），法力消耗为最大法力 10%，冷却 16 分钟（19200t）。
 * 向前方 12 格瞬移，落地后获得 5 秒隐身；隐身期间造成伤害立刻显形；隐身时仍能触发陷阱。
 */
public final class ShadowStepSpell implements Spell {
	public static final Identifier ID = AozheMod.id("shadow_step");

	@Override
	public Identifier id() {
		return ID;
	}

	@Override
	public double baseManaCost() {
		return 0.0;
	}

	@Override
	public double manaCostPercentOfMax() {
		return 10.0;
	}

	@Override
	public double baseChantTicks() {
		return 100.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 19200.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.FINE;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		Vec3 look = player.getViewVector(1.0F);
		boolean moved = ShadowStepManager.teleportForward(player, look.x, look.z);
		if (!moved) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.shadow_step.failed"), true);
			return;
		}
		ShadowStepManager.grantVanish(player, ShadowStepManager.VANISH_TICKS);
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.shadow_step.cast",
				ShadowStepManager.VANISH_TICKS / 20));
	}

	/** 强化怪物施放：朝目标方向瞬移并进入隐身。 */
	public static boolean castForMob(net.minecraft.world.entity.LivingEntity mob, double dirX, double dirZ) {
		if (!ShadowStepManager.teleportForward(mob, dirX, dirZ)) {
			return false;
		}
		ShadowStepManager.grantVanish(mob, ShadowStepManager.VANISH_TICKS);
		return true;
	}
}
