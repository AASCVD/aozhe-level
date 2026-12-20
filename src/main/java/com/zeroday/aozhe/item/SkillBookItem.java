package com.zeroday.aozhe.item;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.spell.SkillBookData;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** 技能书：右键学习对应法术；已学会时不消耗也不发送刷屏提示。 */
public class SkillBookItem extends Item {
	public static final DataComponentType<SkillBookData> SKILL_BOOK = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			AozheMod.id("skill_book"),
			DataComponentType.<SkillBookData>builder()
					.persistent(SkillBookData.CODEC)
					.networkSynchronized(SkillBookData.STREAM_CODEC)
					.build());

	public SkillBookItem(Properties properties) {
		super(properties);
	}

	public static ItemStack createStack(Identifier spellId, WandQuality quality) {
		ItemStack stack = new ItemStack(com.zeroday.aozhe.registry.AozheItems.SKILL_BOOK);
		stack.set(SKILL_BOOK, new SkillBookData(spellId.toString(), clampQuality(spellId, quality).id()));
		return stack;
	}

	public static WandQuality clampQuality(Identifier spellId, WandQuality quality) {
		// 每种法术目前只有唯一的固定品质（复春/剑刃/爆雷=普通，圣骑士盾=优秀）
		return SpellRegistry.maxQuality(spellId);
	}

	public static ItemStack createStack(Identifier spellId, WandQuality quality, int count) {
		ItemStack stack = createStack(spellId, quality);
		stack.setCount(Math.max(1, count));
		return stack;
	}

	public static SkillBookData dataOf(ItemStack stack) {
		return stack.get(SKILL_BOOK);
	}

	/** 读取技能书数据并把品质钳制到该法术允许的最高品质（现有法术均为普通）。 */
	public static SkillBookData normalizedDataOf(ItemStack stack) {
		SkillBookData data = stack.get(SKILL_BOOK);
		if (data == null) {
			return null;
		}
		Identifier id = Identifier.tryParse(data.spellId());
		WandQuality clamped = clampQuality(id, data.qualityEnum());
		if (!clamped.id().equals(data.quality())) {
			return new SkillBookData(data.spellId(), clamped.id());
		}
		return data;
	}

	@Override
	public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.EquipmentSlot slot) {
		SkillBookData raw = stack.get(SKILL_BOOK);
		if (raw == null) {
			return;
		}
		Identifier id = Identifier.tryParse(raw.spellId());
		WandQuality clamped = clampQuality(id, raw.qualityEnum());
		if (!clamped.id().equals(raw.quality())) {
			stack.set(SKILL_BOOK, new SkillBookData(raw.spellId(), clamped.id()));
		}
	}

	@Override
	public InteractionResult use(net.minecraft.world.level.Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		SkillBookData data = normalizedDataOf(stack);
		if (data == null) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		Identifier spellId = Identifier.tryParse(data.spellId());
		if (spellId == null || SpellRegistry.get(spellId) == null) {
			serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.spell.unknown"));
			return InteractionResult.FAIL;
		}
		if (AozheLevelService.hasLearnedSpell(serverPlayer, data.spellId())) {
			return InteractionResult.FAIL;
		}
		if (AozheLevelService.data(serverPlayer).level < 1) {
			serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.book.level_too_low"));
			return InteractionResult.FAIL;
		}
		AozheLevelService.learnSpell(serverPlayer, data.spellId(), data.qualityEnum());
		if (!serverPlayer.getAbilities().instabuild) {
			stack.shrink(1);
		}
		serverPlayer.sendSystemMessage(Component.translatable("message.aozhe.book.learned",
				SpellRegistry.displayName(spellId), Component.translatable(data.qualityEnum().translationKey())));
		return InteractionResult.SUCCESS;
	}

	@Override
	public Component getName(ItemStack stack) {
		SkillBookData data = normalizedDataOf(stack);
		if (data == null) {
			return super.getName(stack);
		}
		Identifier id = Identifier.tryParse(data.spellId());
		Component spellName = id != null ? SpellRegistry.displayName(id) : Component.literal(data.spellId());
		WandQuality quality = data.qualityEnum();
		return Component.translatable("item.aozhe.skill_book.named",
				Component.translatable(quality.translationKey()), spellName);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay tooltipDisplay,
			Consumer<Component> tooltip, TooltipFlag flag) {
		SkillBookData data = normalizedDataOf(stack);
		if (data == null) {
			return;
		}
		Identifier id = Identifier.tryParse(data.spellId());
		if (id != null) {
			tooltip.accept(Component.translatable("tooltip.aozhe.book.spell", SpellRegistry.displayName(id))
					.withStyle(ChatFormatting.AQUA));
			com.zeroday.aozhe.api.AozheElement element = com.zeroday.aozhe.element.ElementRegistry.getSpellElement(id);
			if (element != null) {
				tooltip.accept(Component.translatable("tooltip.aozhe.book.element",
						Component.translatable(element.translationKey())).withStyle(ChatFormatting.AQUA));
			} else {
				tooltip.accept(Component.translatable("tooltip.aozhe.book.element_none").withStyle(ChatFormatting.GRAY));
			}
		}
		tooltip.accept(Component.translatable("tooltip.aozhe.book.quality",
				Component.translatable(data.qualityEnum().translationKey())).withStyle(ChatFormatting.LIGHT_PURPLE));
		tooltip.accept(Component.translatable("tooltip.aozhe.book.learn").withStyle(ChatFormatting.GRAY));
	}
}
