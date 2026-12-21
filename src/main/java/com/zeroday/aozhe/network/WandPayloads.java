package com.zeroday.aozhe.network;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.spell.SpellCastManager;
import com.zeroday.aozhe.spell.SpellRegistry;
import com.zeroday.aozhe.spell.WandSelection;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandService;
import com.zeroday.aozhe.menu.FocusTableMenu;
import com.zeroday.aozhe.menu.ArcanumTableMenu;
import com.zeroday.aozhe.spell.SpellService;
import com.zeroday.aozhe.menu.AltarMenu;
import com.zeroday.aozhe.altar.AltarService;
import com.zeroday.aozhe.menu.WandRepairerMenu;
import com.zeroday.aozhe.wand.WandRepairerService;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

/** 法杖相关 C2S 数据包：切换法术槽、G 界面施法、装入法术。 */
public final class WandPayloads {
	private WandPayloads() {
	}

	public record SelectSlot(int slot) implements CustomPacketPayload {
		public static final Type<SelectSlot> TYPE = new Type<>(AozheMod.id("select_slot"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SelectSlot> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> buf.writeVarInt(payload.slot()),
				buf -> new SelectSlot(buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：权威选中法术槽位（0 基），切换后与加入/重生时下发，修正任何会话残留。 */
	public record SlotSelected(int slot) implements CustomPacketPayload {
		public static final Type<SlotSelected> TYPE = new Type<>(AozheMod.id("slot_selected"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SlotSelected> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> buf.writeVarInt(payload.slot()),
				buf -> new SlotSelected(buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record CastSpell(Identifier spellId) implements CustomPacketPayload {
		public static final Type<CastSpell> TYPE = new Type<>(AozheMod.id("cast_spell"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CastSpell> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> buf.writeUtf(payload.spellId().toString()),
				buf -> new CastSpell(Identifier.parse(buf.readUtf())));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record InstallSpell(Identifier spellId) implements CustomPacketPayload {
		public static final Type<InstallSpell> TYPE = new Type<>(AozheMod.id("install_spell"));
		public static final StreamCodec<RegistryFriendlyByteBuf, InstallSpell> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> buf.writeUtf(payload.spellId().toString()),
				buf -> new InstallSpell(Identifier.parse(buf.readUtf())));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：聚法台界面点击强化主手法杖。 */
	public record UpgradeWand() implements CustomPacketPayload {
		public static final Type<UpgradeWand> TYPE = new Type<>(AozheMod.id("upgrade_wand"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeWand> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
				},
				buf -> new UpgradeWand());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：奥法法杖修复器界面点击修复。 */
	public record RepairWand() implements CustomPacketPayload {
		public static final Type<RepairWand> TYPE = new Type<>(AozheMod.id("repair_wand"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RepairWand> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
				},
				buf -> new RepairWand());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：近战武器升级台界面点击升级。 */
	public record UpgradeMeleeWeapon() implements CustomPacketPayload {
		public static final Type<UpgradeMeleeWeapon> TYPE = new Type<>(AozheMod.id("upgrade_melee_weapon"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeMeleeWeapon> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
				},
				buf -> new UpgradeMeleeWeapon());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：奥秘台界面升级选中的已学习法术。 */
	public record UpgradeSpell(String spellId) implements CustomPacketPayload {
		public static final Type<UpgradeSpell> TYPE = new Type<>(AozheMod.id("upgrade_spell"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeSpell> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> buf.writeUtf(payload.spellId() == null ? "" : payload.spellId()),
				buf -> new UpgradeSpell(buf.readUtf()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：自由属性加点 +1 点。 */
	public record AllocateAttribute(String attributeKey) implements CustomPacketPayload {
		public static final Type<AllocateAttribute> TYPE = new Type<>(AozheMod.id("allocate_attribute"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AllocateAttribute> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> buf.writeUtf(payload.attributeKey() == null ? "" : payload.attributeKey()),
				buf -> new AllocateAttribute(buf.readUtf()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：重置全部自由属性加点。 */
	public record ResetAttributes() implements CustomPacketPayload {
		public static final Type<ResetAttributes> TYPE = new Type<>(AozheMod.id("reset_attributes"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ResetAttributes> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
				},
				buf -> new ResetAttributes());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：同步某法术冷却剩余 tick，用于在冷却期间禁止进入拉弓/吟唱状态。 */
	public record SpellCooldown(Identifier spellId, int ticks) implements CustomPacketPayload {
		public static final Type<SpellCooldown> TYPE = new Type<>(AozheMod.id("spell_cooldown"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SpellCooldown> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
					buf.writeUtf(payload.spellId().toString());
					buf.writeVarInt(Math.max(0, payload.ticks()));
				},
				buf -> new SpellCooldown(Identifier.parse(buf.readUtf()), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：G 界面/API 施法成功进入吟唱，用于播放法杖拉弓（BOW）动画与吟唱特效。 */
	public record ChantStart(Identifier spellId, int ticks) implements CustomPacketPayload {
		public static final Type<ChantStart> TYPE = new Type<>(AozheMod.id("chant_start"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChantStart> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
					buf.writeUtf(payload.spellId().toString());
					buf.writeVarInt(Math.max(1, payload.ticks()));
				},
				buf -> new ChantStart(Identifier.parse(buf.readUtf()), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：拒绝本次法杖使用（冷却中等），立即取消客户端预测开始的拉弓/BOW 姿态与吟唱视觉。 */
	public record ChantCancel() implements CustomPacketPayload {
		public static final Type<ChantCancel> TYPE = new Type<>(AozheMod.id("chant_cancel"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChantCancel> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
				},
				buf -> new ChantCancel());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：打开奥者指南界面。 */
	public record OpenGuideBook() implements CustomPacketPayload {
		public static final Type<OpenGuideBook> TYPE = new Type<>(AozheMod.id("open_guide_book"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenGuideBook> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
				},
				buf -> new OpenGuideBook());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：傻瓜蛋白屏（holdTicks 全白，fadeTicks 缓慢淡化）。 */
	public record FlashBlind(int holdTicks, int fadeTicks) implements CustomPacketPayload {
		public static final Type<FlashBlind> TYPE = new Type<>(AozheMod.id("flash_blind"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FlashBlind> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
					buf.writeVarInt(payload.holdTicks());
					buf.writeVarInt(payload.fadeTicks());
				},
				buf -> new FlashBlind(buf.readVarInt(), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：圣光炮持续引导状态（控制视角灵敏度降低）。 */
	public record HolyCannonState(boolean channeling) implements CustomPacketPayload {
		public static final Type<HolyCannonState> TYPE = new Type<>(AozheMod.id("holy_cannon_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HolyCannonState> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> buf.writeBoolean(payload.channeling()),
				buf -> new HolyCannonState(buf.readBoolean()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 服务端 → 客户端：仅向该玩家显示洞察之眼发现的隐藏陷阱标记位置。 */
	public record RevealTraps(List<Vec3> positions) implements CustomPacketPayload {
		public static final Type<RevealTraps> TYPE = new Type<>(AozheMod.id("reveal_traps"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RevealTraps> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
					buf.writeVarInt(payload.positions().size());
					for (Vec3 pos : payload.positions()) {
						buf.writeDouble(pos.x);
						buf.writeDouble(pos.y);
						buf.writeDouble(pos.z);
					}
				},
				buf -> {
					int count = buf.readVarInt();
					List<Vec3> list = new ArrayList<>(count);
					for (int i = 0; i < count; i++) {
						list.add(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
					}
					return new RevealTraps(list);
				});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** 客户端 → 服务端：祭坛界面点击升级祭坛。 */
	public record UpgradeAltar() implements CustomPacketPayload {
		public static final Type<UpgradeAltar> TYPE = new Type<>(AozheMod.id("upgrade_altar"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeAltar> STREAM_CODEC = StreamCodec.of(
				(buf, payload) -> {
				},
				buf -> new UpgradeAltar());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(SpellCooldown.TYPE, SpellCooldown.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChantStart.TYPE, ChantStart.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChantCancel.TYPE, ChantCancel.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RevealTraps.TYPE, RevealTraps.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenGuideBook.TYPE, OpenGuideBook.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FlashBlind.TYPE, FlashBlind.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HolyCannonState.TYPE, HolyCannonState.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SlotSelected.TYPE, SlotSelected.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.zeroday.aozhe.network.CustomVfxPayload.TYPE, com.zeroday.aozhe.network.CustomVfxPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SelectSlot.TYPE, SelectSlot.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CastSpell.TYPE, CastSpell.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(InstallSpell.TYPE, InstallSpell.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(UpgradeWand.TYPE, UpgradeWand.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RepairWand.TYPE, RepairWand.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(UpgradeMeleeWeapon.TYPE, UpgradeMeleeWeapon.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(UpgradeSpell.TYPE, UpgradeSpell.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(UpgradeAltar.TYPE, UpgradeAltar.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AllocateAttribute.TYPE, AllocateAttribute.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ResetAttributes.TYPE, ResetAttributes.STREAM_CODEC);

		ServerPlayNetworking.registerGlobalReceiver(SelectSlot.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			ItemStack stack = player.getMainHandItem();
			if (!(stack.getItem() instanceof WandItem)) {
				return;
			}
			int slots = WandComponents.getOrDefault(stack).slotCount();
			int targetSlot = WandSelection.normalizeSlot(payload.slot(), slots);
			WandSelection.setSlot(player, targetSlot, slots);
			ServerPlayNetworking.send(player, new SlotSelected(targetSlot));
			// 切换法术后立刻重发所有冷却，避免客户端按旧槽位判断导致冷却中被允许拉弓
			SpellCastManager.syncCooldowns(player);
		});
		ServerPlayNetworking.registerGlobalReceiver(CastSpell.TYPE, (payload, context) -> {
			SpellCastManager.castFromUi(context.player(), payload.spellId());
		});
		ServerPlayNetworking.registerGlobalReceiver(InstallSpell.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			ItemStack stack = player.getMainHandItem();
			if (!(stack.getItem() instanceof WandItem)) {
				player.sendSystemMessage(Component.translatable("message.aozhe.wand.need_wand"));
				return;
			}
			if (SpellRegistry.get(payload.spellId()) == null) {
				return;
			}
			WandData data = WandComponents.getOrDefault(stack);
			int slot = WandSelection.get(player, data.slotCount());
			WandService.installSpell(player, stack, slot, payload.spellId().toString());
		});
		ServerPlayNetworking.registerGlobalReceiver(UpgradeWand.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof FocusTableMenu focusMenu) {
				WandService.tryUpgradeStation(player, focusMenu);
				return;
			}
			ItemStack stack = player.getMainHandItem();
			if (!(stack.getItem() instanceof WandItem)) {
				player.sendSystemMessage(Component.translatable("message.aozhe.wand.need_wand"));
				return;
			}
			WandService.tryUpgrade(player, stack);
		});
		ServerPlayNetworking.registerGlobalReceiver(RepairWand.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof WandRepairerMenu repairMenu) {
				WandRepairerService.tryRepair(player, repairMenu);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(UpgradeMeleeWeapon.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof com.zeroday.aozhe.menu.MeleeUpgradeMenu upgradeMenu) {
				com.zeroday.aozhe.melee.MeleeUpgradeService.tryUpgrade(player, upgradeMenu);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(UpgradeSpell.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof ArcanumTableMenu arcanumMenu) {
				SpellService.tryUpgrade(player, arcanumMenu, payload.spellId());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(UpgradeAltar.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof AltarMenu) {
				AltarService.tryUpgradeFromMenu(player);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(AllocateAttribute.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			com.zeroday.aozhe.AozhePlayerData data = com.zeroday.aozhe.AozheLevelService.data(player);
			String key = payload.attributeKey();
			if (com.zeroday.aozhe.AozheLevelService.allocateAttribute(player, key)) {
				player.sendSystemMessage(Component.translatable("message.aozhe.attributes.added",
						Component.translatable("screen.aozhe.attributes." + key),
						com.zeroday.aozhe.AozheLevelService.availableAttributePoints(data)));
			} else if (!com.zeroday.aozhe.AozheLevelService.ATTRIBUTE_KEYS.contains(key)) {
				player.sendSystemMessage(Component.translatable("message.aozhe.attributes.invalid"));
			} else {
				player.sendSystemMessage(Component.translatable("message.aozhe.attributes.no_points"));
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(ResetAttributes.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			com.zeroday.aozhe.AozheLevelService.resetAttributes(player);
			player.sendSystemMessage(Component.translatable("message.aozhe.attributes.reset"));
		});
	}

	/** 加入/重生时把服务端保存的选中槽位（默认 0）下发给客户端，覆盖可能残留在静态字段里的旧会话值。 */
	public static void syncSelectedSlot(ServerPlayer player) {
		if (player == null) {
			return;
		}
		ServerPlayNetworking.send(player, new SlotSelected(WandSelection.getRawSlot(player)));
	}
}
