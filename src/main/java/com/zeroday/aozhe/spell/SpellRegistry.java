package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SpellRegistry {
	private static final Map<Identifier, Spell> SPELLS = new LinkedHashMap<>();

	private SpellRegistry() {
	}

	public static synchronized void register(Spell spell) {
		SPELLS.put(spell.id(), spell);
	}

	public static synchronized Spell get(Identifier id) {
		return SPELLS.get(id);
	}

	public static synchronized Collection<Spell> all() {
		return Collections.unmodifiableCollection(new LinkedHashMap<>(SPELLS).values());
	}

	public static void bootstrap() {
		register(new RejuvenationSpell());
		register(new BladeSpell());
		register(new ThunderSpell());
		register(new PaladinShieldSpell());
		register(new IceHammerSpell());
		register(new VineFieldSpell());
		register(new ThornsSkinSpell());
		register(new WindStepSpell());
		register(new FireOilSpell());
		register(new StoneWallSpell());
		register(new PurifySpell());
		register(new ShockArrowSpell());
		register(new FrostTrapSpell());
		register(new ThunderSpearSpell());
		register(new MirrorReflectionSpell());
		register(new InsightEyeSpell());
		register(new FrostArmorSpell());
		register(new ShadowStepSpell());
		register(new TauntBannerSpell());
		register(new FallingIceSpell());
		register(new FlashTrapSpell());
		register(new HolyCannonSpell());
		register(new HolyBlessingSpell());
		register(new NatureBurstSpell());
		register(new ArcaneFlightSpell());
		register(new ArcaneOrbSpell());
		register(new UtilitySpells.FeatherFallSpell());
		register(new UtilitySpells.WaterStrideSpell());
		register(new UtilitySpells.CraftsmanBlessingSpell());
		register(new UtilitySpells.MendingRainSpell());
		register(new UtilitySpells.OreSenseSpell());
		register(new UtilitySpells.ArcaneSightSpell());
		NatureAttackSpells.registerAll();
		register(new NatureDomainSpell());
	}

	public static Component displayName(String spellId) {
		Identifier id = Identifier.tryParse(spellId);
		if (id == null) {
			return Component.literal(String.valueOf(spellId));
		}
		return Component.translatable("spell." + id.getNamespace() + "." + id.getPath());
	}

	public static Component displayName(Identifier id) {
		return Component.translatable("spell." + id.getNamespace() + "." + id.getPath());
	}

	/** 法术允许的最高技能书品质；未知法术按普通处理。 */
	public static com.zeroday.aozhe.wand.WandQuality maxQuality(Identifier id) {
		Spell spell = id == null ? null : get(id);
		return spell == null ? com.zeroday.aozhe.wand.WandQuality.COMMON : spell.maxQuality();
	}

	public static com.zeroday.aozhe.wand.WandQuality maxQuality(String spellId) {
		return maxQuality(Identifier.tryParse(spellId));
	}

	public static int maxLevel(String spellId) {
		Identifier id = Identifier.tryParse(spellId);
		Spell spell = id == null ? null : get(id);
		return spell == null ? com.zeroday.aozhe.spell.LearnedSpell.MAX_LEVEL : spell.maxLevel();
	}
}
