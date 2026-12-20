package com.zeroday.aozhe.mixin.client;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheMobLeveling;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 客户端头顶信息：在生物名字标签位置显示两行——
 * 上行“Lv.等级 名称”，下行“攻击 / 生命(当前/上限) / 法力(当前/上限)”。
 * 利用原版 EntityRenderState 的 scoreText（上行）与 nameTag（下行）两个渲染槽位，不做自定义世界渲染。
 * 结果按实体 id + 数值签名缓存，数值未变化时直接复用 Component，避免逐帧创建文本造成 GC 抖动。
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	private static final double AOZHE_MAX_DISTANCE_SQ = 28.0 * 28.0;
	private static final String[] UNITS = {"K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc"};
	private static final Map<Integer, TagCache> CACHE = new HashMap<>();
	private static final Map<EntityType<?>, Component> TYPE_NAMES = new HashMap<>();

	private static final class TagCache {
		private int level;
		private long healthHalf;
		private long maxHealthTenth;
		private long attackTenth;
		private long manaWhole;
		private long maxManaTenth;
		private Component nameSource;
		private Component title;
		private Component stats;
		private Vec3 attachment;
	}

	@Inject(
			method = "extractNameTags(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL"))
	private void aozhe$showMobStats(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (!(entity instanceof Mob mob)) {
			return;
		}
		if (state.distanceToCameraSq > AOZHE_MAX_DISTANCE_SQ) {
			return;
		}
		Integer storedLevel = AozheAttachments.mobLevel(mob);
		int level = storedLevel == null ? 0 : storedLevel;
		double maxMana = AozheMobLeveling.maxManaFor(level);
		Double storedMana = AozheAttachments.mobMana(mob);
		double mana = storedMana == null ? maxMana : Math.max(0.0, Math.min(maxMana, storedMana));
		double syncedAttack = AozheAttachments.mobAttackSync(mob);
		double attack = storedLevel != null && syncedAttack > 0.0
				? syncedAttack
				: (mob.getAttribute(Attributes.ATTACK_DAMAGE) != null ? mob.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0.0);
		double health = mob.getHealth();
		double maxHealth = mob.getMaxHealth();

		Component customName = entity.getCustomName();
		Component nameSource = customName != null ? customName : typeName(entity.getType());

		long healthHalf = Math.round(health * 2.0);
		long maxHealthTenth = Math.round(maxHealth * 10.0);
		long attackTenth = Math.round(attack * 10.0);
		long manaWhole = Math.round(mana);
		long maxManaTenth = Math.round(maxMana * 10.0);

		TagCache cache = CACHE.get(entity.getId());
		if (cache == null || cache.level != level || cache.nameSource != nameSource
				|| cache.healthHalf != healthHalf || cache.maxHealthTenth != maxHealthTenth
				|| cache.attackTenth != attackTenth || cache.manaWhole != manaWhole || cache.maxManaTenth != maxManaTenth) {
			if (cache == null || CACHE.size() > 1024) {
				if (CACHE.size() > 1024) {
					CACHE.clear();
				}
				cache = new TagCache();
				CACHE.put(entity.getId(), cache);
			}
			cache.level = level;
			cache.healthHalf = healthHalf;
			cache.maxHealthTenth = maxHealthTenth;
			cache.attackTenth = attackTenth;
			cache.manaWhole = manaWhole;
			cache.maxManaTenth = maxManaTenth;
			cache.nameSource = nameSource;
			cache.attachment = null;
			cache.title = Component.translatable("hud.aozhe.mob.title", level, nameSource);
			cache.stats = Component.translatable("hud.aozhe.mob.stats",
					format(attack), format(health), format(maxHealth), format(mana), format(maxMana));
		}

		Vec3 attachment = state.nameTagAttachment;
		if (attachment == null) {
			if (cache.attachment == null) {
				cache.attachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks));
			}
			attachment = cache.attachment;
			if (attachment == null) {
				return;
			}
			state.nameTagAttachment = attachment;
		}
		// 原版渲染顺序：scoreText 在上，nameTag 在下
		state.scoreText = cache.title;
		state.nameTag = cache.stats;
	}

	private static Component typeName(EntityType<?> type) {
		Component name = TYPE_NAMES.get(type);
		if (name == null) {
			if (TYPE_NAMES.size() > 512) {
				TYPE_NAMES.clear();
			}
			name = type.getDescription();
			TYPE_NAMES.put(type, name);
		}
		return name;
	}

	private static String format(double value) {
		if (!(value > 0.0) || !Double.isFinite(value)) {
			return "0";
		}
		if (value < 1000.0) {
			if (Math.abs(value - Math.rint(value)) < 1.0E-4) {
				return Long.toString((long) Math.rint(value));
			}
			return String.format(Locale.ROOT, "%.1f", value);
		}
		double scaled = value;
		int unit = -1;
		while (scaled >= 1000.0 && unit < UNITS.length - 1) {
			scaled /= 1000.0;
			unit++;
		}
		String number;
		if (scaled >= 100.0) {
			number = String.format(Locale.ROOT, "%.0f", scaled);
		} else if (scaled >= 10.0) {
			number = String.format(Locale.ROOT, "%.1f", scaled);
		} else {
			number = String.format(Locale.ROOT, "%.2f", scaled);
		}
		return number + UNITS[unit];
	}
}
