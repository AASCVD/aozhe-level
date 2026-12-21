package com.zeroday.aozhe;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.zeroday.aozhe.selfcheck.AozheSelfCheck;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import com.zeroday.aozhe.spell.SpellCastManager;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.spell.WandSelection;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandQuality;
import com.zeroday.aozhe.wand.WandRoller;
import com.zeroday.aozhe.wand.WandService;
import net.minecraft.util.RandomSource;

import java.util.Locale;

/** /aozhe 管理/调试命令。需要 OP（LEVEL_GAMEMASTERS）。 */
public final class AozheCommands {
	private AozheCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("aozhe")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("query").executes(logged("query", AozheCommands::query)))
				.then(Commands.literal("expnext")
						.then(Commands.argument("level", IntegerArgumentType.integer(0))
								.executes(logged("expnext", AozheCommands::expNext))))
				.then(Commands.literal("curve").executes(logged("curve", AozheCommands::curveInfo)))
				.then(Commands.literal("concentration").executes(logged("concentration", AozheCommands::concentration)))
				.then(Commands.literal("selftest").executes(logged("selftest", AozheCommands::selfTest)))
				.then(Commands.literal("reload").executes(logged("reload", AozheCommands::reload)))
				.then(Commands.literal("addxp")
						.then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.0))
								.executes(logged("addxp", AozheCommands::addXp))))
				.then(Commands.literal("setlevel")
						.then(Commands.argument("level", IntegerArgumentType.integer(0))
								.executes(logged("setlevel", AozheCommands::setLevel))))
				.then(Commands.literal("addlevels")
						.then(Commands.argument("delta", IntegerArgumentType.integer(-1000000, 1000000))
								.executes(logged("addlevels", AozheCommands::addLevels))))
				.then(Commands.literal("setmana")
						.then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.0))
								.executes(logged("setmana", AozheCommands::setMana))))
				.then(Commands.literal("addmana")
						.then(Commands.argument("delta", DoubleArgumentType.doubleArg(-1000000.0, 1000000.0))
								.executes(logged("addmana", AozheCommands::addMana))))
				.then(Commands.literal("settier")
						.then(Commands.argument("tier", IntegerArgumentType.integer(0, 1000000))
								.executes(logged("settier", AozheCommands::setTier))))
				.then(Commands.literal("setpity")
						.then(Commands.argument("value", IntegerArgumentType.integer(0, 1000000))
								.executes(logged("setpity", AozheCommands::setPity))))
				.then(Commands.literal("wand")
						.then(Commands.literal("give")
								.then(Commands.argument("kind", IntegerArgumentType.integer(1, 20))
										.then(Commands.argument("quality", StringArgumentType.word())
												.then(Commands.argument("level", IntegerArgumentType.integer(1, 1000000))
														.executes(logged("wand.give", AozheCommands::wandGive))))))
						.then(Commands.literal("install")
								.then(Commands.argument("slot", IntegerArgumentType.integer(1, 10))
										.then(Commands.argument("spell", StringArgumentType.word())
												.executes(logged("wand.install", AozheCommands::wandInstall)))))
						.then(Commands.literal("upgrade").executes(logged("wand.upgrade", AozheCommands::wandUpgrade)))
						.then(Commands.literal("setslot")
								.then(Commands.argument("slot", IntegerArgumentType.integer(1, 10))
										.executes(logged("wand.setslot", AozheCommands::wandSetSlot)))))
				.then(Commands.literal("cast")
						.then(Commands.argument("spell", StringArgumentType.word())
								.executes(logged("cast", AozheCommands::castSpell))))
				.then(Commands.literal("book")
						.then(Commands.literal("give")
								.then(Commands.argument("spell", StringArgumentType.word())
										.then(Commands.argument("quality", StringArgumentType.word())
												.executes(logged("book.give", AozheCommands::bookGive))))))
				.then(Commands.literal("mob")
						.then(Commands.literal("enhance")
								.executes(logged("mob.enhance", ctx -> mobEnhance(ctx, 8)))
								.then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
										.executes(logged("mob.enhance", ctx -> mobEnhance(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))))
						.then(Commands.literal("level")
								.then(Commands.argument("level", IntegerArgumentType.integer(0, 1000000))
										.executes(logged("mob.level", ctx -> mobSetLevel(ctx, IntegerArgumentType.getInteger(ctx, "level"), 8)))
										.then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
												.executes(logged("mob.level", ctx -> mobSetLevel(ctx, IntegerArgumentType.getInteger(ctx, "level"), IntegerArgumentType.getInteger(ctx, "radius"))))))))
				.then(Commands.literal("testsword").executes(logged("testsword", AozheCommands::testSword)))
				.then(Commands.literal("testwand").executes(logged("testwand", AozheCommands::testWand)))
				.then(Commands.literal("testarmor").executes(logged("testarmor", AozheCommands::testArmor)))
				.then(Commands.literal("testdummy").executes(logged("testdummy", AozheCommands::testDummy)))
				.then(Commands.literal("wandtest").executes(logged("wandtest", AozheCommands::wandTest))));
	}

	private static Command<CommandSourceStack> logged(String name, Command<CommandSourceStack> command) {
		return context -> {
			try {
				return command.run(context);
			} catch (Throwable throwable) {
				AozheMod.LOGGER.error("Command /aozhe {} failed", name, throwable);
				throw throwable;
			}
		};
	}

	private static int query(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		AozhePlayerData data = AozheLevelService.data(player);
		double next = AozheLevelService.expToNext(data.level);
		double maxMana = AozheLevelService.maxMana(data);
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.query",
				data.level, fmt(data.exp), fmt(next), fmt(data.mana), fmt(maxMana), data.altarTier,
				fmt(AozheLevelService.maxHealthBonus(data)), fmt(AozheLevelService.attackBonus(data)), data.orePityCounter), false);
		sendConcentration(context.getSource(), player.level(), player.getX(), player.getZ());
		return 1;
	}

	private static int concentration(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		sendConcentration(source, source.getLevel(), source.getPosition().x, source.getPosition().z);
		return 1;
	}

	private static void sendConcentration(CommandSourceStack source, net.minecraft.server.level.ServerLevel level, double x, double z) {
		double normalized = ArcaneConcentration.normalizedAt(level, x, z);
		double concentration = ArcaneConcentration.at(level, x, z);
		double regen = ArcaneConcentration.manaRegenPerSecond(concentration);
		source.sendSuccess(() -> Component.translatable("message.aozhe.concentration",
				fmt(concentration), fmt(AozheConfig.get().arcane.maxConcentration), fmt(normalized * 100.0), fmt(regen)), false);
	}

	private static int expNext(CommandContext<CommandSourceStack> context) {
		int level = IntegerArgumentType.getInteger(context, "level");
		double need = AozheConfig.curve().expToNext(level);
		double exponent = AozheConfig.curve().exponentFor(level);
		String exponentText = exponent < 0.0 ? "EXP_FIXED" : fmt(exponent);
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.expnext", level, fmt(need), exponentText), false);
		return 1;
	}

	private static int curveInfo(CommandContext<CommandSourceStack> context) {
		ExpCurve curve = AozheConfig.curve();
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.curve",
				curve.segments().size(), curve.maxDefinedLevel(), fmt(curve.expFixed()), curve.fixedFromLevel()), false);
		return 1;
	}

	private static int selfTest(CommandContext<CommandSourceStack> context) {
		AozheSelfCheck.Result baseResult = AozheSelfCheck.run();
		AozheSelfCheck.Result natureResult = com.zeroday.aozhe.selfcheck.NatureFeatureSelfCheck.run(context.getSource());
		AozheSelfCheck.Result guildResult = com.zeroday.aozhe.selfcheck.GuildMedalSelfCheck.run();
		AozheSelfCheck.Result flightResult = com.zeroday.aozhe.selfcheck.ArcaneFlightSelfCheck.run();
		AozheSelfCheck.Result holyResult = com.zeroday.aozhe.selfcheck.HolyCannonSelfCheck.run(context.getSource());
		AozheSelfCheck.Result repairerResult = com.zeroday.aozhe.selfcheck.WandRepairerSelfCheck.run();
		AozheSelfCheck.Result slotResult = com.zeroday.aozhe.selfcheck.WandSlotSelfCheck.run();
		AozheSelfCheck.Result cooldownResult = com.zeroday.aozhe.selfcheck.CooldownPersistenceSelfCheck.run();
		AozheSelfCheck.Result flashResult = com.zeroday.aozhe.selfcheck.FlashTrapSelfCheck.run(context.getSource());
		AozheSelfCheck.Result bullResult = com.zeroday.aozhe.selfcheck.GiantBullSelfCheck.run(context.getSource());
		AozheSelfCheck.Result meleeResult = com.zeroday.aozhe.selfcheck.MeleeWeaponSelfCheck.run(context.getSource());
		java.util.List<String> allFailures = new java.util.ArrayList<>(baseResult.failures());
		allFailures.addAll(natureResult.failures());
		allFailures.addAll(guildResult.failures());
		allFailures.addAll(flightResult.failures());
		allFailures.addAll(holyResult.failures());
		allFailures.addAll(repairerResult.failures());
		allFailures.addAll(slotResult.failures());
		allFailures.addAll(cooldownResult.failures());
		allFailures.addAll(flashResult.failures());
		allFailures.addAll(bullResult.failures());
		allFailures.addAll(meleeResult.failures());
		AozheSelfCheck.Result result = new AozheSelfCheck.Result(baseResult.total() + natureResult.total() + guildResult.total() + flightResult.total() + holyResult.total() + repairerResult.total() + slotResult.total() + cooldownResult.total() + flashResult.total() + bullResult.total() + meleeResult.total(), java.util.List.copyOf(allFailures));
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.selftest", result.passed(), result.total()), false);
		for (String failure : result.failures()) {
			AozheMod.LOGGER.error("Aozhe selftest failure: {}", failure);
			context.getSource().sendFailure(Component.literal("FAIL: " + failure));
		}
		return result.failures().isEmpty() ? 1 : 0;
	}

	private static int reload(CommandContext<CommandSourceStack> context) {
		AozheConfig.reload();
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.reload.done",
				AozheConfig.curve().segments().size(), fmt(AozheConfig.curve().expFixed())), false);
		return 1;
	}

	private static int addXp(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		double amount = DoubleArgumentType.getDouble(context, "amount");
		AozheLevelService.addExp(player, amount);
		return 1;
	}

	private static int setLevel(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		AozheLevelService.setLevel(player, IntegerArgumentType.getInteger(context, "level"));
		return 1;
	}

	private static int addLevels(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		AozheLevelService.addLevels(player, IntegerArgumentType.getInteger(context, "delta"));
		return 1;
	}

	private static int setMana(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		AozheLevelService.setMana(player, DoubleArgumentType.getDouble(context, "amount"));
		return 1;
	}

	private static int addMana(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		AozheLevelService.addMana(player, DoubleArgumentType.getDouble(context, "delta"));
		return 1;
	}

	private static int setTier(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		AozheLevelService.setAltarTier(player, IntegerArgumentType.getInteger(context, "tier"));
		return 1;
	}

	private static int setPity(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		AozheLevelService.setOrePity(player, IntegerArgumentType.getInteger(context, "value"));
		return 1;
	}

	private static int wandGive(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		int kind = IntegerArgumentType.getInteger(context, "kind");
		WandQuality quality = WandQuality.byId(StringArgumentType.getString(context, "quality"));
		int level = IntegerArgumentType.getInteger(context, "level");
		ItemStack stack = WandService.createStack(kind, quality, level, player.getRandom());
		WandService.give(player, stack);
		WandData data = WandComponents.getOrDefault(stack);
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.wand.give.done",
				kind, Component.translatable(quality.translationKey()), data.level()), false);
		return 1;
	}

	private static int wandInstall(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof WandItem)) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.wand.need_wand"));
			return 0;
		}
		Identifier spellId = parseSpell(StringArgumentType.getString(context, "spell"));
		if (spellId == null || SpellRegistry.get(spellId) == null) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.spell.unknown"));
			return 0;
		}
		int slot = IntegerArgumentType.getInteger(context, "slot") - 1;
		WandData data = WandComponents.getOrDefault(stack);
		if (slot < 0 || slot >= data.slotCount()) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.spell.slot_invalid", data.slotCount()));
			return 0;
		}
		WandService.installSpell(player, stack, slot, spellId.toString());
		return 1;
	}

	private static int wandUpgrade(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof WandItem)) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.wand.need_wand"));
			return 0;
		}
		WandService.tryUpgrade(player, stack);
		return 1;
	}

	private static int wandSetSlot(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof WandItem)) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.wand.need_wand"));
			return 0;
		}
		WandData data = WandComponents.getOrDefault(stack);
		int slot = IntegerArgumentType.getInteger(context, "slot") - 1;
		if (!WandSelection.setSlot(player, slot, data.slotCount())) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.spell.slot_invalid", data.slotCount()));
			return 0;
		}
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.wand.setslot.done", slot + 1), false);
		return 1;
	}

	private static int castSpell(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		Identifier spellId = parseSpell(StringArgumentType.getString(context, "spell"));
		if (spellId == null || SpellRegistry.get(spellId) == null) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.spell.unknown"));
			return 0;
		}
		SpellCastManager.castFromUi(player, spellId);
		return 1;
	}

	private static int bookGive(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		Identifier spellId = parseSpell(StringArgumentType.getString(context, "spell"));
		if (spellId == null || SpellRegistry.get(spellId) == null) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.spell.unknown"));
			return 0;
		}
		WandQuality quality = WandQuality.byId(StringArgumentType.getString(context, "quality"));
		WandQuality maxQuality = SpellRegistry.maxQuality(spellId);
		if (quality.tier() != maxQuality.tier()) {
			context.getSource().sendFailure(Component.translatable("message.aozhe.book.only_quality",
					SpellRegistry.displayName(spellId), Component.translatable(maxQuality.translationKey())));
			return 0;
		}
		ItemStack stack = com.zeroday.aozhe.item.SkillBookItem.createStack(spellId, quality);
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
		}
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.book.give.done",
				SpellRegistry.displayName(spellId), Component.translatable(quality.translationKey())), false);
		return 1;
	}

	private static int mobEnhance(CommandContext<CommandSourceStack> context, int radius) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		int count = com.zeroday.aozhe.mob.EnhancedMobManager.forceEnhance(player.level(), player, radius);
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.mob.enhance.done", count, radius), false);
		return count > 0 ? 1 : 0;
	}

	private static int mobSetLevel(CommandContext<CommandSourceStack> context, int level, int radius) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		if (!(player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
			return 0;
		}
		int count = 0;
		for (net.minecraft.world.entity.Mob mob : serverLevel.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
				player.getBoundingBox().inflate(radius), net.minecraft.world.entity.Mob::isAlive)) {
			AozheMobLeveling.setLevel(mob, level);
			count++;
		}
		final int total = count;
		context.getSource().sendSuccess(() -> Component.translatable("message.aozhe.mob.level.done", total, level, radius), false);
		return total > 0 ? 1 : 0;
	}

	private static Identifier parseSpell(String raw) {
		return Identifier.tryParse(raw.contains(":") ? raw : "aozhe:" + raw);
	}

	private static int wandTest(CommandContext<CommandSourceStack> context) {
		RandomSource random = RandomSource.create(20261217L);
		StringBuilder summary = new StringBuilder("Wand roll test:");
		boolean ok = true;
		for (WandQuality quality : WandQuality.values()) {
			WandData data = WandRoller.roll(random, quality);
			int attrCount = data.specialAttrs().size();
			boolean countOk = attrCount >= quality.minSpecial() && attrCount <= quality.maxSpecial();
			boolean slotOk = data.slotCount() == 3;
			boolean powerOk = !data.hasSpellPower() || Math.abs(data.spellPowerPercent() - data.spellPowerBase()) < 1.0E-9;
			if (!countOk || !slotOk || !powerOk) {
				ok = false;
			}
			summary.append(" | ").append(quality.id())
					.append(":sp=").append(data.hasSpellPower() ? fmt(data.spellPowerPercent()) : "none")
					.append(",mc=").append(data.hasManaCostReduction() ? fmt(data.manaCostReductionPercent()) : "none")
					.append(",attrs=").append(attrCount);
		}
		WandData high = WandData.defaultData().withLevel(1000);
		boolean capOk = high.slotCount() == WandData.SLOT_CAP;
		boolean spellsOk = SpellRegistry.all().size() >= 2;
		summary.append(" | lvl1000 slots=").append(high.slotCount()).append(" | spells=").append(SpellRegistry.all().size());
		final boolean passed = ok && capOk && spellsOk;
		final String text = (passed ? "PASS " : "FAIL ") + summary;
		context.getSource().sendSuccess(() -> Component.literal(text), false);
		return passed ? 1 : 0;
	}

	/** /aozhe testsword：获得一次性测试用特殊钻石剑（Lv.10固定、传奇品质、200词条、全部15种元素、60%元素祝福）。 */
	private static int testSword(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		net.minecraft.server.level.ServerPlayer player = context.getSource().getPlayerOrException();
		ItemStack sword = com.zeroday.aozhe.melee.MeleeWeaponSystem.createTestSword();
		if (!player.getInventory().add(sword)) {
			player.drop(sword, false, net.minecraft.util.Prediction.SERVER_ONLY);
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.testsword.given"));
		return 1;
	}

	/** /aozhe testdummy：在准星前方4格生成测试假人（100000生命，不移动不反击，空手右键重置）。 */
	private static int testDummy(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		net.minecraft.server.level.ServerPlayer player = context.getSource().getPlayerOrException();
		net.minecraft.world.phys.Vec3 look = player.getViewVector(1.0F).normalize();
		com.zeroday.aozhe.entity.TestDummyEntity dummy = new com.zeroday.aozhe.entity.TestDummyEntity(
				com.zeroday.aozhe.entity.AozheTestDummyEntities.TEST_DUMMY, player.level());
		dummy.setPos(player.getX() + look.x * 4.0, player.getY(), player.getZ() + look.z * 4.0);
		dummy.setYRot(player.getYRot());
		player.level().addFreshEntity(dummy);
		player.sendSystemMessage(Component.translatable("message.aozhe.testdummy.spawned"));
		return 1;
	}

	/** /aozhe testwand：获得测试用特殊法杖（Lv.700传奇、10槽、全23条新版特殊属性、满强化基础属性）。 */
	private static int testWand(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		net.minecraft.server.level.ServerPlayer player = context.getSource().getPlayerOrException();
		ItemStack wand = com.zeroday.aozhe.wand.WandService.createTestWand();
		if (!player.getInventory().add(wand)) {
			player.drop(wand, false, net.minecraft.util.Prediction.SERVER_ONLY);
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.testwand.given", 700));
		return 1;
	}

	/** /aozhe testarmor：获得一整套测试特殊盔甲（四件均为传奇Lv.30、全部48条词条）。 */
	private static int testArmor(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		net.minecraft.server.level.ServerPlayer player = context.getSource().getPlayerOrException();
		ItemStack[] set = {
				new ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET),
				new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE),
				new ItemStack(net.minecraft.world.item.Items.DIAMOND_LEGGINGS),
				new ItemStack(net.minecraft.world.item.Items.DIAMOND_BOOTS)
		};
		for (ItemStack piece : set) {
			com.zeroday.aozhe.armor.ArmorQualitySystem.createTestArmor(piece);
			if (!player.getInventory().add(piece)) {
				player.drop(piece, false, net.minecraft.util.Prediction.SERVER_ONLY);
			}
		}
		player.sendSystemMessage(Component.translatable("message.aozhe.testarmor.given"));
		return 1;
	}

	private static String fmt(double value) {
		if (Math.abs(value) >= 1.0E15) {
			return String.format(Locale.ROOT, "%.0f", value);
		}
		if (value == Math.rint(value)) {
			return Long.toString((long) value);
		}
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
