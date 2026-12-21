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
 * - 随机魔法书（默认 12%）：随机已注册法术，品质按该法术固定技能书品质（复春/剑刃/爆雷=普通，圣骑士盾/冰锤/缠藤=优秀）。
 * 只影响新生成的箱子战利品；已存在的箱子不会补发。
 */
public final class ChestLootManager {
	public static final double WAND_CHANCE = 0.08;
	public static final double BOOK_CHANCE = 0.12;
	/** 史诗·圣光炮技能书：仅宝箱额外掉落，概率 1%（怪物携带概率 0；不由通用随机法术池产出）。 */
	public static final double HOLY_CANNON_BOOK_CHANCE = 0.01;
	/** 优秀·圣光福照技能书：仅宝箱额外掉落，概率 1%（怪物携带概率 0；不进入通用随机池）。 */
	public static final double HOLY_BLESSING_BOOK_CHANCE = 0.01;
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
		if (random.nextDouble() < HOLY_CANNON_BOOK_CHANCE) {
			drops.add(SkillBookItem.createStack(com.zeroday.aozhe.spell.HolyCannonSpell.ID, WandQuality.EPIC));
		}
		if (random.nextDouble() < HOLY_BLESSING_BOOK_CHANCE) {
			drops.add(SkillBookItem.createStack(com.zeroday.aozhe.spell.HolyBlessingSpell.ID, WandQuality.UNCOMMON));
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
		List<Spell> spells = new ArrayList<>(SpellRegistry.all());
		// 傻瓜蛋(怪物携带 0.005%)、圣光炮/圣光福照(宝箱专属)与奥法飞行(15级自动获得)不进入通用随机法术池
		spells.removeIf(spell -> spell.id().equals(com.zeroday.aozhe.spell.FlashTrapSpell.ID)
				|| spell.id().equals(com.zeroday.aozhe.spell.HolyCannonSpell.ID)
				|| spell.id().equals(com.zeroday.aozhe.spell.HolyBlessingSpell.ID)
				|| !spell.canBeMobCarried());
		if (spells.isEmpty()) {
			return ItemStack.EMPTY;
		}
		Spell spell = spells.get(random.nextInt(spells.size()));
		return SkillBookItem.createStack(spell.id(), SpellRegistry.maxQuality(spell.id()));
	}
}
