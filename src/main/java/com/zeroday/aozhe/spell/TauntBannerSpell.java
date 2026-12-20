package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.entity.AozheBannerEntities;
import com.zeroday.aozhe.entity.AozheTauntBannerEntity;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * 嘲讽旗（优秀品质，不可升级 Lv.1）：吟唱 4.8 秒（96t），法力消耗为最大法力 7%，冷却 12 分钟（14400t）。
 * 在脚下放置嘲讽旗 30 秒（600t），吸引 15 格内敌对怪物仇恨；旗子被击破时对周围 5 格造成 20 点范围伤害。
 */
public final class TauntBannerSpell implements Spell {
	public static final Identifier ID = AozheMod.id("taunt_banner");
	public static final int DURATION_TICKS = 600;
	public static final double BASE_BREAK_DAMAGE = 20.0;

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
		return 7.0;
	}

	@Override
	public double baseChantTicks() {
		return 96.0;
	}

	@Override
	public double baseCooldownTicks() {
		return 14400.0;
	}

	@Override
	public WandQuality maxQuality() {
		return WandQuality.UNCOMMON;
	}

	@Override
	public int maxLevel() {
		return 1;
	}

	@Override
	public void execute(SpellCastContext context) {
		ServerPlayer player = context.player();
		double runtimeDamage = context.runtime() != null ? context.runtime().damageMultiplier() : 1.0;
		double flatSpellBonus = context.runtime() != null ? context.runtime().flatDamageBonus() : 0.0;
		double breakDamage = BASE_BREAK_DAMAGE * (1.0 + context.spellPowerPercent() / 100.0) * runtimeDamage + flatSpellBonus;
		AozheTauntBannerEntity banner = place(player, player, true, breakDamage);
		if (banner == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.taunt_banner.failed"), true);
			return;
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.taunt_banner.cast",
				DURATION_TICKS / 20, WandServiceFmt.fmt(breakDamage)));
	}

	public static AozheTauntBannerEntity place(LivingEntity caster, LivingEntity ownerRef, boolean fromPlayer, double breakDamage) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return null;
		}
		double y = findGroundY(level, caster.getX(), caster.getY(), caster.getZ());
		AozheTauntBannerEntity banner = new AozheTauntBannerEntity(AozheBannerEntities.TAUNT_BANNER, level);
		banner.setPos(caster.getX(), y, caster.getZ());
		banner.setYRot(caster.getYRot());
		banner.configure(caster.getUUID(), ownerRef, fromPlayer, breakDamage, DURATION_TICKS);
		level.addFreshEntity(banner);
		level.playSound(null, caster.getX(), y + 0.8, caster.getZ(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.PLAYERS, 1.0F, 0.85F);
		level.playSound(null, caster.getX(), y + 0.8, caster.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.55F, 1.1F);
		return banner;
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
}
