package com.zeroday.aozhe.selfcheck;

import com.zeroday.aozhe.guild.GuildManager;
import com.zeroday.aozhe.guild.GuildMedals;
import com.zeroday.aozhe.item.GuildMedalItem;
import com.zeroday.aozhe.registry.AozheItems;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 公会勋章/核心模板静态自检（不依赖在线玩家；运行时可验证物品、组件与命名）。 */
public final class GuildMedalSelfCheck {
	private GuildMedalSelfCheck() {
	}

	private static void check(List<String> failures, int[] total, boolean condition, String message) {
		total[0]++;
		if (!condition) {
			failures.add(message);
		}
	}

	public static AozheSelfCheck.Result run() {
		List<String> failures = new ArrayList<>();
		int[] total = {0};
		check(failures, total, GuildMedals.CORE_TELEPORT_MANA_COST == 120.0, "guild medal core teleport cost must be 120 mana");
		check(failures, total, AozheItems.GUILD_MEDAL != null && AozheItems.GUILD_MEDAL instanceof GuildMedalItem, "guild medal item must be registered as GuildMedalItem");
		GuildManager.Guild g = new GuildManager.Guild();
		g.id = "selftest-guild-id";
		g.name = "测试公会";
		ItemStack medal = GuildMedals.createMedal(g);
		check(failures, total, medal.getItem() == AozheItems.GUILD_MEDAL, "createMedal must produce guild_medal item");
		GuildMedals.Medal data = GuildMedals.medalOf(medal);
		check(failures, total, data != null && g.id.equals(data.guildId()) && g.name.equals(data.guildName()), "guild medal component must store guild id and name");
		check(failures, total, medal.getItem().getName(medal).getString().equals("测试公会公会勋章"), "guild medal display name must be exact guild name + 公会勋章");
		check(failures, total, GuildMedals.medalName("星辉的工会").equals("星辉的工会公会勋章"), "guild medal name must use full guild name 星辉的工会公会勋章");
		check(failures, total, GuildMedals.medalName("战神殿").equals("战神殿公会勋章"), "guild medal name for 战神殿 should be 战神殿公会勋章");
		ItemStack unbound = new ItemStack(AozheItems.GUILD_MEDAL);
		check(failures, total, GuildMedals.medalOf(unbound) == null && unbound.getItem().getName(unbound).getString().equals(net.minecraft.network.chat.Component.translatable("item.aozhe.guild_medal").getString()), "unbound guild medal fallback name should use item.aozhe.guild_medal");
		check(failures, total, GuildMedals.MAX_OUTGOING_PER_PLAYER > 0 && GuildMedals.MAX_INCOMING_PER_PLAYER > 0 && GuildMedals.REQUEST_EXPIRE_TICKS == 1200, "guild teleport request limits/expiry configured");
		return new AozheSelfCheck.Result(total[0], List.copyOf(failures));
	}
}
