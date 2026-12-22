package com.zeroday.aozhe;

import com.zeroday.aozhe.api.SkillRegistry;
import com.zeroday.aozhe.registry.AozheBlocks;
import com.zeroday.aozhe.registry.AozheCreativeTabs;
import com.zeroday.aozhe.registry.AozheItems;
import com.zeroday.aozhe.registry.AozheMenus;
import com.zeroday.aozhe.registry.AozheWands;
import com.zeroday.aozhe.spell.SpellCastManager;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.AozheOrbEntities;
import com.zeroday.aozhe.entity.AozheBottleEntities;
import com.zeroday.aozhe.entity.AozheBannerEntities;
import com.zeroday.aozhe.entity.AozheIceDemonEntities;
import com.zeroday.aozhe.entity.AozheNatureEntities;
import com.zeroday.aozhe.entity.AozheGuildEntities;
import com.zeroday.aozhe.entity.AozheGiantBullEntities;
import com.zeroday.aozhe.entity.AozheTestDummyEntities;
import com.zeroday.aozhe.guild.GuildManager;
import com.zeroday.aozhe.network.GuildPayloads;
import com.zeroday.aozhe.world.AozheWorldGen;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 奥者等级（自然等级）基础框架入口。
 * 子系统：配置/经验曲线、玩家等级与属性、怪物等级、击杀/PvP/挖矿经验、奥者祭坛、秘石矿、技能 API。
 */
public class AozheMod implements ModInitializer {
	public static final String MOD_ID = "aozhe";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		AozheConfig.load();
		AozheMobLeveling.raiseAttributeCaps();
		AozheAttachments.init();
		WandComponents.init();
		com.zeroday.aozhe.guild.GuildMedals.init();
		AozheBlocks.init();
		com.zeroday.aozhe.registry.AozheBlockEntities.init();
		AozheItems.init();
		AozheMenus.init();
		AozheWands.init();
		SpellVfxEntities.init();
		AozheOrbEntities.init();
		AozheBottleEntities.init();
		AozheBannerEntities.init();
		AozheIceDemonEntities.init();
		AozheNatureEntities.init();
		AozheGuildEntities.init();
		AozheGiantBullEntities.init();
		AozheTestDummyEntities.init();
		GuildManager.init();
		GuildPayloads.register();
		AozheCreativeTabs.init();
		SkillRegistry.bootstrap();
		SpellRegistry.bootstrap();
		WandPayloads.register();
		AozheWorldGen.init();
		AozheEvents.register();
		AozheCommands.register();
		LOGGER.info("Aozhe framework initialized: levels, mob leveling, altar, ore, skills API ready");
	}
}
