package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandSpecialAttr;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 法术施放管理：吟唱队列、冷却、剑刃飞行体。
 * 法术槽施放：法力消耗 -10%、吟唱速度 +20%（独立乘区）；G 键法术界面施放不吃法术槽加成。
 */
public final class SpellCastManager {
	private static final Map<UUID, ActiveCast> ACTIVE = new HashMap<>();
	private static final Map<UUID, Map<Identifier, Long>> COOLDOWNS = new HashMap<>();
	/** 正在通过 G 界面/API 吟唱的玩家：服务端让其保持物品使用（拉弓）状态，期间忽略普通充能/松开逻辑。 */
	private static final java.util.Set<UUID> UI_CHANTING = java.util.concurrent.ConcurrentHashMap.newKeySet();

	public static boolean isUiChanting(ServerPlayer player) {
		return player != null && UI_CHANTING.contains(player.getUUID());
	}
	private static final double BLADE_DAMAGE_CAP = 15_000_000_000.0;

	private SpellCastManager() {
	}

	private static final class ActiveCast {
		private final UUID playerId;
		private final Identifier spellId;
		private final long finishTick;
		private final int wandLevel;
		private final double spellPowerPercent;
		private final double healBonus;
		private final double bladeBonus;
		private final CastRuntime runtime;

		private ActiveCast(UUID playerId, Identifier spellId, long finishTick, int wandLevel, double spellPowerPercent, double healBonus, double bladeBonus, CastRuntime runtime) {
			this.playerId = playerId;
			this.spellId = spellId;
			this.finishTick = finishTick;
			this.wandLevel = wandLevel;
			this.spellPowerPercent = spellPowerPercent;
			this.healBonus = healBonus;
			this.bladeBonus = bladeBonus;
			this.runtime = runtime;
		}
	}

