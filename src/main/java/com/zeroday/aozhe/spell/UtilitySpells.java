package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** 辅助功能法术合集：队伍增益、探索、建造与装备维护。 */
public final class UtilitySpells {
	public static final Identifier FEATHER_FALL_ID = AozheMod.id("feather_fall");
	public static final Identifier WATER_STRIDE_ID = AozheMod.id("water_stride");
	public static final Identifier CRAFTSMAN_BLESSING_ID = AozheMod.id("craftsman_blessing");
	public static final Identifier MENDING_RAIN_ID = AozheMod.id("mending_rain");
	public static final Identifier ORE_SENSE_ID = AozheMod.id("ore_sense");
	public static final Identifier ARCANE_SIGHT_ID = AozheMod.id("arcane_sight");

	private UtilitySpells() {
	}

	private static void forParty(ServerPlayer caster, double radius, java.util.function.Consumer<ServerPlayer> action) {
		if (!(caster.level() instanceof ServerLevel level)) return;
		action.accept(caster);
		for (ServerPlayer other : level.players()) {
			if (other == caster) continue;
			if (other.distanceToSqr(caster) <= radius * radius) action.accept(other);
		}
	}

	/** 羽落术：自身与附近队友获得缓降，防止探索/搭桥摔伤。 */
	public static final class FeatherFallSpell implements Spell {
		public static final Identifier ID = FEATHER_FALL_ID;
		@Override public Identifier id() { return ID; }
		@Override public double baseManaCost() { return 0.0; }
		@Override public double manaCostPercentOfMax() { return 3.0; }
		@Override public double baseChantTicks() { return 24.0; }
		@Override public double baseCooldownTicks() { return 1200.0; }
		@Override public WandQuality maxQuality() { return WandQuality.UNCOMMON; }
		@Override public boolean canBeMobCarried() { return false; }
		@Override public void execute(SpellCastContext context) {
			ServerPlayer player = context.player();
			int duration = 240;
			forParty(player, 8.0, p -> {
				p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, duration, 0, true, true));
				p.level().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 12, 0.5, 0.1, 0.5, 0.02);
			});
			if (player.level() instanceof ServerLevel level) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.5F, 1.4F);
			}
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.feather_fall.cast", duration / 20));
		}
	}

	/** 踏浪术：水下呼吸 + 海豚迅捷，辅助探索水域。 */
	public static final class WaterStrideSpell implements Spell {
		public static final Identifier ID = WATER_STRIDE_ID;
		@Override public Identifier id() { return ID; }
		@Override public double baseManaCost() { return 0.0; }
		@Override public double manaCostPercentOfMax() { return 5.0; }
		@Override public double baseChantTicks() { return 40.0; }
		@Override public double baseCooldownTicks() { return 2400.0; }
		@Override public WandQuality maxQuality() { return WandQuality.FINE; }
		@Override public boolean canBeMobCarried() { return false; }
		@Override public void execute(SpellCastContext context) {
			ServerPlayer player = context.player();
			forParty(player, 8.0, p -> {
				p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 900, 0, true, true));
				p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 300, 0, true, true));
				if (p.level() instanceof ServerLevel l) {
					l.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 0.6, p.getZ(), 20, 0.6, 0.3, 0.6, 0.1);
				}
			});
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.water_stride.cast", 45, 15));
		}
	}

	/** 工匠祝福：自身与附近队友获得急迫 II，加速挖掘与建造。 */
	public static final class CraftsmanBlessingSpell implements Spell {
		public static final Identifier ID = CRAFTSMAN_BLESSING_ID;
		@Override public Identifier id() { return ID; }
		@Override public double baseManaCost() { return 0.0; }
		@Override public double manaCostPercentOfMax() { return 4.0; }
		@Override public double baseChantTicks() { return 30.0; }
		@Override public double baseCooldownTicks() { return 1200.0; }
		@Override public WandQuality maxQuality() { return WandQuality.FINE; }
		@Override public boolean canBeMobCarried() { return false; }
		@Override public void execute(SpellCastContext context) {
			ServerPlayer player = context.player();
			forParty(player, 8.0, p -> {
				p.addEffect(new MobEffectInstance(MobEffects.HASTE, 900, 1, true, true));
				p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 0.8, p.getZ(), 16, 0.5, 0.5, 0.5, 0.02);
			});
			if (player.level() instanceof ServerLevel level) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.35F, 1.5F);
			}
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.craftsman_blessing.cast", 45));
		}
	}

	/** 修复之雨：修复自身穿戴的盔甲与主副手可耐久工具/武器，每件恢复10%最大耐久。 */
	public static final class MendingRainSpell implements Spell {
		public static final Identifier ID = MENDING_RAIN_ID;
		@Override public Identifier id() { return ID; }
		@Override public double baseManaCost() { return 0.0; }
		@Override public double manaCostPercentOfMax() { return 10.0; }
		@Override public double baseChantTicks() { return 80.0; }
		@Override public double baseCooldownTicks() { return 12000.0; }
		@Override public WandQuality maxQuality() { return WandQuality.FINE; }
		@Override public boolean canBeMobCarried() { return false; }
		@Override public void execute(SpellCastContext context) {
			ServerPlayer player = context.player();
			int repaired = 0;
			int restoredTotal = 0;
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
					EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
			for (EquipmentSlot slot : slots) {
				ItemStack stack = player.getItemBySlot(slot);
				if (stack.isEmpty() || !stack.isDamageableItem() || stack.getDamageValue() <= 0) continue;
				int restore = Math.max(1, (int) Math.ceil(stack.getMaxDamage() * 0.03));
				int before = stack.getDamageValue();
				stack.setDamageValue(Math.max(0, before - restore));
				restoredTotal += before - stack.getDamageValue();
				repaired++;
			}
			if (player.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.8, 0.8, 0.8, 0.4);
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5F, 1.2F);
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.6F);
			}
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.mending_rain.cast", repaired, restoredTotal));
		}
	}

	/** 矿脉感知：扫描身边12格内矿石并向玩家高亮标记，提示最近矿石位置。 */
	public static final class OreSenseSpell implements Spell {
		public static final Identifier ID = ORE_SENSE_ID;
		public static final int RADIUS = 8;
		@Override public Identifier id() { return ID; }
		@Override public double baseManaCost() { return 0.0; }
		@Override public double manaCostPercentOfMax() { return 8.0; }
		@Override public double baseChantTicks() { return 60.0; }
		@Override public double baseCooldownTicks() { return 6000.0; }
		@Override public WandQuality maxQuality() { return WandQuality.UNCOMMON; }
		@Override public boolean canBeMobCarried() { return false; }
		@Override public void execute(SpellCastContext context) {
			ServerPlayer player = context.player();
			if (!(player.level() instanceof ServerLevel level)) return;
			BlockPos center = player.blockPosition();
			int found = 0;
			BlockPos nearest = null;
			double nearestDist = Double.MAX_VALUE;
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, -RADIUS, -RADIUS), center.offset(RADIUS, RADIUS, RADIUS))) {
				var state = level.getBlockState(pos);
				if (state.isAir()) continue;
				Identifier blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
				String path = blockId.getPath();
				if (!path.contains("ore")) continue;
				found++;
				if (found <= 96) {
					level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.15, 0.15, 0.15, 0.01);
				}
				double d = pos.distSqr(center);
				if (d < nearestDist) { nearestDist = d; nearest = pos.immutable(); }
			}
			if (nearest != null) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 1.3F);
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.ore_sense.cast", found,
						nearest.getX(), nearest.getY(), nearest.getZ()));
			} else {
				player.sendSystemMessage(Component.translatable("message.aozhe.spell.ore_sense.none"));
			}
		}
	}

	/** 灵视术：自身与队友夜视，并让附近16格生物发光便于定位。 */
	public static final class ArcaneSightSpell implements Spell {
		public static final Identifier ID = ARCANE_SIGHT_ID;
		@Override public Identifier id() { return ID; }
		@Override public double baseManaCost() { return 0.0; }
		@Override public double manaCostPercentOfMax() { return 5.0; }
		@Override public double baseChantTicks() { return 40.0; }
		@Override public double baseCooldownTicks() { return 2400.0; }
		@Override public WandQuality maxQuality() { return WandQuality.FINE; }
		@Override public boolean canBeMobCarried() { return false; }
		@Override public void execute(SpellCastContext context) {
			ServerPlayer player = context.player();
			if (!(player.level() instanceof ServerLevel level)) return;
			forParty(player, 8.0, p -> p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, true, true)));
			int marked = 0;
			for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(16.0))) {
				if (entity == player || entity instanceof ServerPlayer) continue;
				entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, true, false));
				marked++;
			}
			level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.5, player.getZ(), 30, 3.0, 2.0, 3.0, 0.05);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.35F, 1.7F);
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.arcane_sight.cast", marked));
		}
	}
}
