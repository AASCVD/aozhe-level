package com.zeroday.aozhe.client;

import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import com.zeroday.aozhe.wand.WandComponents;
import com.zeroday.aozhe.wand.WandData;
import com.zeroday.aozhe.wand.WandItem;
import com.zeroday.aozhe.wand.WandSpecialAttr;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/** 客户端本地吟唱特效实体控制器：拉弓吟唱时生成并跟随玩家的自绘特效实体，松开/停止时移除。 */
public final class ChantVfxController {
	private static SpellVfxEntity active;
	// 客户端本地实体没有服务端分配的网络 ID；使用独立负数 ID 避免与已同步实体冲突
	private static int nextClientEntityId = -1_000_000;

	private ChantVfxController() {
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.player == null || minecraft.level == null) {
			discard();
			return;
		}
		LocalPlayer player = minecraft.player;
		ItemStack useStack = player.getUseItem();
		boolean using = player.isUsingItem() && useStack.getItem() instanceof WandItem;
		int kind = 0;
		float progress = 0.0F;
		if (using) {
			WandData wand = WandComponents.getOrDefault(useStack);
			int slots = wand.slotCount();
			int selected = WandClientState.selectedSlot;
			if (selected < 0 || selected >= slots) {
				selected = 0;
			}
			kind = SpellIcons.kindOf(wand.installedAt(selected));
			String overrideSpell = WandClientState.chantSpellId();
			if (overrideSpell != null) {
				kind = SpellIcons.kindOf(overrideSpell);
				progress = WandClientState.chantProgress();
			} else if (kind > 0) {
				double baseTicks = kind == 1 ? 46.0 : 30.0;
				double speed = 1.0 + Math.max(0.0, Math.min(200.0, wand.special(WandSpecialAttr.CAST_SPEED))) / 100.0;
				speed *= 1.20;
				double qualityFactor = 1.0 - Math.max(0.0, Math.min(0.90, wand.qualityEnum().chantTimeReduction()));
				long required = Math.max(1L, (long) Math.ceil(baseTicks * qualityFactor / speed));
				int used = 72000 - player.getUseItemRemainingTicks();
				progress = (float) Math.max(0.0, Math.min(1.0, used / (double) required));
			}
		}
		if (kind == 0) {
			discard();
			return;
		}
		EntityType<SpellVfxEntity> type = kind == 1 ? SpellVfxEntities.CHANT_HEAL_VFX : SpellVfxEntities.CHANT_BLADE_VFX;
		if (active == null || active.isRemoved() || active.getType() != type) {
			discard();
			active = new SpellVfxEntity(type, minecraft.level);
			active.setId(nextClientEntityId--);
			if (nextClientEntityId < -2_000_000_000) {
				nextClientEntityId = -1_000_000;
			}
			active.setPos(player.getX(), player.getY(), player.getZ());
			active.setOldPosAndRot();
			minecraft.level.addEntity(active);
		}
		active.setPos(player.getX(), player.getY(), player.getZ());
		active.setOldPosAndRot();
		active.clientProgress = progress;
	}

	private static void discard() {
		if (active != null) {
			active.discard();
			active = null;
		}
	}
}
