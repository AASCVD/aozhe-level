package com.zeroday.aozhe.wand;

import com.zeroday.aozhe.spell.SpellCastManager;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheLevelService;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Locale;
import java.util.function.Consumer;

/** 法杖物品：右键施放当前法术槽法术；潜行右键消耗材料强化法杖。 */
public class WandItem extends Item {
	/** 法杖最大耐久；每次成功施法消耗 1 点，归零损坏。宝箱产出的法杖剩余耐久随机 20%~100%。 */
	public static final int MAX_DURABILITY = 250;
	private final int kind;

	public WandItem(int kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	public int kind() {
		return kind;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(stack.getItem() instanceof WandItem)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer serverPlayer && com.zeroday.aozhe.spell.FlashTrapManager.isBlinded(serverPlayer)) {
			serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.aozhe.spell.flash_blinded"), true);
			com.zeroday.aozhe.spell.SpellCastManager.notifyChantCancel(serverPlayer);
			return InteractionResult.FAIL;
		}
		// 玩家不能使用等级超过自身奥者等级的法杖
		WandData wandData = WandComponents.getOrDefault(stack);
		int playerLevel = player instanceof ServerPlayer serverPlayer
				? AozheLevelService.data(serverPlayer).level
				: AozheAttachments.synced(player).level();
		if (wandData.level() > playerLevel) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
						"message.aozhe.wand.level_too_low", wandData.level(), playerLevel));
				com.zeroday.aozhe.spell.SpellCastManager.notifyChantCancel(serverPlayer);
			}
			return InteractionResult.FAIL;
		}
		// 技能冷却期间禁止进入拉弓/吟唱状态（客户端使用服务端同步的冷却缓存，服务端用权威冷却表）
		int selectedSlot = player instanceof ServerPlayer serverPlayer
				? com.zeroday.aozhe.spell.WandSelection.get(serverPlayer, wandData.slotCount())
				: Math.floorMod(com.zeroday.aozhe.client.WandClientState.selectedSlot, Math.max(1, wandData.slotCount()));
		String installed = wandData.installedAt(selectedSlot);
		if (installed != null && !installed.isEmpty()) {
			Identifier spellId = Identifier.tryParse(installed);
			if (spellId != null) {
				long remaining = player instanceof ServerPlayer serverPlayer
						? SpellCastManager.remainingCooldownTicks(serverPlayer, spellId)
						: com.zeroday.aozhe.client.WandClientState.remainingCooldownTicks(spellId.toString());
				if (remaining > 0L) {
					if (player instanceof ServerPlayer serverPlayer) {
						serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.spell.cooldown",
								com.zeroday.aozhe.WandServiceFmt.fmt(remaining / 20.0)), true);
						SpellCastManager.notifyCooldown(serverPlayer, spellId, remaining);
						SpellCastManager.notifyChantCancel(serverPlayer);
					}
					return InteractionResult.FAIL;
				}
			}
		}
		// 法术可施放校验：未学习或法力不足时禁止进入拉弓/吟唱状态
		if (installed != null && !installed.isEmpty()) {
			Identifier preId = Identifier.tryParse(installed);
			com.zeroday.aozhe.spell.Spell preSpell = preId == null ? null : SpellRegistry.get(preId);
			if (preSpell != null) {
				if (player instanceof ServerPlayer sp) {
					if (!AozheLevelService.hasLearnedSpell(sp, preId.toString())) {
						sp.sendSystemMessage(Component.translatable("message.aozhe.spell.not_learned",
								SpellRegistry.displayName(preId)), true);
						SpellCastManager.notifyChantCancel(sp);
						return InteractionResult.FAIL;
					}
					double cost = SpellCastManager.spellCost(sp, preSpell, wandData, true);
					if (AozheLevelService.data(sp).mana + 1.0E-9 < cost) {
						sp.sendSystemMessage(Component.translatable("message.aozhe.spell.no_mana",
								com.zeroday.aozhe.WandServiceFmt.fmt(cost)), true);
						SpellCastManager.notifyChantCancel(sp);
						return InteractionResult.FAIL;
					}
				} else {
					com.zeroday.aozhe.AozheSyncData sync = AozheAttachments.synced(player);
					if (!sync.learnedSpells().containsKey(preId.toString())) {
						net.minecraft.client.Minecraft.getInstance().gui.hud.setOverlayMessage(
								Component.translatable("message.aozhe.spell.not_learned",
										SpellRegistry.displayName(preId)), false);
						return InteractionResult.FAIL;
					}
					double baseCost = preSpell.manaCostPercentOfMax() > 0.0
							? sync.maxMana() * preSpell.manaCostPercentOfMax() / 100.0
							: preSpell.baseManaCost();
					com.zeroday.aozhe.spell.LearnedSpell learned = sync.learnedSpells().get(preId.toString());
					int effLv = learned == null ? 1 : Math.max(1, Math.min(learned.level(), Math.max(1, sync.level())));
					baseCost *= 1.0 + 0.005 * Math.max(0, effLv - 1);
					double factor = 1.0 - Math.min(WandData.MANA_COST_REDUCTION_CAP, wandData.manaCostReductionPercent()) / 100.0;
					factor *= 1.0 - Math.max(0.0, Math.min(80.0, wandData.special(WandSpecialAttr.MANA_COST))) / 100.0;
					double light = wandData.special(WandSpecialAttr.LIGHT_RUNE);
					if (light > 0.0) {
						factor *= 1.0 - Math.max(0.0, Math.min(50.0, light)) / 100.0;
					}
					factor *= 0.90;
					double clientCost = Math.max(0.0, baseCost * factor);
					if (sync.mana() + 1.0E-9 < clientCost) {
						net.minecraft.client.Minecraft.getInstance().gui.hud.setOverlayMessage(
								Component.translatable("message.aozhe.spell.no_mana",
										com.zeroday.aozhe.WandServiceFmt.fmt(clientCost)), false);
						return InteractionResult.FAIL;
					}
				}
			}
		}
		// 原版拉弓式：开始使用物品（BOW 动画），松开时在 releaseUsing 中结算法术
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}

	@Override
	public boolean useOnRelease(ItemStack stack) {
		return true;
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity entity, int timeLeft) {
		if (!(entity instanceof ServerPlayer serverPlayer) || !(stack.getItem() instanceof WandItem)) {
			return false;
		}
		if (SpellCastManager.isUiChanting(serverPlayer)) {
			// G 界面/API 吟唱结束时的程序化 stopUsingItem，不触发右键施法逻辑
			return true;
		}
		int ticksUsed = getUseDuration(stack, entity) - timeLeft;
		WandData releaseData = WandComponents.getOrDefault(stack);
		int releaseSlot = com.zeroday.aozhe.spell.WandSelection.get(serverPlayer, releaseData.slotCount());
		String releaseRaw = releaseData.installedAt(releaseSlot);
		Identifier releaseId = releaseRaw == null || releaseRaw.isEmpty() ? null : Identifier.tryParse(releaseRaw);
		if (com.zeroday.aozhe.spell.HolyCannonSpell.ID.equals(releaseId)) {
			com.zeroday.aozhe.spell.HolyCannonManager.onWandRelease(serverPlayer, stack, ticksUsed);
			return true;
		}
		SpellCastManager.releaseWandCast(serverPlayer, stack, ticksUsed);
		return true;
	}

	@Override
	public void onUseTick(Level level, net.minecraft.world.entity.LivingEntity entity, ItemStack stack, int remainingUseDuration) {
		super.onUseTick(level, entity, stack, remainingUseDuration);
		if (!level.isClientSide() && entity instanceof ServerPlayer serverPlayer) {
			if (SpellCastManager.isUiChanting(serverPlayer)) {
				// G 界面/API 吟唱进度由 SpellCastManager.tick 自行发送
				return;
			}
			int ticksUsed = getUseDuration(stack, entity) - remainingUseDuration;
			WandData useData = WandComponents.getOrDefault(stack);
			int useSlot = com.zeroday.aozhe.spell.WandSelection.get(serverPlayer, useData.slotCount());
			String useRaw = useData.installedAt(useSlot);
			Identifier useId = useRaw == null || useRaw.isEmpty() ? null : Identifier.tryParse(useRaw);
			if (com.zeroday.aozhe.spell.HolyCannonSpell.ID.equals(useId)) {
				com.zeroday.aozhe.spell.HolyCannonManager.onWandUseTick(serverPlayer, stack, ticksUsed);
				return;
			}
			if (ticksUsed <= 1 || ticksUsed % 4 == 0) {
				SpellCastManager.sendChargeStatus(serverPlayer, stack, ticksUsed);
			}
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		WandData data = WandComponents.getOrDefault(stack);
		if (this.kind == com.zeroday.aozhe.registry.AozheWands.ICE_WAND_KIND) {
			tooltip.accept(Component.translatable("tooltip.aozhe.wand.ice_power").withStyle(ChatFormatting.AQUA));
		} else if (this.kind == com.zeroday.aozhe.registry.AozheWands.NATURE_WAND_KIND) {
			tooltip.accept(Component.translatable("tooltip.aozhe.wand.nature_power").withStyle(ChatFormatting.GREEN));
		}
		// 品质：[品质颜色]普通 · 等级 Lv.1（金色标签）
		Component qualityLine = Component.literal("品质：").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable(data.qualityEnum().translationKey()).withStyle(qualityColor(data.qualityEnum())))
				.append(Component.literal(" · 等级 Lv." + data.level()).withStyle(ChatFormatting.GOLD));
		tooltip.accept(qualityLine);
		// 需求：[红色]需求：[蓝色]奥者等级 Lv.1
		Component reqLine = Component.literal("需求：").withStyle(ChatFormatting.RED)
				.append(Component.literal("奥者等级 Lv." + data.level()).withStyle(ChatFormatting.AQUA));
		tooltip.accept(reqLine);
		if (stack.isDamageableItem()) {
			int maxDurability = stack.getMaxDamage();
			int currentDurability = Math.max(0, maxDurability - stack.getDamageValue());
			tooltip.accept(Component.literal("耐久：").withStyle(ChatFormatting.GREEN)
					.append(Component.literal(currentDurability + " / " + maxDurability).withStyle(ChatFormatting.GREEN)));
		}
		tooltip.accept(Component.literal("法术槽：").withStyle(ChatFormatting.WHITE)
				.append(Component.literal(data.slotCount() + "/" + WandData.SLOT_CAP).withStyle(ChatFormatting.WHITE)));
		if (data.hasSpellPower()) {
			tooltip.accept(Component.translatable("tooltip.aozhe.wand.spell_power", fmt(data.spellPowerPercent())));
		}
		if (data.hasManaCostReduction()) {
			tooltip.accept(Component.translatable("tooltip.aozhe.wand.mana_cost", fmt(data.manaCostReductionPercent())));
		}
		if (!data.specialAttrs().isEmpty()) {
			tooltip.accept(Component.literal("特殊词条：========").withStyle(ChatFormatting.RED));
			for (WandSpecialAttr attr : data.specialAttrs()) {
				Component name = Component.translatable(attr.translationKey());
				if (WandSpecialAttr.NATURE_BLESSING.equals(attr.id())) {
					Component line = Component.literal("").withStyle(ChatFormatting.GREEN)
							.append(name.copy().withStyle(ChatFormatting.GREEN))
							.append(Component.literal(" +" + fmt(attr.value()) + "% ").withStyle(ChatFormatting.GREEN))
							.append(Component.translatable(attr.descriptionKey()).withStyle(ChatFormatting.DARK_GREEN));
					tooltip.accept(line);
				} else if (WandSpecialAttr.ICE_ICE_ICE.equals(attr.id())) {
					// 冰冰冰：整行蓝色
					Component line = Component.literal("").withStyle(ChatFormatting.AQUA)
							.append(name.copy().withStyle(ChatFormatting.AQUA))
							.append(Component.literal("：").withStyle(ChatFormatting.AQUA))
							.append(Component.literal(" +" + fmt(attr.value()) + "% ").withStyle(ChatFormatting.AQUA))
							.append(Component.translatable(attr.descriptionKey()).withStyle(ChatFormatting.AQUA));
					tooltip.accept(line);
				} else if (WandSpecialAttr.NEW_ATTRS.contains(attr.id())) {
					Component line = name.copy().withStyle(ChatFormatting.AQUA)
							.append(Component.literal(" +" + fmt(attr.value()) + "% ").withStyle(ChatFormatting.YELLOW))
							.append(Component.translatable(attr.descriptionKey()).withStyle(ChatFormatting.GRAY));
					tooltip.accept(line);
				} else {
					Component line = name.copy().withStyle(ChatFormatting.AQUA)
							.append(Component.literal(" +" + fmt(attr.value()) + "%").withStyle(ChatFormatting.YELLOW));
					tooltip.accept(line);
				}
			}
			tooltip.accept(Component.literal("=========").withStyle(ChatFormatting.GREEN));
		}
		tooltip.accept(Component.literal("法术槽：=======").withStyle(ChatFormatting.AQUA));
		int slots = data.slotCount();
		for (int i = 0; i < slots; i++) {
			String spellId = data.installedAt(i);
			Component line = Component.literal("[" + (i + 1) + "] ").withStyle(ChatFormatting.WHITE);
			if (spellId.isEmpty()) {
				line = line.copy().append(Component.translatable("tooltip.aozhe.wand.slot.empty").withStyle(ChatFormatting.WHITE));
			} else {
				line = line.copy().append(SpellRegistry.displayName(spellId).copy()
						.withStyle(qualityColor(SpellRegistry.maxQuality(spellId))));
			}
			tooltip.accept(line);
		}
		tooltip.accept(Component.translatable("tooltip.aozhe.wand.hint").withStyle(ChatFormatting.GRAY));
	}

	/** 品质颜色：普通白、优秀绿、精良蓝、稀有紫、史诗金、传说红、神话暗红、传奇青。 */
	public static ChatFormatting qualityColor(com.zeroday.aozhe.wand.WandQuality quality) {
		return switch (quality) {
			case COMMON -> ChatFormatting.WHITE;
			case UNCOMMON -> ChatFormatting.GREEN;
			case FINE -> ChatFormatting.AQUA;
			case RARE -> ChatFormatting.LIGHT_PURPLE;
			case EPIC -> ChatFormatting.GOLD;
			case LEGENDARY -> ChatFormatting.RED;
			case MYTHIC -> ChatFormatting.DARK_RED;
			case TRANSCENDENT -> ChatFormatting.DARK_AQUA;
		};
	}

	private static String fmt(double value) {
		if (Math.abs(value - Math.rint(value)) < 1.0E-4) {
			return Long.toString((long) Math.rint(value));
		}
		return String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
	}
}
