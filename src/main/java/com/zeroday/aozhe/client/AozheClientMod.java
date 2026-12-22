package com.zeroday.aozhe.client;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.network.WandPayloads;
import com.zeroday.aozhe.registry.AozheBlocks;
import com.zeroday.aozhe.registry.AozheMenus;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.gui.screens.MenuScreens;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/** 客户端入口：注册奥者 HUD 元素。 */
public final class AozheClientMod implements ClientModInitializer {
	private static int revealMarkerEntityId = -2_000_000;
	// 26.3 输入层使用 SDL：InputConstants.isKeyDown(int) 参数是 SDL scancode，不是 GLFW keycode。
	private static final int KEY_LEFT_ALT = 226;  // SDL_SCANCODE_LALT
	private static final int KEY_RIGHT_ALT = 230; // SDL_SCANCODE_RALT
	private static final int KEY_G = 10;          // SDL_SCANCODE_G

	@Override
	public void onInitializeClient() {
		MeleeWeaponTooltip.register();
		ArmorQualityTooltip.register();
		MeleeAffixPanel.register();
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, AozheMod.id("hud"), new AozheHudElement());
		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, AozheMod.id("flash_overlay"), new FlashOverlay());
		// 自绘法术特效实体渲染器（世界空间几何，不使用原版粒子）
		EntityRendererRegistry.register(SpellVfxEntities.HEAL_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.BLADE_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.HIT_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.CHANT_HEAL_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.CHANT_BLADE_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.THUNDER_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.SHIELD_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.ICE_FIELD_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.VINE_FIELD_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.THORNS_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.WIND_STEP_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.FIRE_OIL_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.SHOCK_ARROW_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.FROST_CHILL_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.THUNDER_SPEAR_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.THUNDER_CHAIN_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.THUNDER_CHAIN_STRIKE_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.FROST_BURST_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.STONE_WALL_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.MIRROR_SHIELD_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.MIRROR_BURST_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.REVEALED_TRAP_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.INSIGHT_EYE_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.FROST_ARMOR_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.FROST_ARMOR_TRIGGER_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.SHADOW_STEP_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.BANNER_BURST_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.FALLING_ICE_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.GUILD_SHIELD_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.HOLY_BEAM_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.HOLY_BLESSING_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(SpellVfxEntities.NATURE_ORB_VFX, SpellVfxRenderer::new);
				EntityRendererRegistry.register(SpellVfxEntities.ARCANE_ORB_VFX, SpellVfxRenderer::new);
				EntityRendererRegistry.register(SpellVfxEntities.NATURE_ATTACK_VFX, SpellVfxRenderer::new);
				EntityRendererRegistry.register(SpellVfxEntities.NATURE_DOMAIN_VFX, SpellVfxRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheBannerEntities.TAUNT_BANNER, AozheBannerRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheIceDemonEntities.ICE_DEMON,
				IceDemonRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheNatureEntities.NATURE_SPIRIT,
				NatureSpiritRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheGiantBullEntities.GIANT_BULL,
				GiantBullRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheTestDummyEntities.TEST_DUMMY,
				TestDummyRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheGuildEntities.GUILD_CORE,
				GuildCoreRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheOrbEntities.MANA_ORB,
				ctx -> new AozheOrbRenderer(ctx, com.zeroday.aozhe.AozheMod.id("textures/entity/mana_orb.png")));
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheOrbEntities.EXP_ORB,
				ctx -> new AozheOrbRenderer(ctx, com.zeroday.aozhe.AozheMod.id("textures/entity/exp_orb.png")));
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheBottleEntities.MANA_BOTTLE,
				net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
		EntityRendererRegistry.register(com.zeroday.aozhe.entity.AozheBottleEntities.EXP_BOTTLE,
				net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
		MenuScreens.register(AozheMenus.FOCUS_TABLE, FocusTableScreen::new);
		MenuScreens.register(AozheMenus.ARCANUM_TABLE, ArcanumTableScreen::new);
		MenuScreens.register(AozheMenus.ALTAR, AltarScreen::new);
		MenuScreens.register(AozheMenus.WAND_REPAIRER, WandRepairerScreen::new);
		MenuScreens.register(AozheMenus.MELEE_UPGRADE_TABLE, MeleeUpgradeScreen::new);
		MenuScreens.register(AozheMenus.MANA_CONDENSER, ManaCondenserScreen::new);
		// 生存背包 + 创造模式物品栏的“创造背包”页（isInventoryOpen）：显示真实可点击的“属性加点”入口。
		// 生存/创造背包页入口均放在面板右侧外沿（不再压住头盔槽或首格）；空间不足时退到左侧外沿。
		// 创造模式“拿方块”物品列表页不显示、也不拦截点击。
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof InventoryScreen) && !(screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen)) {
				return;
			}
			com.zeroday.aozhe.mixin.client.ContainerScreenAccessor accessor =
					(com.zeroday.aozhe.mixin.client.ContainerScreenAccessor) screen;
			java.util.function.BooleanSupplier shown = screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen creative
					? creative::isInventoryOpen : () -> true;
			boolean survivalInventory = screen instanceof InventoryScreen;
			int buttonX = AttributeEntryPlacement.x(survivalInventory, accessor.aozhe$leftPos(),
					accessor.aozhe$imageWidth(), scaledWidth);
			int buttonY = AttributeEntryPlacement.y(accessor.aozhe$topPos());
			AttributeEntryButton button = new AttributeEntryButton(buttonX, buttonY, shown);
			com.zeroday.aozhe.mixin.client.ScreenAccessor screenAccessor =
					(com.zeroday.aozhe.mixin.client.ScreenAccessor) screen;
			screenAccessor.aozhe$children().add(button);
			screenAccessor.aozhe$renderables().add(button);
		});
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) ->
				ScreenEvents.afterForeground(screen).register((s, graphics, mouseX, mouseY, partialTick) ->
						FlashOverlay.render(graphics, s.width, s.height)));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.SpellCooldown.TYPE, (payload, context) ->
				context.client().execute(() -> WandClientState.setCooldown(payload.spellId().toString(), payload.ticks())));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.ChantStart.TYPE, (payload, context) ->
				context.client().execute(() -> WandClientState.startChantVisual(context.client(), payload.spellId().toString(), payload.ticks())));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.ChantCancel.TYPE, (payload, context) ->
				context.client().execute(() -> WandClientState.stopChantVisual(context.client())));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.OpenGuideBook.TYPE, (payload, context) ->
				context.client().execute(() -> context.client().gui.setScreen(new GuideBookScreen())));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.FlashBlind.TYPE, (payload, context) ->
				context.client().execute(() -> FlashOverlay.trigger(payload.holdTicks(), payload.fadeTicks())));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.HolyCannonState.TYPE, (payload, context) ->
				context.client().execute(() -> HolyCannonClient.setChanneling(payload.channeling())));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.RevealTraps.TYPE, (payload, context) ->
				context.client().execute(() -> {
					Minecraft client = context.client();
					if (client.level == null) {
						return;
					}
					for (net.minecraft.world.phys.Vec3 pos : payload.positions()) {
						com.zeroday.aozhe.entity.SpellVfxEntity entity = new com.zeroday.aozhe.entity.SpellVfxEntity(
								com.zeroday.aozhe.entity.SpellVfxEntities.REVEALED_TRAP_VFX, client.level);
						entity.setId(revealMarkerEntityId--);
						if (revealMarkerEntityId < -1_500_000_000) {
							revealMarkerEntityId = -2_000_000;
						}
						entity.setPos(pos.x, pos.y, pos.z);
						entity.setOldPosAndRot();
						client.level.addEntity(entity);
					}
				}));
		ClientPlayNetworking.registerGlobalReceiver(com.zeroday.aozhe.network.GuildPayloads.GuildState.TYPE,
				(payload, context) -> context.client().execute(() -> GuildCoreScreen.receive(payload)));
		ClientPlayNetworking.registerGlobalReceiver(com.zeroday.aozhe.network.GuildPayloads.CoreTemplateState.TYPE,
				(payload, context) -> context.client().execute(() -> GuildCoreTemplateScreen.receive(payload)));
		ClientPlayNetworking.registerGlobalReceiver(com.zeroday.aozhe.network.GuildPayloads.GuildMedalState.TYPE,
				(payload, context) -> context.client().execute(() -> GuildMedalScreen.receive(payload)));
		ClientPlayNetworking.registerGlobalReceiver(WandPayloads.SlotSelected.TYPE,
				(payload, context) -> context.client().execute(() -> WandClientState.setSelectedSlot(payload.slot())));
		ClientPlayNetworking.registerGlobalReceiver(com.zeroday.aozhe.network.CustomVfxPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (context.client().level == null) return;
					com.zeroday.aozhe.api.client.SpellVfxRenderer renderer =
							com.zeroday.aozhe.api.client.AozheClientApi.getSpellVfx(payload.id().toString());
					if (renderer != null) {
						try { renderer.onVfx(context.client().level, payload.x(), payload.y(), payload.z()); }
						catch (RuntimeException ignored) {}
					}
				}));
		// Alt + 滚轮：切换法杖法术槽并拦截默认快捷栏滚动
		ClientHotbarScrollEvents.ALLOW.register((inventory, selected, newSelected, scrollX, scrollY) -> {
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.player == null || minecraft.gui.screen() != null || !isAltDown()) {
				return true;
			}
			ItemStack stack = minecraft.player.getMainHandItem();
			if (!(stack.getItem() instanceof WandItem)) {
				return true;
			}
			WandData data = WandComponents.getOrDefault(stack);
			int delta = scrollY > 0.0 ? -1 : 1;
			int targetSlot = WandClientState.cycle(data.slotCount(), delta);
			ClientPlayNetworking.send(new WandPayloads.SelectSlot(targetSlot));
			return false;
		});
		// G 键：打开法术界面
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			FlashOverlay.tick();
			WandClientState.tickChantVisual(client);
			ChantVfxController.tick(client);
			if (client.player == null) {
				WandClientState.gWasDown = false;
				WandClientState.resetForSession(client);
				HolyCannonClient.setChanneling(false);
				return;
			}
			boolean down = InputConstants.isKeyDown(KEY_G);
			if (down && !WandClientState.gWasDown) {
				if (client.gui.screen() instanceof WandSpellScreen) {
					client.gui.setScreen(null);
				} else if (client.gui.screen() == null) {
					// 不再要求主手必须持有法杖；没有法杖或法术未学习时由服务端提示
					client.gui.setScreen(new WandSpellScreen());
				}
			}
			WandClientState.gWasDown = down;
		});
		AozheMod.LOGGER.info("Aozhe client HUD registered");
	}

	private static boolean isAltDown() {
		return InputConstants.isKeyDown(KEY_LEFT_ALT) || InputConstants.isKeyDown(KEY_RIGHT_ALT);
	}

}
