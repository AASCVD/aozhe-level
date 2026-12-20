package com.zeroday.aozhe.block;

import com.zeroday.aozhe.AozheConfig;
import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMath;
import com.zeroday.aozhe.AozhePlayerData;
import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 秘石矿：奥石 100%，秘者之石 0.05%；时运只影响奥石数量，不影响秘者之石概率；
 * 每挖 500 个未出秘者之石，下一次强制掉落（计数按玩家保存）。
 */
public class AetherOreBlock extends Block {
	public AetherOreBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, BlockEntity blockEntity, ItemStack tool) {
		if (player.isCreative()) {
			return;
		}
		AozheConfig.OreCfg cfg = AozheConfig.get().ore;
		AozhePlayerData data = AozheLevelService.data(player);
		int fortune = getFortuneLevel(level, tool);
		int roll = fortune > 0 ? level.getRandom().nextInt(fortune + 1) : 0;
		int stoneCount = AozheMath.aetherStoneDropCount(fortune, roll);
		Block.popResource(level, pos, new ItemStack(AozheItems.AETHER_STONE, stoneCount));
		com.zeroday.aozhe.entity.AozheOrbEntities.dropMagicOre(level, pos, true);

		boolean pityForced = cfg.pityEnabled && AozheMath.pityForcesDrop(data.orePityCounter, cfg.pityThreshold);
		boolean rolledMystic = cfg.mysticDropChance > 0.0 && level.getRandom().nextDouble() < cfg.mysticDropChance;
		if (pityForced || rolledMystic) {
			Block.popResource(level, pos, new ItemStack(AozheItems.MYSTIC_STONE));
			data.orePityCounter = 0;
			if (pityForced && !rolledMystic) {
				player.sendSystemMessage(Component.translatable("message.aozhe.pity_triggered"));
			}
		} else {
			data.orePityCounter++;
		}
		AozheLevelService.sync(player);
	}

	private static int getFortuneLevel(ServerLevel level, ItemStack tool) {
		try {
			return EnchantmentHelper.getItemEnchantmentLevel(
					level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), tool);
		} catch (RuntimeException ex) {
			return 0;
		}
	}
}
