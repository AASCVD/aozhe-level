package com.zeroday.aozhe.loot;

import com.zeroday.aozhe.item.SkillBookItem;
import com.zeroday.aozhe.registry.AozheWands;
import com.zeroday.aozhe.spell.Spell;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.wand.WandQuality;
import com.zeroday.aozhe.wand.WandService;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 宝箱额外战利品：所有原版箱子战利品表（minecraft:chests/*）结算后按概率追加：
 * - 随机耐久法杖（默认 8%）：随机种类 1..20、品质按掉落权重表、等级 1、剩余耐久 20%~100%；
 * - 随机技能书（6.06%）：先按品质权重掷出书品质(普通75.4478%/优秀15%/精良5%/稀有3%/史诗1.5%/传说0.05%/神话0.002%/传奇0.0002%)，再只从原 maxQuality 等于该品质的法术池等概率抽取；书品质即该法术原 maxQuality。
 * 只影响新生成的箱子战利品；已存在的箱子不会补发。
 */
public final class ChestLootManager {
	public static final double WAND_CHANCE = 0.08;
	public static final double BOOK_CHANCE = 0.0606;
	public static final double WAND_MIN_REMAINING_FRACTION = 0.20;

	private ChestLootManager() {
	}

	public static void init() {
		LootTableEvents.MODIFY_DROPS.register(ChestLootManager::modifyDrops);
	}

	private static void modifyDrops(Holder<LootTable> table, LootContext context, List<ItemStack> drops) {
		Optional<ResourceKey<LootTable>> keyOptional = table.unwrapKey();
		if (keyOptional.isEmpty()) {
			return;
		}
		Identifier id = keyOptional.get().identifier();
		if (!"minecraft".equals(id.getNamespace()) || !id.getPath().startsWith("chests/")) {
			return;
		}
		RandomSource random = context.getRandom();
		if (random.nextDouble() < WAND_CHANCE) {
			drops.add(createRandomWand(random));
		}
		if (random.nextDouble() < BOOK_CHANCE) {
			ItemStack book = createRandomBook(random);
			if (!book.isEmpty()) {
				drops.add(book);
			}
		}
	}

	public static ItemStack createRandomWand(RandomSource random) {
		int kind = 1 + random.nextInt(AozheWands.COUNT);
		WandQuality quality = WandQuality.rollWeighted(random);
		ItemStack stack = WandService.createStack(kind, quality, 1, random);
		int maxDamage = stack.getMaxDamage();
		if (maxDamage > 1) {
			int minRemaining = Math.max(1, (int) Math.floor(maxDamage * WAND_MIN_REMAINING_FRACTION));
			int maxDamageValue = Math.max(0, maxDamage - minRemaining);
			if (maxDamageValue > 0) {
				stack.setDamageValue(random.nextInt(maxDamageValue + 1));
			}
		}
		return stack;
	}

	public static ItemStack createRandomBook(RandomSource random) {
		// 先按宝箱技能书品质权重掷品质，再仅在该法术原 maxQuality 匹配的池子中抽取
		WandQuality quality = WandQuality.rollWeighted(random);
		List<Spell> spells = new ArrayList<>();
		for (Spell spell : SpellRegistry.all()) {
			if (spell.id().equals(com.zeroday.aozhe.spell.FlashTrapSpell.ID)
					|| spell.id().equals(com.zeroday.aozhe.spell.ArcaneFlightSpell.ID)) {
				continue;
			}
			if (spell.maxQuality() == quality) {
				spells.add(spell);
			}
		}
		if (spells.isEmpty()) {
			return ItemStack.EMPTY;
		}
		Spell spell = spells.get(random.nextInt(spells.size()));
		return SkillBookItem.createStack(spell.id(), spell.maxQuality());
	}

}
