package com.zeroday.aozhe.api;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** 其他模组可注册的全局事件钩子；监听器异常被隔离，不影响主流程与其他监听器。 */
public final class AozheEventApi {
	public record LevelUpEvent(ServerPlayer player, int oldLevel, int newLevel) {}
	public record AltarUpgradeEvent(ServerPlayer player, int oldTier, int newTier) {}
	public record SpellCastEvent(ServerPlayer player, Identifier spellId) {}
	public record MeleeHitEvent(ServerPlayer attacker, LivingEntity target, float finalDamage) {}
	public record KillEvent(ServerPlayer killer, LivingEntity victim, int victimLevel, double awardedXp) {}
	public record LootGenerateEvent(ItemStack stack, int sourceLevel, String source) {}

	private static final List<Consumer<LevelUpEvent>> LEVEL_UP = new CopyOnWriteArrayList<>();
	private static final List<Consumer<AltarUpgradeEvent>> ALTAR_UPGRADE = new CopyOnWriteArrayList<>();
	private static final List<Consumer<SpellCastEvent>> SPELL_CAST = new CopyOnWriteArrayList<>();
	private static final List<Consumer<MeleeHitEvent>> MELEE_HIT = new CopyOnWriteArrayList<>();
	private static final List<Consumer<KillEvent>> KILL = new CopyOnWriteArrayList<>();
	private static final List<Consumer<LootGenerateEvent>> LOOT = new CopyOnWriteArrayList<>();

	private AozheEventApi() {}

	public static void onLevelUp(Consumer<LevelUpEvent> listener) { LEVEL_UP.add(listener); }
	public static void onAltarUpgrade(Consumer<AltarUpgradeEvent> listener) { ALTAR_UPGRADE.add(listener); }
	public static void onSpellCast(Consumer<SpellCastEvent> listener) { SPELL_CAST.add(listener); }
	public static void onMeleeHit(Consumer<MeleeHitEvent> listener) { MELEE_HIT.add(listener); }
	public static void onKill(Consumer<KillEvent> listener) { KILL.add(listener); }
	public static void onLootGenerate(Consumer<LootGenerateEvent> listener) { LOOT.add(listener); }

	public static void fireLevelUp(ServerPlayer player, int oldLevel, int newLevel) {
		if (oldLevel == newLevel) return;
		LevelUpEvent e = new LevelUpEvent(player, oldLevel, newLevel);
		for (Consumer<LevelUpEvent> l : LEVEL_UP) { try { l.accept(e); } catch (RuntimeException ignored) {} }
	}
	public static void fireAltarUpgrade(ServerPlayer player, int oldTier, int newTier) {
		if (oldTier == newTier) return;
		AltarUpgradeEvent e = new AltarUpgradeEvent(player, oldTier, newTier);
		for (Consumer<AltarUpgradeEvent> l : ALTAR_UPGRADE) { try { l.accept(e); } catch (RuntimeException ignored) {} }
	}
	public static void fireSpellCast(ServerPlayer player, Identifier spellId) {
		SpellCastEvent e = new SpellCastEvent(player, spellId);
		for (Consumer<SpellCastEvent> l : SPELL_CAST) { try { l.accept(e); } catch (RuntimeException ignored) {} }
	}
	public static void fireMeleeHit(ServerPlayer attacker, LivingEntity target, float dmg) {
		MeleeHitEvent e = new MeleeHitEvent(attacker, target, dmg);
		for (Consumer<MeleeHitEvent> l : MELEE_HIT) { try { l.accept(e); } catch (RuntimeException ignored) {} }
	}
	public static void fireKill(ServerPlayer killer, LivingEntity victim, int victimLevel, double xp) {
		KillEvent e = new KillEvent(killer, victim, victimLevel, xp);
		for (Consumer<KillEvent> l : KILL) { try { l.accept(e); } catch (RuntimeException ignored) {} }
	}
	public static void fireLootGenerate(ItemStack stack, int sourceLevel, String source) {
		LootGenerateEvent e = new LootGenerateEvent(stack, sourceLevel, source);
		for (Consumer<LootGenerateEvent> l : LOOT) { try { l.accept(e); } catch (RuntimeException ignored) {} }
	}
}