	/** 右键法杖：施放当前法术槽安装的法术，享受法术槽加成。 */
	public static void castFromWandSlot(ServerPlayer player, ItemStack stack) {
		WandData data = WandComponents.get(stack);
		if (data == null) {
			data = WandData.defaultData();
			WandComponents.set(stack, data);
		}
		int slot = WandSelection.get(player, data.slotCount());
		String raw = data.installedAt(slot);
		if (raw == null || raw.isEmpty()) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.slot_empty", slot + 1));
			return;
		}
		Identifier spellId = Identifier.tryParse(raw);
		if (spellId == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.unknown"));
			return;
		}
		startCast(player, spellId, data, true, stack);
	}

	/** G 键法术界面：选择技能释放，需主手拿法杖，不吃法术槽加成。 */
	public static void castFromUi(ServerPlayer player, Identifier spellId) {
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof WandItem)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.need_wand"));
			return;
		}
		WandData data = WandComponents.get(stack);
		if (data == null) {
			data = WandData.defaultData();
			WandComponents.set(stack, data);
		}
		int slot = WandSelection.get(player, data.slotCount());
		String raw = data.installedAt(slot);
		if (raw == null || !raw.equals(spellId.toString())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.must_in_slot"));
			return;
		}
		startCast(player, spellId, data, true, stack);
	}

	private static boolean startCast(ServerPlayer player, Identifier spellId, WandData data, boolean slotBonus, ItemStack sourceStack) {
		if (FlashTrapManager.isBlinded(player)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_blinded"), true);
			return false;
		}
		Spell spell = SpellRegistry.get(spellId);
		if (spell == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.unknown"));
			return false;
		}
		if (!requireLearned(player, spellId)) {
			return false;
		}
		if (!canUseWand(player, data)) {
			return false;
		}
		MinecraftServer server = player.level().getServer();
		long now = server.getTickCount();
		if (ACTIVE.containsKey(player.getUUID())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.already_chanting"));
			return false;
		}
		Long cooldownEnd = cooldownEnd(player.getUUID(), spellId);
		if (cooldownEnd != null && now < cooldownEnd) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.cooldown",
					WandServiceFmt.fmt((cooldownEnd - now) / 20.0)), true);
			notifyCooldown(player, spellId, cooldownEnd - now);
			return false;
		}
		double totalSpellPower = totalSpellPower(data);
		double cost = spellCost(player, spell, data, slotBonus);
		boolean instant = spell.instantCast();
		long chantTicks = instant ? 0L : requiredChantTicksFor(spell, data, slotBonus, player);

		if (!AozheLevelService.consumeMana(player, cost)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.no_mana", WandServiceFmt.fmt(cost)), true);
			return false;
		}
		int heldTicks = instant ? 0 : Math.max(30, (int) chantTicks);
		CastRuntime runtime = SpecialAttrEngine.prepareCast(player, spell, data, heldTicks, slotBonus);
		if (instant) {
			// 无吟唱法术：点击即结算，不进入拉弓吟唱状态；无冷却法术不写入冷却表。
			finishSpell(player, spellId, data.level(), totalSpellPower, data.special(WandSpecialAttr.HEAL),
					data.special(WandSpecialAttr.BLADE), runtime);
			damageWandOnCast(player, sourceStack);
			return true;
		}
		long cooldownTicks = Math.max(1L, Math.round(cooldownTicks(spell, data) * runtime.cooldownMultiplier()));
		ACTIVE.put(player.getUUID(), new ActiveCast(player.getUUID(), spellId, now + chantTicks, data.level(),
				totalSpellPower, data.special(WandSpecialAttr.HEAL), data.special(WandSpecialAttr.BLADE), runtime));
		putCooldown(player, spellId, now + cooldownTicks);
		notifyCooldown(player, spellId, cooldownTicks);
		// 服务端真正进入物品使用状态，原版会自动把 BOW 拉弓姿态同步给所有客户端
		UI_CHANTING.add(player.getUUID());
		if (!player.isUsingItem()) {
			player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
		}
		// 通知客户端进入拉弓式吟唱动画（G 界面/API 施法没有原版 useItem 包，需要服务端确认后触发）
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
				new com.zeroday.aozhe.network.WandPayloads.ChantStart(spellId, (int) Math.min(Integer.MAX_VALUE, chantTicks)));
		player.sendSystemMessage(Component.translatable("message.aozhe.spell.chant.start",
				SpellRegistry.displayName(spellId), WandServiceFmt.fmt(cost), WandServiceFmt.fmt(chantTicks / 20.0)));
		return true;
	}

	public static double totalSpellPower(WandData data) {
		return data.spellPowerPercent() + data.special(WandSpecialAttr.SPELL_POWER);
	}

	/** 吟唱所需 tick：基础吟唱时间 / (1 + 吟唱速度特殊属性)；法术槽施放再独立 ×1.20（吟唱速度 +20%）。 */
	public static long requiredChantTicks(Spell spell, WandData data, boolean slotBonus) {
		double speedMultiplier = 1.0 + clamp(data.special(WandSpecialAttr.CAST_SPEED), 0.0, 200.0) / 100.0;
		speedMultiplier *= 1.0 + clamp(data.special(WandSpecialAttr.CHARGE_SPEED), 0.0, 200.0) / 100.0;
		speedMultiplier *= 1.0 + SpecialAttrEngine.extendedValue(data, WandSpecialAttr.FAM_CHARGE) / 100.0;
		if (slotBonus) {
			speedMultiplier *= 1.20;
		}
		double qualityTimeFactor = 1.0 - clamp(data.qualityEnum().chantTimeReduction(), 0.0, 0.90);
		return Math.max(1L, (long) Math.ceil(spell.baseChantTicks() * qualityTimeFactor / speedMultiplier));
	}

	/** 含目标冰霜效果（吟唱速度 -30% → 吟唱时间 ÷ 0.70）的实际吟唱 tick。 */
	public static long requiredChantTicksFor(Spell spell, WandData data, boolean slotBonus, LivingEntity caster) {
		long base = requiredChantTicks(spell, data, slotBonus);
		double multiplier = FrostTrapManager.chantSpeedMultiplier(caster);
		if (multiplier > 0.0 && multiplier < 1.0) {
			base = (long) Math.ceil(base / multiplier);
		}
		return Math.max(1L, base);
	}

	public static double spellCost(ServerPlayer player, Spell spell, WandData data, boolean slotBonus) {
		double costMultiplier = 1.0 - Math.min(WandData.MANA_COST_REDUCTION_CAP, data.manaCostReductionPercent()) / 100.0;
		costMultiplier *= 1.0 - clamp(data.special(WandSpecialAttr.MANA_COST), 0.0, 80.0) / 100.0;
		costMultiplier *= SpecialAttrEngine.manaCostFactor(player, data);
		if (slotBonus) {
			costMultiplier *= 0.90; // 法术槽：法力消耗 -10%（独立计算）
		}
		double baseCost = spell.baseManaCost();
		if (spell.manaCostPercentOfMax() > 0.0) {
			baseCost = AozheLevelService.maxMana(AozheLevelService.data(player)) * spell.manaCostPercentOfMax() / 100.0;
		}
		// 法术升级后法力消耗细微提升：每级 +0.5%（线性，按实际生效等级=min(法术等级,玩家等级)）
		LearnedSpell learned = AozheLevelService.getLearnedSpell(player, spell.id().toString());
		int spellLevel = AozheLevelService.effectiveSpellLevel(player, learned);
		double upgradeManaFactor = 1.0 + 0.005 * Math.max(0, spellLevel - 1);
		baseCost *= upgradeManaFactor;
		return Math.max(0.0, baseCost * costMultiplier);
	}

	public static long cooldownTicks(Spell spell, WandData data) {
		return Math.max(1L, Math.round(spell.baseCooldownTicks() * (1.0 - clamp(data.special(WandSpecialAttr.COOLDOWN), 0.0, 80.0) / 100.0)));
	}

	/**
	 * 拉弓式施法：右键按住吟唱（物品使用动画 BOW），松开时调用。
	 * ticksUsed = 使用总时长 - 剩余时长；不足所需吟唱 tick 则取消，满足则扣蓝、进冷却并立即结算法术效果。
	 */
	public static void releaseWandCast(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (FlashTrapManager.isBlinded(player)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.flash_blinded"), true);
			return;
		}
		WandData data = WandComponents.get(stack);
		if (data == null) {
			data = WandData.defaultData();
			WandComponents.set(stack, data);
		}
		if (!canUseWand(player, data)) {
			return;
		}
		int slot = WandSelection.get(player, data.slotCount());
		String raw = data.installedAt(slot);
		if (raw == null || raw.isEmpty()) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.slot_empty", slot + 1));
			return;
		}
		Identifier spellId = Identifier.tryParse(raw);
		Spell spell = spellId == null ? null : SpellRegistry.get(spellId);
		if (spell == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.unknown"));
			return;
		}
		if (!requireLearned(player, spellId)) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		long now = server.getTickCount();
		Long cooldownEnd = cooldownEnd(player.getUUID(), spellId);
		if (cooldownEnd != null && now < cooldownEnd) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.cooldown",
					WandServiceFmt.fmt((cooldownEnd - now) / 20.0)), true);
			notifyCooldown(player, spellId, cooldownEnd - now);
			return;
		}
		long required = requiredChantTicksFor(spell, data, true, player);
		if ((long) ticksUsed + 1L < required) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.release_early",
					WandServiceFmt.fmt(ticksUsed / 20.0), WandServiceFmt.fmt(required / 20.0)), true);
			return;
		}
		double cost = spellCost(player, spell, data, true);
		if (!AozheLevelService.consumeMana(player, cost)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.no_mana", WandServiceFmt.fmt(cost)), true);
			return;
		}
		CastRuntime runtime = SpecialAttrEngine.prepareCast(player, spell, data, ticksUsed, true);
		long cooldownTicks = Math.max(1L, Math.round(cooldownTicks(spell, data) * runtime.cooldownMultiplier()));
		putCooldown(player, spellId, now + cooldownTicks);
		notifyCooldown(player, spellId, cooldownTicks);
		finishSpell(player, spellId, data.level(), totalSpellPower(data), data.special(WandSpecialAttr.HEAL), data.special(WandSpecialAttr.BLADE), runtime);
		damageWandOnCast(player, stack);
	}

	/** 拉弓过程中由物品 onUseTick 调用：actionbar 显示吟唱进度 / 已就绪。 */
	public static void sendChargeStatus(ServerPlayer player, ItemStack stack, int ticksUsed) {
		if (!(stack.getItem() instanceof WandItem)) {
			return;
		}
		WandData data = WandComponents.getOrDefault(stack);
		int slot = WandSelection.get(player, data.slotCount());
		String raw = data.installedAt(slot);
		if (raw == null || raw.isEmpty()) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.slot_empty", slot + 1), true);
			return;
		}
		Identifier spellId = Identifier.tryParse(raw);
		Spell spell = spellId == null ? null : SpellRegistry.get(spellId);
		if (spell == null) {
			return;
		}
		long required = requiredChantTicksFor(spell, data, true, player);
		if (ticksUsed >= required) {
			// 仅在刚达到吟唱需求后的第一次 4-tick 采样响提示音，避免持续播放
			SpellVisuals.chant(player, raw, ticksUsed < required + 4L);
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.charge.ready",
					SpellRegistry.displayName(spellId)), true);
		} else {
			SpellVisuals.chant(player, raw, false);
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.charge.progress",
					SpellRegistry.displayName(spellId), WandServiceFmt.fmt(Math.max(0, ticksUsed) / 20.0),
					WandServiceFmt.fmt(required / 20.0)), true);
		}
	}

	private static void finishSpell(ServerPlayer player, Identifier spellId, int wandLevel, double spellPowerPercent, double healBonus, double bladeBonus, CastRuntime runtime) {
		Spell spell = SpellRegistry.get(spellId);
		if (spell == null) {
			return;
		}
		try {
			spell.execute(new SpellCastContext(player, wandLevel, spellPowerPercent, healBonus, bladeBonus, runtime));
			com.zeroday.aozhe.api.AozheEventApi.fireSpellCast(player, spellId);
		} catch (RuntimeException ex) {
			AozheMod.LOGGER.error("Spell {} execution failed: {}", spellId, ex.toString());
		}
	}

	public static double spawnBlade(SpellCastContext context) {
		ServerPlayer player = context.player();
		CastRuntime runtime = context.runtime();
		double runtimeDamage = runtime != null ? runtime.damageMultiplier() : 1.0;
		// runtimeDamage 已包含品质 × (1 + 技能等级×2% + 法杖等级×5%) 与特殊属性/怒吼等倍率
		double flatSpellBonus = runtime != null ? runtime.flatDamageBonus() : 0.0;
		double damage = Math.min(BLADE_DAMAGE_CAP, 15.0 * (1.0 + (context.spellPowerPercent() + context.bladeBonus()) / 100.0) * runtimeDamage + flatSpellBonus);
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getViewVector(1.0F).normalize();
		SpellVisuals.bladeCast(player, eye.add(dir.scale(1.2)), dir, damage, runtime);
		return damage;
	}

	/** 服务端每 tick 调用：推进 G 界面自动吟唱队列（剑刃由实体自身 tick 推进）。 */
	public static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		if (now % 20L == 0L && !COOLDOWNS.isEmpty()) {
			for (UUID playerId : new ArrayList<>(COOLDOWNS.keySet())) {
				ServerPlayer online = server.getPlayerList().getPlayer(playerId);
				if (online != null) {
					persistCooldowns(online);
				}
			}
		}
		if (!ACTIVE.isEmpty()) {
			Iterator<Map.Entry<UUID, ActiveCast>> iterator = ACTIVE.entrySet().iterator();
			while (iterator.hasNext()) {
				ActiveCast cast = iterator.next().getValue();
				ServerPlayer player = server.getPlayerList().getPlayer(cast.playerId);
				if (player == null || !player.isAlive()) {
					iterator.remove();
					if (player != null) {
						stopUiUse(player, cast.playerId);
					} else {
						UI_CHANTING.remove(cast.playerId);
					}
					continue;
				}
				if (now >= cast.finishTick) {
					iterator.remove();
					if (!(player.getMainHandItem().getItem() instanceof WandItem)) {
						stopUiUse(player, cast.playerId);
						player.sendSystemMessage(Component.translatable("message.aozhe.spell.cancel.no_wand"));
						continue;
					}
					finishSpell(player, cast.spellId, cast.wandLevel, cast.spellPowerPercent, cast.healBonus, cast.bladeBonus, cast.runtime);
					ItemStack held = player.getMainHandItem();
					if (held.getItem() instanceof WandItem) {
						damageWandOnCast(player, held);
					}
					stopUiUse(player, cast.playerId);
				} else if ((cast.finishTick - now) % 10L == 0L) {
					player.sendSystemMessage(Component.translatable("message.aozhe.spell.chant.progress",
							SpellRegistry.displayName(cast.spellId), WandServiceFmt.fmt((cast.finishTick - now) / 20.0)), true);
				}
			}
		}
	}

	private static Long cooldownEnd(UUID playerId, Identifier spellId) {
		Map<Identifier, Long> map = COOLDOWNS.get(playerId);
		return map == null ? null : map.get(spellId);
	}

	private static void putCooldown(ServerPlayer player, Identifier spellId, long endTick) {
		COOLDOWNS.computeIfAbsent(player.getUUID(), key -> new HashMap<>()).put(spellId, endTick);
		persistCooldowns(player);
	}

	/** 把当前生效冷却的剩余 tick 写入玩家持久数据（离线保留，重进后按剩余 tick 继续计时）。 */
	public static void persistCooldowns(ServerPlayer player) {
		if (player == null) {
			return;
		}
		com.zeroday.aozhe.AozhePlayerData data = AozheLevelService.data(player);
		data.spellCooldowns.clear();
		Map<Identifier, Long> map = COOLDOWNS.get(player.getUUID());
		if (map != null && !map.isEmpty() && player.level().getServer() != null) {
			long now = player.level().getServer().getTickCount();
			Iterator<Map.Entry<Identifier, Long>> iterator = map.entrySet().iterator();
			while (iterator.hasNext()) {
				Map.Entry<Identifier, Long> entry = iterator.next();
				Long end = entry.getValue();
				long remaining = end == null ? 0L : end - now;
				if (remaining <= 0L) {
					iterator.remove();
				} else {
					data.spellCooldowns.put(entry.getKey().toString(), remaining);
				}
			}
		}
		com.zeroday.aozhe.AozheAttachments.setData(player, data);
	}

	/** 进入世界时从玩家持久数据恢复冷却：离线期间暂停计时，恢复后以当前服务端 tick 重新建立到期点。 */
	public static void restoreCooldowns(ServerPlayer player) {
		if (player == null || player.level().getServer() == null) {
			return;
		}
		long now = player.level().getServer().getTickCount();
		com.zeroday.aozhe.AozhePlayerData data = AozheLevelService.data(player);
		Map<Identifier, Long> restored = new HashMap<>();
		for (Map.Entry<String, Long> entry : data.spellCooldowns.entrySet()) {
			if (entry.getKey() == null || entry.getKey().isBlank() || entry.getValue() == null || entry.getValue() <= 0L) {
				continue;
			}
			Identifier id = Identifier.tryParse(entry.getKey());
			if (id == null || SpellRegistry.get(id) == null) {
				continue;
			}
			long remaining = entry.getValue();
			long endTick = remaining > Long.MAX_VALUE - now ? Long.MAX_VALUE : now + remaining;
			restored.put(id, endTick);
		}
		if (restored.isEmpty()) {
			COOLDOWNS.remove(player.getUUID());
		} else {
			COOLDOWNS.put(player.getUUID(), restored);
		}
	}

	/** 法术必须通过学习对应技能书后才能使用。 */
	private static boolean requireLearned(ServerPlayer player, Identifier spellId) {
		if (!AozheLevelService.hasLearnedSpell(player, spellId.toString())) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.not_learned", SpellRegistry.displayName(spellId)));
			return false;
		}
		return true;
	}

	/** 法杖等级不能超过玩家自身奥者等级。 */
	private static boolean canUseWand(ServerPlayer player, WandData data) {
		int playerLevel = AozheLevelService.data(player).level;
		if (data.level() > playerLevel) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.level_too_low", data.level(), playerLevel));
			return false;
		}
		return true;
	}

	public static void setCooldown(ServerPlayer player, Identifier spellId, long endTick) {
		putCooldown(player, spellId, endTick);
	}

	/** 强制打断玩家当前吟唱/引导（傻瓜蛋白屏等），不结算法术效果。 */
	public static void interruptCasting(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		ActiveCast cast = ACTIVE.remove(id);
		if (UI_CHANTING.contains(id)) {
			stopUiUse(player, id);
		}
		if (player.isUsingItem() && player.getMainHandItem().getItem() instanceof WandItem && !UI_CHANTING.contains(id)) {
			player.stopUsingItem();
		}
	}

	public static long remainingCooldownTicks(ServerPlayer player, Identifier spellId) {
		Long end = cooldownEnd(player.getUUID(), spellId);
		if (end == null) {
			return 0L;
		}
		return Math.max(0L, end - player.level().getServer().getTickCount());
	}

	/** 把法术冷却剩余 tick 推送给客户端，用于冷却期间禁止进入拉弓吟唱状态与界面显示。 */
	public static void notifyCooldown(ServerPlayer player, Identifier spellId, long ticks) {
		if (player == null || spellId == null || ticks <= 0L) {
			return;
		}
		int clamped = (int) Math.min(Integer.MAX_VALUE, ticks);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
				new com.zeroday.aozhe.network.WandPayloads.SpellCooldown(spellId, clamped));
	}

	/** 把该玩家当前全部生效冷却重发给客户端（进入世界/切换法杖槽时调用），防止客户端缓存过期后冷却中仍能拉弓。 */
	public static void syncCooldowns(ServerPlayer player) {
		if (player == null) {
			return;
		}
		Map<Identifier, Long> map = COOLDOWNS.get(player.getUUID());
		if (map == null || map.isEmpty()) {
			return;
		}
		long now = player.level().getServer().getTickCount();
		map.entrySet().removeIf(entry -> entry.getValue() == null || entry.getValue() <= now);
		for (Map.Entry<Identifier, Long> entry : map.entrySet()) {
			notifyCooldown(player, entry.getKey(), entry.getValue() - now);
		}
		persistCooldowns(player);
	}

	/** 服务端拒绝本次右键使用时，通知客户端立即收起拉弓姿态（客户端预测已 startUsingItem，但服务端未放行）。 */
	public static void notifyChantCancel(ServerPlayer player) {
		if (player != null) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new com.zeroday.aozhe.network.WandPayloads.ChantCancel());
		}
	}

	/** 成功施放一次消耗 1 点法杖耐久（创造模式不消耗）。 */
	private static void stopUiUse(ServerPlayer player, UUID playerId) {
		try {
			if (player != null && player.isUsingItem() && player.getUseItem().getItem() instanceof WandItem) {
				// 此时 UI_CHANTING 仍包含该玩家，WandItem.releaseUsing 会直接忽略，不会触发右键施法
				player.stopUsingItem();
			}
		} finally {
			UI_CHANTING.remove(playerId);
		}
	}

	public static void damageWandOnCast(ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty() || !stack.isDamageableItem() || player.isCreative()) {
			return;
		}
		net.minecraft.world.entity.EquipmentSlot slot = player.getMainHandItem() == stack
				? net.minecraft.world.entity.EquipmentSlot.MAINHAND
				: net.minecraft.world.entity.EquipmentSlot.OFFHAND;
		stack.hurtAndBreak(1, player, slot);
	}

	public static void onPlayerLeave(UUID playerId) {
		UI_CHANTING.remove(playerId);
		ACTIVE.remove(playerId);
		COOLDOWNS.remove(playerId);
		WandSelection.remove(playerId);
	}

	/** 玩家断开前先把剩余冷却快照写入其持久数据，再清理会话内存。 */
	public static void onPlayerLeave(ServerPlayer player) {
		if (player != null) {
			persistCooldowns(player);
		}
		onPlayerLeave(player == null ? null : player.getUUID());
	}

	public static void clearAll() {
		UI_CHANTING.clear();
		ACTIVE.clear();
		COOLDOWNS.clear();
		WandSelection.clear();
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
