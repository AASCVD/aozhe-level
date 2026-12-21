package com.zeroday.aozhe.wand;

import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozhePlayerData;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheWands;
import com.zeroday.aozhe.menu.FocusTableMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.ArrayList;
import java.util.List;

/** 法杖强化（奥石 + 裂化石 + 100 法力，逐级 ×1.05）、法术装入与发放。 */
public final class WandService {
	public static final double UPGRADE_BASE_MANA = 100.0;
	public static final int UPGRADE_BASE_ITEMS = 1;
	public static final double UPGRADE_GROWTH = 1.05;

	private WandService() {
	}

	public static double upgradeCostMultiplier(int currentLevel) {
		return Math.pow(UPGRADE_GROWTH, Math.max(0, currentLevel - 1));
	}

	public static int upgradeItemCount(int currentLevel) {
		return (int) Math.ceil(UPGRADE_BASE_ITEMS * upgradeCostMultiplier(currentLevel));
	}

	public static double upgradeManaCost(int currentLevel) {
		return UPGRADE_BASE_MANA * upgradeCostMultiplier(currentLevel);
	}

	public static void tryUpgrade(ServerPlayer player, ItemStack stack) {
		WandData data = WandComponents.get(stack);
		if (data == null) {
			data = WandData.defaultData();
			WandComponents.set(stack, data);
		}
		int count = upgradeItemCount(data.level());
		double manaCost = upgradeManaCost(data.level());
		boolean hasAether = count(player, AozheItems.AETHER_STONE) >= count;
		boolean hasFracture = count(player, AozheItems.FRACTURE_STONE) >= count;
		if (!hasAether || !hasFracture) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.upgrade.missing", count, count));
			return;
		}
		AozhePlayerData playerData = AozheLevelService.data(player);
		if (playerData.mana + 1.0E-9 < manaCost) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.upgrade.no_mana", fmt(manaCost), fmt(playerData.mana)));
			return;
		}
		remove(player, AozheItems.AETHER_STONE, count);
		remove(player, AozheItems.FRACTURE_STONE, count);
		if (!AozheLevelService.consumeMana(player, manaCost)) {
			return;
		}
		WandData upgraded = data.withLevel(data.level() + 1);
		WandComponents.set(stack, upgraded);
		player.getInventory().setChanged();
		player.containerMenu.broadcastChanges();
		player.sendSystemMessage(Component.translatable("message.aozhe.wand.upgrade.success", upgraded.level(), count, fmt(manaCost)));
	}

	public static void installSpell(ServerPlayer player, ItemStack stack, int slot, String spellId) {
		WandData data = WandComponents.get(stack);
		if (data == null) {
			data = WandData.defaultData();
		}
		WandData updated = data.withInstalledSpell(slot, spellId);
		WandComponents.set(stack, updated);
		player.getInventory().setChanged();
		player.containerMenu.broadcastChanges();
		player.sendSystemMessage(Component.translatable("message.aozhe.wand.install.success", slot + 1, com.zeroday.aozhe.spell.SpellRegistry.displayName(spellId)));
	}

	/** 聚法台强化：使用界面专用槽中的法杖、奥石、裂化石，而不是主手与背包总数。 */
	public static void tryUpgradeStation(ServerPlayer player, FocusTableMenu menu) {
		ItemStack wandStack = menu.getStationStack(FocusTableMenu.WAND_SLOT);
		if (!(wandStack.getItem() instanceof WandItem)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.need_wand_slot"));
			return;
		}
		WandData data = WandComponents.get(wandStack);
		if (data == null) {
			data = WandData.defaultData();
			WandComponents.set(wandStack, data);
		}
		int needItems = upgradeItemCount(data.level());
		double needMana = upgradeManaCost(data.level());
		int haveAether = menu.countStation(FocusTableMenu.AETHER_SLOT, AozheItems.AETHER_STONE);
		int haveFracture = menu.countStation(FocusTableMenu.FRACTURE_SLOT, AozheItems.FRACTURE_STONE);
		if (haveAether < needItems || haveFracture < needItems) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.upgrade.missing", needItems, needItems));
			return;
		}
		AozhePlayerData playerData = AozheLevelService.data(player);
		if (playerData.mana + 1.0E-9 < needMana) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.upgrade.no_mana", fmt(needMana), fmt(playerData.mana)));
			return;
		}
		if (!AozheLevelService.consumeMana(player, needMana)) {
			return;
		}
		menu.shrinkStation(FocusTableMenu.AETHER_SLOT, needItems);
		menu.shrinkStation(FocusTableMenu.FRACTURE_SLOT, needItems);
		WandData upgraded = data.withLevel(data.level() + 1);
		WandComponents.set(wandStack, upgraded);
		menu.setStationStack(FocusTableMenu.WAND_SLOT, wandStack);
		player.getInventory().setChanged();
		player.sendSystemMessage(Component.translatable("message.aozhe.wand.upgrade.success", upgraded.level(), needItems, fmt(needMana)));
	}

	public static ItemStack createStack(int kind, WandQuality quality, int level, RandomSource random) {
		if (kind == AozheWands.ICE_WAND_KIND) {
			return createIceWand(quality, Math.max(1, level), random);
		}
		if (kind == AozheWands.NATURE_WAND_KIND) {
			return createNatureWand(quality, Math.max(1, level), random);
		}
		WandItem item = AozheWands.get(kind);
		ItemStack stack = new ItemStack(item);
		WandData data = WandRoller.roll(random, quality);
		if (level > 1) {
			data = data.withLevel(level);
		}
		WandComponents.set(stack, data);
		com.zeroday.aozhe.api.AozheWeaponApi.rollCustomAffixes(stack,
				com.zeroday.aozhe.api.AozheWeaponApi.AffixPool.WAND, data.quality(), random);
		return stack;
	}

	/**
	 * 测试命令专用“特殊法杖”：创世法杖底材、Lv.700、传奇(TRANSCENDENT)品质、10/10法术槽、
	 * 法术强度与法力消耗降低基础属性齐全（Lv.700均已达到70%/60%上限）、全部23条新版特殊属性。
	 */
	public static ItemStack createTestWand() {
		ItemStack stack = new ItemStack(AozheWands.get(20));
		List<WandSpecialAttr> attrs = new ArrayList<>();
		for (String id : WandSpecialAttr.POOL) {
			attrs.add(new WandSpecialAttr(id, WandSpecialAttr.defaultValue(id)));
		}
		List<String> spells = new ArrayList<>();
		for (com.zeroday.aozhe.spell.Spell spell : com.zeroday.aozhe.spell.SpellRegistry.all()) {
			if (spells.size() >= WandData.SLOT_CAP) {
				break;
			}
			spells.add(spell.id().toString());
		}
		WandData data = new WandData(WandQuality.TRANSCENDENT.ordinal(), 700, true, WandData.SPELL_POWER_BASE,
				true, WandData.MANA_COST_BASE, attrs, spells);
		WandComponents.set(stack, data);
		stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
				net.minecraft.network.chat.Component.literal("特殊法杖").withStyle(net.minecraft.ChatFormatting.GOLD));
		return stack;
	}

	/** 极冰法杖：任意品质均自带“冰冰冰”特殊词条，并默认装配专属法术落冰（槽位 0）。 */
	public static WandData defaultIceWandData() {
		WandData base = WandRoller.roll(net.minecraft.util.RandomSource.create(1L), WandQuality.COMMON);
		List<WandSpecialAttr> attrs = new ArrayList<>();
		attrs.add(new WandSpecialAttr(WandSpecialAttr.ICE_ICE_ICE, WandSpecialAttr.defaultValue(WandSpecialAttr.ICE_ICE_ICE)));
		WandData data = new WandData(base.quality(), 1, base.hasSpellPower(), base.spellPowerBase(),
				base.hasManaCostReduction(), base.manaCostReductionBase(), attrs, List.of());
		return data.withInstalledSpell(0, com.zeroday.aozhe.spell.FallingIceSpell.ID.toString());
	}

	public static ItemStack createIceWand(WandQuality quality, int level, RandomSource random) {
		WandData base = WandRoller.roll(random, quality);
		List<WandSpecialAttr> attrs = new ArrayList<>(base.specialAttrs());
		attrs.removeIf(attr -> WandSpecialAttr.ICE_ICE_ICE.equals(attr.id()));
		attrs.add(0, new WandSpecialAttr(WandSpecialAttr.ICE_ICE_ICE, WandSpecialAttr.defaultValue(WandSpecialAttr.ICE_ICE_ICE)));
		WandData data = new WandData(base.quality(), Math.max(1, level), base.hasSpellPower(), base.spellPowerBase(),
				base.hasManaCostReduction(), base.manaCostReductionBase(), attrs, base.installedSpells());
		data = data.withInstalledSpell(0, com.zeroday.aozhe.spell.FallingIceSpell.ID.toString());
		ItemStack stack = new ItemStack(AozheWands.get(AozheWands.ICE_WAND_KIND));
		WandComponents.set(stack, data);
		return stack;
	}

	/** 自然法杖：任意品质均自带“自然祝福”特殊词条（基础值 20），不绑定专属法术。 */
	public static WandData defaultNatureWandData() {
		WandData base = WandRoller.roll(net.minecraft.util.RandomSource.create(1L), WandQuality.COMMON);
		List<WandSpecialAttr> attrs = new ArrayList<>();
		attrs.add(new WandSpecialAttr(WandSpecialAttr.NATURE_BLESSING, WandSpecialAttr.NATURE_BLESSING_BASE));
		WandData data = new WandData(base.quality(), 1, base.hasSpellPower(), base.spellPowerBase(),
				base.hasManaCostReduction(), base.manaCostReductionBase(), attrs, List.of());
		return data.withInstalledSpell(0, com.zeroday.aozhe.spell.NatureBurstSpell.ID.toString());
	}

	public static ItemStack createNatureWand(WandQuality quality, int level, RandomSource random) {
		WandData base = WandRoller.roll(random, quality);
		List<WandSpecialAttr> attrs = new ArrayList<>(base.specialAttrs());
		attrs.removeIf(attr -> WandSpecialAttr.NATURE_BLESSING.equals(attr.id()));
		attrs.add(0, new WandSpecialAttr(WandSpecialAttr.NATURE_BLESSING, WandSpecialAttr.NATURE_BLESSING_BASE));
		WandData data = new WandData(base.quality(), Math.max(1, level), base.hasSpellPower(), base.spellPowerBase(),
				base.hasManaCostReduction(), base.manaCostReductionBase(), attrs, base.installedSpells());
		data = data.withInstalledSpell(0, com.zeroday.aozhe.spell.NatureBurstSpell.ID.toString());
		ItemStack stack = new ItemStack(AozheWands.get(AozheWands.NATURE_WAND_KIND));
		WandComponents.set(stack, data);
		return stack;
	}

	public static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.sendSystemMessage(Component.translatable("message.aozhe.wand.inventory_full"));
		}
	}

	/** 已学法术按注册表顺序的 id 列表（用于自动装配到法杖空槽）。 */
	public static List<String> learnedSpellOrder(ServerPlayer player) {
		List<String> ids = new ArrayList<>();
		AozhePlayerData data = AozheLevelService.data(player);
		for (com.zeroday.aozhe.spell.Spell spell : com.zeroday.aozhe.spell.SpellRegistry.all()) {
			String id = spell.id().toString();
			if (data.learnedSpells.containsKey(id)) {
				ids.add(id);
			}
		}
		return ids;
	}

	/** 把已学法术自动填入玩家背包/快捷栏中所有法杖的空槽（新学法术优先放入）。 */
	public static void autoInstallLearnedSpells(ServerPlayer player, String preferredSpellId) {
		List<String> candidates = learnedSpellOrder(player);
		if (preferredSpellId != null) {
			candidates.remove(preferredSpellId);
			candidates.add(0, preferredSpellId);
		}
		if (candidates.isEmpty()) {
			return;
		}
		boolean changed = false;
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.getItem() instanceof WandItem && fillEmptySlots(stack, candidates)) {
				changed = true;
			}
		}
		if (changed) {
			inventory.setChanged();
		}
	}

	private static boolean fillEmptySlots(ItemStack wandStack, List<String> candidates) {
		WandData data = WandComponents.get(wandStack);
		if (data == null) {
			data = WandData.defaultData();
		}
		WandData filled = fillEmptySlotsWithData(wandStack, data, candidates);
		if (!filled.equals(data)) {
			WandComponents.set(wandStack, filled);
			return true;
		}
		return false;
	}

	private static WandData fillEmptySlotsWithData(ItemStack wandStack, WandData data, List<String> candidates) {
		if (candidates.isEmpty()) {
			return data;
		}
		List<String> used = new ArrayList<>();
		for (int slot = 0; slot < data.slotCount(); slot++) {
			String raw = data.installedAt(slot);
			if (raw != null && !raw.isEmpty()) {
				used.add(raw);
			}
		}
		WandData result = data;
		for (int slot = 0; slot < data.slotCount(); slot++) {
			String raw = result.installedAt(slot);
			if (raw != null && !raw.isEmpty()) {
				continue;
			}
			for (String candidate : candidates) {
				if (!used.contains(candidate)) {
					result = result.withInstalledSpell(slot, candidate);
					used.add(candidate);
					break;
				}
			}
		}
		return result;
	}

	public static int count(ServerPlayer player, Item item) {
		Inventory inventory = player.getInventory();
		int total = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}

	public static void remove(ServerPlayer player, Item item, int amount) {
		if (amount <= 0) {
			return;
		}
		Inventory inventory = player.getInventory();
		int remaining = amount;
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

	public static String fmt(double value) {
		if (Math.abs(value - Math.rint(value)) < 1.0E-4) {
			return Long.toString((long) Math.rint(value));
		}
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
