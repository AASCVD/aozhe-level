package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozhePlayerData;
import com.zeroday.aozhe.WandServiceFmt;
import com.zeroday.aozhe.item.SkillBookItem;
import com.zeroday.aozhe.menu.ArcanumTableMenu;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;

/** 奥秘台技能升级：消耗当前技能书（品质不低于已学品质）+ 奥石 + 法力，提升技能等级，书品质更高时同步提升技能品质。 */
public final class SpellService {
	private SpellService() {
	}

	public static int aetherNeeded(WandQuality quality) {
		return switch (quality) {
			case COMMON -> 1;
			case UNCOMMON -> 4;
			case FINE -> 10;
			case RARE -> 24;
			case EPIC -> 60;
			case LEGENDARY -> 150;
			case MYTHIC -> 400;
			case TRANSCENDENT -> 1000;
		};
	}

	public static double manaNeeded(WandQuality quality) {
		return switch (quality) {
			case COMMON -> 100.0;
			case UNCOMMON -> 300.0;
			case FINE -> 900.0;
			case RARE -> 2700.0;
			case EPIC -> 8000.0;
			case LEGENDARY -> 25000.0;
			case MYTHIC -> 80000.0;
			case TRANSCENDENT -> 250000.0;
		};
	}

	/** 冰元素法术（技能书升级需要极冰核心）。 */
	public static boolean isIceElementSpell(Identifier spellId) {
		return spellId != null
				&& com.zeroday.aozhe.element.ElementRegistry.getSpellElement(spellId) == com.zeroday.aozhe.api.AozheElement.ICE;
	}

	/** 升级该法术每次需要的极冰核心数量（冰元素 1 个，其他 0 个）。 */
	public static int iceCoresNeeded(Identifier spellId) {
		return isIceElementSpell(spellId) ? 1 : 0;
	}

	/** 自然元素法术（技能书升级需要自然核心）。 */
	public static boolean isNatureElementSpell(Identifier spellId) {
		return spellId != null
				&& com.zeroday.aozhe.element.ElementRegistry.getSpellElement(spellId) == com.zeroday.aozhe.api.AozheElement.NATURE;
	}

	/** 升级该法术每次需要的自然核心数量（自然元素 1 个，其他 0 个）。 */
	public static int natureCoresNeeded(Identifier spellId) {
		return isNatureElementSpell(spellId) ? 1 : 0;
	}

	public static int countPlayerItem(net.minecraft.world.entity.player.Player player, Item item) {
		int total = 0;
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}

	public static void removePlayerItem(net.minecraft.world.entity.player.Player player, Item item, int amount) {
		if (amount <= 0) {
			return;
		}
		int remaining = amount;
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				int take = Math.min(remaining, stack.getCount());
				stack.shrink(take);
				remaining -= take;
				if (stack.isEmpty()) {
					inventory.setItem(slot, ItemStack.EMPTY);
				}
			}
		}
		inventory.setChanged();
	}

	public static void tryUpgrade(ServerPlayer player, ArcanumTableMenu menu, String selectedSpellId) {
		if (selectedSpellId == null || selectedSpellId.isBlank()) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.need_select"));
			return;
		}
		Identifier spellId = Identifier.tryParse(selectedSpellId);
		if (spellId == null || SpellRegistry.get(spellId) == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.spell.unknown"));
			return;
		}
		LearnedSpell learned = AozheLevelService.getLearnedSpell(player, selectedSpellId);
		if (learned == null) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.not_learned", SpellRegistry.displayName(spellId)));
			return;
		}
		int maxLevel = SpellRegistry.maxLevel(selectedSpellId);
		if (learned.level() >= maxLevel) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.max_level", SpellRegistry.displayName(spellId), maxLevel));
			return;
		}
		int playerLevel = AozheLevelService.data(player).level;
		if (learned.level() + 1 > playerLevel) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.level_cap_player", playerLevel));
			return;
		}
		WandQuality quality = learned.qualityEnum();
		int needAether = aetherNeeded(quality);
		double needMana = manaNeeded(quality);
		// 不再消耗技能书：升级材料仅奥石 + 法力，冰系法术额外需要极冰核心
		int haveAether = menu.countStation(ArcanumTableMenu.AETHER_SLOT, AozheItems.AETHER_STONE);
		if (haveAether < needAether) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.missing", needAether));
			return;
		}
		int needIceCores = iceCoresNeeded(spellId);
		if (needIceCores > 0 && countPlayerItem(player, AozheItems.EXTREME_ICE_CORE) < needIceCores) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.missing_ice_core", needIceCores));
			return;
		}
		int needNatureCores = natureCoresNeeded(spellId);
		if (needNatureCores > 0 && countPlayerItem(player, AozheItems.NATURE_CORE) < needNatureCores) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.missing_nature_core", needNatureCores));
			return;
		}
		AozhePlayerData data = AozheLevelService.data(player);
		if (data.mana + 1.0E-9 < needMana) {
			player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.no_mana",
					WandServiceFmt.fmt(needMana), WandServiceFmt.fmt(data.mana)));
			return;
		}
		if (!AozheLevelService.consumeMana(player, needMana)) {
			return;
		}
		menu.shrinkStation(ArcanumTableMenu.AETHER_SLOT, needAether);
		if (needIceCores > 0) {
			removePlayerItem(player, AozheItems.EXTREME_ICE_CORE, needIceCores);
		}
		if (needNatureCores > 0) {
			removePlayerItem(player, AozheItems.NATURE_CORE, needNatureCores);
		}
		LearnedSpell upgraded = learned.withLevel(learned.level() + 1);
		AozheLevelService.setLearnedSpell(player, selectedSpellId, upgraded);
		menu.broadcastChanges();
		player.getInventory().setChanged();
		player.sendSystemMessage(Component.translatable("message.aozhe.arcanum.success",
				SpellRegistry.displayName(spellId), upgraded.level(),
				Component.translatable(upgraded.qualityEnum().translationKey()), needAether, WandServiceFmt.fmt(needMana)));
	}
}
