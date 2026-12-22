package com.zeroday.aozhe;

import com.zeroday.aozhe.spell.NatureOrbManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.zeroday.aozhe.spell.SpellCastManager;
import com.zeroday.aozhe.spell.FlashTrapManager;
import com.zeroday.aozhe.spell.HolyCannonManager;
import com.zeroday.aozhe.spell.HolyBlessingManager;
import com.zeroday.aozhe.spell.SpecialAttrEngine;
import com.zeroday.aozhe.mob.EnhancedMobManager;
import com.zeroday.aozhe.spell.PaladinShieldManager;
import com.zeroday.aozhe.spell.IceHammerManager;
import com.zeroday.aozhe.spell.VineFieldManager;
import com.zeroday.aozhe.spell.ThornsSkinManager;
import com.zeroday.aozhe.spell.WindStepManager;
import com.zeroday.aozhe.spell.FireOilManager;
import com.zeroday.aozhe.spell.StoneWallManager;
import com.zeroday.aozhe.spell.FrostTrapManager;
import com.zeroday.aozhe.spell.ThunderSpearManager;
import com.zeroday.aozhe.spell.MirrorShieldManager;
import com.zeroday.aozhe.spell.FrostArmorManager;
import com.zeroday.aozhe.spell.ShadowStepManager;
import com.zeroday.aozhe.spell.FallingIceManager;
import com.zeroday.aozhe.spell.ArcaneFlightManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/** 事件接线：击杀/死亡、登录/重生、怪物加载定级、挖矿经验。 */
public final class AozheEvents {
	/** 当前线程正在执行 dropAllDeathLoot 的生物栈：掉落物 ENTITY_LOAD 同步读取，避免多人/AOE 近邻掉落错配。 */
	private static final ThreadLocal<java.util.ArrayDeque<LivingEntity>> DROP_SOURCE =
			ThreadLocal.withInitial(java.util.ArrayDeque::new);

	public static void pushDropSource(LivingEntity source) {
		if (source != null) {
			DROP_SOURCE.get().addLast(source);
		}
	}

	public static void popDropSource() {
		java.util.ArrayDeque<LivingEntity> stack = DROP_SOURCE.get();
		if (!stack.isEmpty()) {
			stack.removeLast();
		}
		if (stack.isEmpty()) {
			DROP_SOURCE.remove();
		}
	}

	public static LivingEntity currentDropSource() {
		java.util.ArrayDeque<LivingEntity> stack = DROP_SOURCE.get();
		return stack.isEmpty() ? null : stack.peekLast();
	}

	/** 在死亡掉落调用 spawnAtLocation(ServerLevel, ItemStack) 创建 ItemEntity 之前直接改写物品堆数据。 */
	public static void prepareMobDropStack(ServerLevel level, LivingEntity source, net.minecraft.world.item.ItemStack stack) {
		if (level == null || source == null || stack == null || stack.isEmpty()) {
			return;
		}
		int mobLevel = 1;
		if (source instanceof Mob mob) {
			Integer stored = AozheMobLeveling.getLevel(mob);
			if (stored != null && stored > 0) {
				mobLevel = stored;
			}
		}
		if (com.zeroday.aozhe.melee.MeleeWeaponSystem.isMeleeWeapon(stack)
				&& !com.zeroday.aozhe.melee.MeleeWeaponSystem.isInitialized(stack)) {
			com.zeroday.aozhe.melee.MeleeWeaponData data = com.zeroday.aozhe.melee.MeleeWeaponSystem.rollData(
					level.getRandom(), mobLevel, com.zeroday.aozhe.melee.MeleeWeaponSystem.nativeElement(stack),
					com.zeroday.aozhe.melee.MeleeWeaponSystem.canGainInnateElement(stack));
			data.save(stack);
			com.zeroday.aozhe.melee.MeleeWeaponSystem.applyAttributes(stack);
			com.zeroday.aozhe.api.AozheWeaponApi.rollCustomAffixes(stack,
					com.zeroday.aozhe.api.AozheWeaponApi.AffixPool.MELEE, data.quality.ordinal(), level.getRandom());
		}
		if (com.zeroday.aozhe.armor.ArmorQualitySystem.isArmor(stack)
				&& !com.zeroday.aozhe.armor.ArmorQualitySystem.isInitialized(stack)) {
			com.zeroday.aozhe.armor.ArmorQualitySystem.rollAndSave(stack, level.getRandom(), mobLevel);
		}
	}

	private AozheEvents() {
	}

	public static void register() {
		com.zeroday.aozhe.loot.ChestLootManager.init();
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			com.zeroday.aozhe.spell.StoneWallManager.clearAll();
			com.zeroday.aozhe.spell.FrostTrapManager.clearAll();
			ThunderSpearManager.clearAll();
			MirrorShieldManager.clearAll();
			FlashTrapManager.clearAll();
			HolyCannonManager.clearAll();
			HolyBlessingManager.clearAll();
			FrostArmorManager.clearAll();
			ShadowStepManager.clearAll();
			FallingIceManager.clearAll();
			NatureOrbManager.clearAll();
			com.zeroday.aozhe.spell.ArcaneOrbManager.clearAll();
			com.zeroday.aozhe.spell.NatureDomainManager.clearAll();
			ArcaneFlightManager.clearAll();
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(AozheEvents::afterDeath);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, amount, baseAmount, blocked) -> {
			if (entity instanceof ServerPlayer serverPlayer) {
				SpecialAttrEngine.onPlayerDamaged(serverPlayer);
				com.zeroday.aozhe.armor.ArmorQualitySystem.onPlayerHurt(serverPlayer, source);
			}
			ThornsSkinManager.onDamageTaken(entity, source, amount);
			WindStepManager.onDamageTaken(entity, source);
			MirrorShieldManager.onDamageTaken(entity, source, amount);
			FrostArmorManager.onDamageTaken(entity, source, amount);
			if (!blocked && entity.level() instanceof ServerLevel hitLevel) {
				com.zeroday.aozhe.melee.MeleeAffixRuntime.onPlayerHurt(entity, source, hitLevel);
			}
			if (!blocked && entity != source.getEntity() && source.getDirectEntity() == source.getEntity()
					&& source.is(net.minecraft.tags.DamageTypeTags.IS_PLAYER_ATTACK)
					&& source.getEntity() instanceof ServerPlayer attacker
					&& attacker.getMainHandItem().getItem() instanceof com.zeroday.aozhe.item.NatureSwordItem) {
				com.zeroday.aozhe.item.NatureSwordItem.rollHealOnHit(attacker);
			}
			if (!blocked && entity != source.getEntity() && source.getDirectEntity() == source.getEntity()
					&& source.is(net.minecraft.tags.DamageTypeTags.IS_PLAYER_ATTACK)
					&& source.getEntity() instanceof ServerPlayer attacker
					&& attacker.getMainHandItem().getItem() instanceof com.zeroday.aozhe.item.GiantBullSwordItem) {
				com.zeroday.aozhe.item.GiantBullSwordItem.rollStrengthOnHit(attacker);
			}
			if (!blocked && entity != source.getEntity() && source.getDirectEntity() == source.getEntity()
					&& source.is(net.minecraft.tags.DamageTypeTags.IS_PLAYER_ATTACK)
					&& source.getEntity() instanceof ServerPlayer attacker
					&& com.zeroday.aozhe.melee.MeleeWeaponSystem.isMeleeWeapon(attacker.getMainHandItem())) {
				com.zeroday.aozhe.melee.MeleeAffixRuntime.onHit(attacker, entity, attacker.getMainHandItem(),
						Math.max(amount, baseAmount), source);
			}
			if (entity != source.getEntity() && source.getEntity() instanceof ServerPlayer attacker
					&& ShadowStepManager.isShadowInvisible(attacker)) {
				ShadowStepManager.reveal(attacker, true);
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			AozheLevelService.applyAttributes(newPlayer);
			AozheLevelService.sync(newPlayer);
			SpellCastManager.syncCooldowns(newPlayer);
			com.zeroday.aozhe.network.WandPayloads.syncSelectedSlot(newPlayer);
			// 重生时原版会重置属性/生命；下一tick数据复制完成后再次确保奥者生命上限与满血生效
			if (newPlayer.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
				serverLevel.getServer().execute(() -> {
					if (newPlayer.isAlive()) {
						AozheLevelService.applyAttributes(newPlayer);
						newPlayer.setHealth(newPlayer.getMaxHealth());
						AozheLevelService.sync(newPlayer);
					}
				});
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			AozheLevelService.initializePlayer(handler.player);
			SpellCastManager.restoreCooldowns(handler.player);
			SpellCastManager.syncCooldowns(handler.player);
			com.zeroday.aozhe.network.WandPayloads.syncSelectedSlot(handler.player);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SpellCastManager.onPlayerLeave(handler.player);
			ArcaneFlightManager.onPlayerLeave(handler.player);
			SpecialAttrEngine.onPlayerLeave(handler.player.getUUID());
			com.zeroday.aozhe.armor.ArmorQualitySystem.onPlayerLeave(handler.player.getUUID());
			HolyCannonManager.onPlayerLeave(handler.player.getUUID());
			com.zeroday.aozhe.spell.ArcaneOrbManager.onPlayerLeave(handler.player.getUUID());
			com.zeroday.aozhe.spell.NatureDomainManager.onPlayerLeave(handler.player.getUUID());
			com.zeroday.aozhe.guild.GuildMedals.onPlayerLeave(handler.player);
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			// 领地内不生成怪物：敌对怪物（核心自身除外）在公会领地内加载时直接移除
			if (entity instanceof net.minecraft.world.entity.monster.Enemy
					&& !(entity instanceof com.zeroday.aozhe.entity.GuildCoreEntity)
					&& com.zeroday.aozhe.guild.GuildManager.getGuildAt(world, entity.getX(), entity.getZ()) != null) {
				entity.discard();
				return;
			}
			if (entity instanceof Mob mob && !(entity instanceof com.zeroday.aozhe.entity.GuildCoreEntity)
					&& !(entity instanceof com.zeroday.aozhe.entity.NatureSpiritEntity)
					&& !(entity instanceof com.zeroday.aozhe.entity.TestDummyEntity)) {
				String dimension = world.dimension().identifier().toString();
				if (AozheConfig.get().mobLevel.dimensions.contains(dimension)) {
					Integer stored = AozheAttachments.mobLevel(mob);
					if (stored == null) {
						AozheMobLeveling.assignLevel(mob, world);
					} else {
						AozheMobLeveling.ensureStats(mob, world, stored, false);
					}
					EnhancedMobManager.sanitize(mob);
					EnhancedMobManager.tryEnhanceOnSpawn(mob, world);
				}
			}
			if (entity instanceof com.zeroday.aozhe.entity.IceDemonEntity iceDemon) {
				iceDemon.ensureIceWand(world.getRandom());
			}
		});
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
			if (world instanceof ServerLevel && player instanceof ServerPlayer serverPlayer) {
				awardMiningXp(serverPlayer, state);
			}
		});
		// 周期性补发同步快照，保证客户端 HUD 一定拿到最新等级/经验/法力（2 秒一次，数据量很小）
		ServerTickEvents.END_SERVER_TICK.register(com.zeroday.aozhe.melee.MeleeAffixRuntime::tick);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				for (ServerPlayer online : server.getPlayerList().getPlayers()) {
					AozheLevelService.ensureAttributes(online);
				}
			}
			SpellCastManager.tick(server);
			DROP_SOURCE.remove();
			SpecialAttrEngine.tick(server);
			EnhancedMobManager.tick(server);
			PaladinShieldManager.tick(server);
			IceHammerManager.tick(server);
			VineFieldManager.tick(server);
			ThornsSkinManager.tick(server);
			WindStepManager.tick(server);
			FireOilManager.tick(server);
			StoneWallManager.tick(server);
			FrostTrapManager.tick(server);
			ThunderSpearManager.tick(server);
			MirrorShieldManager.tick(server);
			FrostArmorManager.tick(server);
			ShadowStepManager.tick(server);
			FallingIceManager.tick(server);
			FlashTrapManager.tick(server);
			HolyCannonManager.tick(server);
			HolyBlessingManager.tick(server);
			NatureOrbManager.tick(server);
			com.zeroday.aozhe.spell.ArcaneOrbManager.tick(server);
			com.zeroday.aozhe.spell.NatureDomainManager.tick(server);
			ArcaneFlightManager.tick(server);
			int tick = server.getTickCount();
			// 每秒按所在位置奥法浓度恢复法力（仅在未满时）
			if (tick % 20 == 0) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (player.isDeadOrDying()) {
						continue;
					}
					AozhePlayerData data = AozheLevelService.data(player);
					if (data.mana < AozheLevelService.maxMana(data)) {
						double concentration = ArcaneConcentration.at(player.level(), player.getX(), player.getZ());
						double regen = ArcaneConcentration.manaRegenPerSecond(concentration)
								* com.zeroday.aozhe.guild.GuildManager.manaRegenMultiplier(player)
								* HolyCannonManager.manaRegenFactor(player);
						if (regen > 0.0) {
							AozheLevelService.addMana(player, regen);
						}
					}
				}
			}
			if (tick % 40 == 0) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					AozheLevelService.sync(player);
				}
			}
		});
	}

	private static void afterDeath(LivingEntity entity, DamageSource source) {
		if (!(entity.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		com.zeroday.aozhe.melee.MeleeAffixRuntime.onKill(entity, source, serverLevel);
		initializeMobDrops(serverLevel, entity);
		EnhancedMobManager.onDeath(entity, serverLevel);
		Player killer = resolveKiller(entity, source);
		if (entity instanceof ServerPlayer victim) {
			ArcaneFlightManager.onPlayerDeath(victim);
			int victimLevelBefore = AozheLevelService.data(victim).level;
			if (killer instanceof ServerPlayer serverKiller && serverKiller != victim) {
				AozheConfig.PvpCfg pvp = AozheConfig.get().pvp;
				double multiplier = AozheLevelService.pvpXpMultiplier(serverKiller, victim.getUUID(), System.currentTimeMillis());
				double xp = victimLevelBefore * pvp.xpPerVictimLevel * multiplier;
				if (xp > 0.0) {
					AozheLevelService.addExp(serverKiller, xp);
				}
			}
			// 玩家自身死亡：等级 −2（最低 0），保留当前经验进度
			AozheLevelService.addLevels(victim, -AozheConfig.get().pvp.deathLevelLoss);
		} else if (entity instanceof Mob mob) {
			if (killer instanceof ServerPlayer serverKiller) {
				int mobLevel = AozheMobLeveling.getOrAssignLevel(mob, serverLevel);
				double xp = AozheMobLeveling.computeKillXp(mob, mobLevel);
				xp *= SpecialAttrEngine.consumeSpellKillXpMultiplier(entity);
				xp *= com.zeroday.aozhe.api.AozheMobApi.getKillXpMultiplier(mob.getType());
				if (xp > 0.0) {
					AozheLevelService.addExp(serverKiller, xp);
				}
				com.zeroday.aozhe.entity.AozheOrbEntities.onHighManaMobKilled(serverLevel, mob, mobLevel);
				com.zeroday.aozhe.api.AozheEventApi.fireKill(serverKiller, entity, mobLevel, xp);
			}
		}
	}

	private static Player resolveKiller(LivingEntity victim, DamageSource source) {
		if (source.getEntity() instanceof Player player) {
			return player;
		}
		if (victim.getKillCredit() instanceof Player player) {
			return player;
		}
		return null;
	}

	/**
	 * 生物死亡掉落的未初始化装备按该生物等级生成：近战武器走 initializeDropWeapon，盔甲按 rollAndSave(sourceLevel=mobLevel)。
	 * 必须在掉落物ItemEntity生成后执行；仅处理刚掉落的物品(年龄<=2t)且跳过已初始化装备。
	 */
	private static void initializeMobDrops(ServerLevel level, LivingEntity victim) {
		int mobLevel = 1;
		if (victim instanceof Mob mob) {
			Integer stored = AozheMobLeveling.getLevel(mob);
			if (stored != null && stored > 0) {
				mobLevel = stored;
			}
		}
		var box = victim.getBoundingBox().inflate(3.5, 2.0, 3.5);
		for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(
				net.minecraft.world.entity.item.ItemEntity.class, box,
				item -> item.isAlive() && item.getAge() <= 2)) {
			net.minecraft.world.item.ItemStack stack = item.getItem();
			if (stack.isEmpty()) {
				continue;
			}
			if (com.zeroday.aozhe.melee.MeleeWeaponSystem.isMeleeWeapon(stack)
					&& !com.zeroday.aozhe.melee.MeleeWeaponSystem.isInitialized(stack)) {
				com.zeroday.aozhe.melee.MeleeWeaponSystem.initializeDropWeapon(level, victim, stack, level.getRandom());
			}
			if (com.zeroday.aozhe.armor.ArmorQualitySystem.isArmor(stack)
					&& !com.zeroday.aozhe.armor.ArmorQualitySystem.isInitialized(stack)) {
				com.zeroday.aozhe.armor.ArmorQualitySystem.rollAndSave(stack, level.getRandom(), mobLevel);
			}
		}
	}

	private static void awardMiningXp(ServerPlayer player, BlockState state) {
		Identifier blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		// 魔法矿（秘石矿/裂石矿及其深板岩变种）改为掉落法力粒子球与法力经验球，不再直接给奥者经验
		if (isMagicOre(blockId.toString())) {
			return;
		}
		Double xp = AozheConfig.get().miningXp.get(blockId.toString());
		if (xp != null && xp > 0.0) {
			AozheLevelService.addExp(player, xp);
		}
	}

	private static boolean isMagicOre(String blockId) {
		return "aozhe:aether_ore".equals(blockId) || "aozhe:deepslate_aether_ore".equals(blockId)
				|| "aozhe:fracture_ore".equals(blockId) || "aozhe:deepslate_fracture_ore".equals(blockId);
	}
}
