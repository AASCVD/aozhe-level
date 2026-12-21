package com.zeroday.aozhe.api;

import com.zeroday.aozhe.AozheAttachments;
import com.zeroday.aozhe.AozheLevelService;
import com.zeroday.aozhe.AozheMobLeveling;
import com.zeroday.aozhe.AozheSyncData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.Collection;

/**
 * 供其他模组/附属调用的稳定 API 门面。
 * 服务端读写走权威数据；客户端只读路径返回同步快照（Attachment 自动同步到 owner）。
 */
public final class AozheApi {
	private static final java.util.Map<Identifier, AozheSpell> API_SPELLS = new java.util.LinkedHashMap<>();

	private AozheApi() {
	}

	public static AozheSyncData getSynced(Player player) {
		return AozheAttachments.synced(player);
	}

	public static int getLevel(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return AozheLevelService.data(serverPlayer).level;
		}
		return getSynced(player).level();
	}

	public static double getExp(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return AozheLevelService.data(serverPlayer).exp;
		}
		return getSynced(player).exp();
	}

	public static double getExpToNext(int level) {
		return AozheLevelService.expToNext(level);
	}

	public static double getMana(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return AozheLevelService.data(serverPlayer).mana;
		}
		return getSynced(player).mana();
	}

	public static double getMaxMana(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return AozheLevelService.maxMana(AozheLevelService.data(serverPlayer));
		}
		return getSynced(player).maxMana();
	}

	public static int getAltarTier(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return AozheLevelService.data(serverPlayer).altarTier;
		}
		return getSynced(player).altarTier();
	}

	public static double getMaxHealthBonus(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return AozheLevelService.maxHealthBonus(AozheLevelService.data(serverPlayer));
		}
		return getSynced(player).healthBonus();
	}

	public static double getAttackBonus(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return AozheLevelService.attackBonus(AozheLevelService.data(serverPlayer));
		}
		return getSynced(player).attackBonus();
	}

	public static void addExp(ServerPlayer player, double amount) {
		AozheLevelService.addExp(player, amount);
	}

	public static void addLevels(ServerPlayer player, int delta) {
		AozheLevelService.addLevels(player, delta);
	}

	public static boolean consumeMana(ServerPlayer player, double amount) {
		return AozheLevelService.consumeMana(player, amount);
	}

	public static void setMana(ServerPlayer player, double mana) {
		AozheLevelService.setMana(player, mana);
	}

	/** 读取怪物等级；非怪物或未记录时返回 null。 */
	public static Integer getMobLevel(Entity entity) {
		return AozheMobLeveling.getLevel(entity);
	}

	public static boolean isBoss(EntityType<?> type) {
		return AozheMobLeveling.isBoss(type);
	}

	// ===================== 奥法师工会 / 领地 API =====================

	/** 获取玩家所在公会快照；未加入返回 null。 */
	public static AozheGuild getGuild(ServerPlayer player) {
		return GuildApi.getGuild(player);
	}

	public static AozheGuild getGuildByPlayer(java.util.UUID playerId) {
		return GuildApi.getGuildByPlayer(playerId);
	}

	public static AozheGuild getGuildById(String guildId) {
		return GuildApi.getGuildById(guildId);
	}

	public static AozheGuild getGuildAt(ServerLevel level, double x, double z) {
		return GuildApi.getGuildAt(level, x, z);
	}

	public static boolean isInGuild(ServerPlayer player) {
		return player != null && GuildApi.isInGuild(player.getUUID());
	}

	public static boolean isGuildOwner(ServerPlayer player) {
		return player != null && GuildApi.isOwner(player.getUUID());
	}

	public static boolean areGuildTeammates(ServerPlayer a, ServerPlayer b) {
		return a != null && b != null && GuildApi.areTeammates(a.getUUID(), b.getUUID());
	}

	public static boolean isInGuildTerritory(ServerLevel level, double x, double z) {
		return GuildApi.isInTerritory(level, x, z);
	}

	public static boolean isProtectedGuildMember(Entity entity) {
		return GuildApi.isProtectedMember(entity);
	}

	public static boolean createGuild(ServerPlayer player, net.minecraft.core.BlockPos center) {
		return GuildApi.createGuild(player, center);
	}

	public static boolean renameGuild(ServerPlayer leader, String newName) {
		return GuildApi.renameGuild(leader, newName);
	}

	public static boolean inviteToGuild(ServerPlayer leader, ServerPlayer target) {
		return GuildApi.invitePlayer(leader, target);
	}

	public static boolean kickFromGuild(ServerPlayer leader, java.util.UUID targetId) {
		return GuildApi.kickMember(leader, targetId);
	}

	public static boolean setGuildAntiCheat(ServerPlayer leader, boolean enabled) {
		return GuildApi.setAntiCheat(leader, enabled);
	}

	public static boolean expandGuildTerritory(ServerPlayer leader) {
		return GuildApi.expandTerritory(leader);
	}

	/** 准星对准的最近非己方公会快照，没有返回 null。 */
	public static AozheGuild getAimedGuild(ServerPlayer caster) {
		return GuildApi.getAimedGuild(caster);
	}

	/** 目标是否正受到公会保护罩保护。 */
	public static boolean isShieldProtected(Entity target) {
		return GuildApi.isShieldProtected(target);
	}

	/** 第三方攻击法术对瞄准中的非己方公会护盾/核心结算伤害；返回是否命中。 */
	public static boolean strikeGuildShieldAtAim(ServerPlayer caster, double estimatedDamage) {
		return GuildApi.strikeShieldAtAim(caster, estimatedDamage);
	}

	/** 定向光束被沿途首个非己方公会保护罩截断后的有效射程。 */
	public static double clipBeamByGuildShield(ServerPlayer caster, ServerLevel level, net.minecraft.world.phys.Vec3 origin,
			net.minecraft.world.phys.Vec3 dir, double maxRange) {
		return GuildApi.clipBeamByShield(caster, level, origin, dir, maxRange);
	}

	/** 自定义非标准伤害路径的护盾吸收：若被护盾吸收返回 true，调用方不应再扣减目标生命。 */
	public static boolean absorbGuildShieldDamage(net.minecraft.world.entity.LivingEntity target, Entity attacker, double amount) {
		return GuildApi.absorbSpellDamage(target, attacker, amount);
	}

	// ===================== 自由属性加点 API =====================

	public static final String ATTR_HEALTH = AozheLevelService.ATTR_HEALTH;
	public static final String ATTR_STRENGTH = AozheLevelService.ATTR_STRENGTH;
	public static final String ATTR_MOVE_SPEED = AozheLevelService.ATTR_MOVE_SPEED;
	public static final String ATTR_MANA = AozheLevelService.ATTR_MANA;
	public static final String ATTR_SPELL_DAMAGE = AozheLevelService.ATTR_SPELL_DAMAGE;

	public static int getAttributePoints(Player player, String key) {
		if (player instanceof ServerPlayer sp) {
			return AozheLevelService.pointsIn(AozheLevelService.data(sp), key);
		}
		Integer v = getSynced(player).attributePoints().get(key);
		return v == null ? 0 : Math.max(0, v);
	}

	public static int getAvailableAttributePoints(ServerPlayer player) {
		return player == null ? 0 : AozheLevelService.availableAttributePoints(AozheLevelService.data(player));
	}

	public static boolean allocateAttribute(ServerPlayer player, String key) {
		return player != null && AozheLevelService.allocateAttribute(player, key);
	}

	public static void resetAttributes(ServerPlayer player) {
		if (player != null) {
			AozheLevelService.resetAttributes(player);
		}
	}

	public static void registerSkill(Skill skill) {
		SkillRegistry.register(skill);
	}

	// ===================== 新法术 / 技能书 / 法杖 API =====================

	/**
	 * 注册新法术（mod 初始化阶段调用）：自动进入法术列表与 G 界面、创造标签/指令生成该法术技能书、
	 * 奥秘台学习与升级、法杖施法流程。法术名称取翻译键 spell.&lt;namespace&gt;.&lt;path&gt;。
	 */
	public static synchronized void registerSpell(AozheSpell spell) {
		if (spell == null || spell.id() == null) {
			throw new IllegalArgumentException("spell and spell id must not be null");
		}
		API_SPELLS.put(spell.id(), spell);
		com.zeroday.aozhe.spell.SpellRegistry.register(new com.zeroday.aozhe.spell.Spell() {
			@Override
			public Identifier id() {
				return spell.id();
			}

			@Override
			public double baseManaCost() {
				return spell.manaCost();
			}

			@Override
			public double manaCostPercentOfMax() {
				return spell.manaCostPercentOfMax();
			}

			@Override
			public double baseChantTicks() {
				return spell.chantTicks();
			}

			@Override
			public double baseCooldownTicks() {
				return spell.cooldownTicks();
			}

			@Override
			public com.zeroday.aozhe.wand.WandQuality maxQuality() {
				return spell.quality();
			}

			@Override
			public int maxLevel() {
				return Math.max(1, spell.maxLevel());
			}

			@Override
			public void execute(com.zeroday.aozhe.spell.SpellCastContext context) {
				AozheSpellContext apiContext = new AozheSpellContext(context);
				// API 攻击型法术：与内置攻击法术一致，先对瞄准中的非己方公会护盾/核心结算护盾伤害
				try {
					if (spell.isOffensive() && !com.zeroday.aozhe.guild.GuildManager.isOffensiveSpell(spell.id())) {
						double shieldDamage = spell.guildShieldDamage(apiContext);
						if (shieldDamage > 0.0) {
							GuildApi.strikeShieldAtAim(context.player(), shieldDamage);
						}
					}
				} catch (RuntimeException ex) {
					com.zeroday.aozhe.AozheMod.LOGGER.warn("API spell {} guild shield hook failed: {}", spell.id(), ex.toString());
				}
				SkillCastResult result = spell.cast(apiContext);
				if (result == SkillCastResult.FAILED) {
					com.zeroday.aozhe.AozheMod.LOGGER.warn("API spell {} returned FAILED", spell.id());
				}
			}
		});
	}

	/** 已通过 API 注册的法术。 */
	public static synchronized Collection<AozheSpell> getRegisteredApiSpells() {
		return java.util.Collections.unmodifiableList(new java.util.ArrayList<>(API_SPELLS.values()));
	}

	/** 生成技能书物品堆：spellId 必须已注册；品质自动取该法术固定品质（quality 参数会被钳制）。 */
	public static ItemStack createSkillBook(Identifier spellId, int count) {
		if (com.zeroday.aozhe.spell.SpellRegistry.get(spellId) == null) {
			throw new IllegalArgumentException("Unknown spell id: " + spellId);
		}
		return com.zeroday.aozhe.item.SkillBookItem.createStack(spellId,
				com.zeroday.aozhe.spell.SpellRegistry.maxQuality(spellId), Math.max(1, count));
	}

	public static ItemStack createSkillBook(Identifier spellId, com.zeroday.aozhe.wand.WandQuality quality, int count) {
		return createSkillBook(spellId, count);
	}

	/** 某法术技能书的固定品质。 */
	public static com.zeroday.aozhe.wand.WandQuality getSpellBookQuality(Identifier spellId) {
		return com.zeroday.aozhe.spell.SpellRegistry.maxQuality(spellId);
	}

	/** 玩家是否已学习该法术。 */
	public static boolean isSpellLearned(ServerPlayer player, Identifier spellId) {
		return AozheLevelService.hasLearnedSpell(player, spellId.toString());
	}

	public static com.zeroday.aozhe.spell.LearnedSpell getLearnedSpell(ServerPlayer player, Identifier spellId) {
		return AozheLevelService.getLearnedSpell(player, spellId.toString());
	}

	/** 直接教会玩家该法术（按法术固定品质，Lv.1）；已学会返回 false。 */
	public static boolean learnSpell(ServerPlayer player, Identifier spellId) {
		return AozheLevelService.learnSpell(player, spellId.toString(),
				com.zeroday.aozhe.spell.SpellRegistry.maxQuality(spellId));
	}

	/** 设置已学法术等级（1..maxLevel），用于其他模组发奖励或调试。 */
	public static void setLearnedSpellLevel(ServerPlayer player, Identifier spellId, int level) {
		com.zeroday.aozhe.spell.LearnedSpell learned = AozheLevelService.getLearnedSpell(player, spellId.toString());
		if (learned == null) {
			AozheLevelService.learnSpell(player, spellId.toString(), com.zeroday.aozhe.spell.SpellRegistry.maxQuality(spellId));
			learned = AozheLevelService.getLearnedSpell(player, spellId.toString());
		}
		if (learned != null) {
			int maxLevel = com.zeroday.aozhe.spell.SpellRegistry.maxLevel(spellId.toString());
			AozheLevelService.setLearnedSpell(player, spellId.toString(), learned.withLevel(Math.max(1, Math.min(maxLevel, level))));
		}
	}

	/** 走正常玩家施法流程（需要主手法杖、已学习、冷却与法力满足，默认不享受法术槽加成）。 */
	public static void castSpell(ServerPlayer player, Identifier spellId) {
		com.zeroday.aozhe.spell.SpellCastManager.castFromUi(player, spellId);
	}

	/** 创建随机法杖物品堆（kind 1..20，按 WandRoller 生成属性与特殊属性）。 */
	public static ItemStack createWand(int kind, com.zeroday.aozhe.wand.WandQuality quality, int level, net.minecraft.util.RandomSource random) {
		return com.zeroday.aozhe.wand.WandService.createStack(kind, quality, Math.max(1, level), random);
	}

	public static com.zeroday.aozhe.wand.WandData getWandData(ItemStack wandStack) {
		return com.zeroday.aozhe.wand.WandComponents.get(wandStack);
	}

	public static SkillCastResult castSkill(Identifier skillId, ServerPlayer player) {
		return SkillRegistry.cast(skillId, player);
	}

	/** 隐藏奥法浓度：该位置的实际浓度（默认 0..100）与 0..1 归一化值。 */
	public static double getArcaneConcentration(ServerLevel level, double x, double z) {
		return com.zeroday.aozhe.ArcaneConcentration.at(level, x, z);
	}

	public static double getArcaneConcentrationNormalized(ServerLevel level, double x, double z) {
		return com.zeroday.aozhe.ArcaneConcentration.normalizedAt(level, x, z);
	}

	/** 该位置每秒法力恢复量。 */
	public static double getManaRegenPerSecond(ServerLevel level, double x, double z) {
		return com.zeroday.aozhe.ArcaneConcentration.manaRegenPerSecond(getArcaneConcentration(level, x, z));
	}

	// ===================== 陷阱法术 / 洞察之眼探测 API =====================

	/**
	 * 注册隐藏陷阱提供者（模组初始化阶段调用；内置 aozhe:frost_trap 已占用该 id）。
	 * 洞察之眼与 {@link #revealHiddenTraps} 会遍历所有提供者返回的陷阱，按概率判定并显示。
	 */
	public static void registerTrapProvider(Identifier providerId, TrapProvider provider) {
		com.zeroday.aozhe.spell.TrapRegistry.registerProvider(providerId, provider);
	}

	/** 注销陷阱提供者（内置 aozhe:frost_trap 不可注销）。 */
	public static boolean unregisterTrapProvider(Identifier providerId) {
		return com.zeroday.aozhe.spell.TrapRegistry.unregisterProvider(providerId);
	}

	/** 当前已注册的陷阱提供者 id 列表（含内置 aozhe:frost_trap）。 */
	public static java.util.List<Identifier> getTrapProviderIds() {
		return com.zeroday.aozhe.spell.TrapRegistry.providerIds();
	}

	/** 按洞察之眼默认参数（20 格 / 60% / 高等级施法者 0.5% / 标记显示 200t）探测并显示隐藏陷阱，返回发现数量。 */
	public static int revealHiddenTraps(ServerPlayer viewer) {
		return revealHiddenTraps(viewer, 20.0, 0.60, 0.005, 200);
	}

	/**
	 * 通用隐藏陷阱探测：对已注册提供者的每个陷阱独立判定，同维度/未过期/有效/在半径内时，
	 * 施法者等级高于观察者则用 higherChance，否则 normalChance；成功的陷阱通过 S2C 包只对 viewer 显示统一标记，
	 * 并触发陷阱的 onRevealedByInsight 回调。供自定义探测法术复用。
	 */
	public static int revealHiddenTraps(ServerPlayer viewer, double radius, double normalChance, double higherChance, int durationTicks) {
		return com.zeroday.aozhe.spell.TrapRegistry.revealTraps(viewer, radius, normalChance, higherChance, durationTicks);
	}

	// ===================== 元素 API =====================

	/** 内置 15 元素 + 已注册自定义元素（见 {@link AozheElement}）。 */
	public static java.util.Collection<AozheElement> getElements() {
		return AozheElement.all();
	}

	/** 注册/获取自定义元素（等价于 AozheElement.register(Identifier)）。 */
	public static AozheElement registerElement(Identifier id) {
		return AozheElement.register(id);
	}

	/** 法术所属元素；未归类返回 null。 */
	public static AozheElement getSpellElement(Identifier spellId) {
		return com.zeroday.aozhe.element.ElementRegistry.getSpellElement(spellId);
	}

	/** 为法术设置/覆盖元素归属（element 传 null 表示移除归类）；可在模组初始化或其他时机调用。 */
	public static void registerSpellElement(Identifier spellId, AozheElement element) {
		com.zeroday.aozhe.element.ElementRegistry.registerSpellElement(spellId, element);
	}

	/** 当前所有法术元素归类（含内置归类与其他模组注册，只读快照）。 */
	public static java.util.Map<Identifier, AozheElement> getSpellElements() {
		return com.zeroday.aozhe.element.ElementRegistry.getSpellElements();
	}

	/** 注册实体类型的默认元素（例如其他模组的新生物类型）；element 传 null 移除。 */
	public static void registerEntityTypeElement(EntityType<?> type, AozheElement element) {
		com.zeroday.aozhe.element.ElementRegistry.registerEntityTypeElement(type, element);
	}

	/** 实体类型默认元素（未注册返回 null）。 */
	public static AozheElement getDefaultEntityElement(EntityType<?> type) {
		return com.zeroday.aozhe.element.ElementRegistry.getDefaultEntityElement(type);
	}

	/**
	 * 读取实体当前元素：优先个体持久化元素（setEntityElement 设置），否则回退到实体类型默认元素。
	 * 数据持久化到实体 NBT 并同步给追踪客户端；服务端/客户端均可调用。
	 */
	public static AozheElement getEntityElement(LivingEntity entity) {
		if (entity == null) {
			return null;
		}
		String stored = com.zeroday.aozhe.AozheAttachments.entityElementId(entity);
		if (!stored.isEmpty()) {
			AozheElement parsed = AozheElement.byId(stored);
			if (parsed != null) {
				return parsed;
			}
		}
		return com.zeroday.aozhe.element.ElementRegistry.getDefaultEntityElement(entity.getType());
	}

	/** 设置实体个体元素（覆盖类型默认元素；element 传 null 清除个体覆盖，回退类型默认）。 */
	public static void setEntityElement(LivingEntity entity, AozheElement element) {
		if (entity == null) {
			return;
		}
		com.zeroday.aozhe.AozheAttachments.setEntityElementId(entity, element == null ? "" : element.id().toString());
	}

	/** 清除实体个体元素覆盖（回退实体类型默认元素）。 */
	public static void clearEntityElement(LivingEntity entity) {
		setEntityElement(entity, null);
	}

	/** 注册实体类型的默认元素抗性（百分比：正数减伤，负数增伤；例如水 90 = 受到 10% 伤害，火 -70 = 受到 170% 伤害）。 */
	public static void registerEntityTypeElementResistance(EntityType<?> type, AozheElement element, double resistancePercent) {
		com.zeroday.aozhe.element.ElementResistanceRegistry.register(type, element, resistancePercent);
	}

	/** 读取实体对指定元素的抗性百分比（未注册返回 0）。 */
	public static double getEntityElementResistance(LivingEntity entity, AozheElement element) {
		return com.zeroday.aozhe.element.ElementResistanceRegistry.getResistance(entity, element);
	}

	/** 按目标元素抗性与元素克制关系缩放一次元素伤害（抗性乘区 × 克制倍率，下限 0）。 */
	public static double modifyElementDamage(LivingEntity target, AozheElement element, double damage) {
		return com.zeroday.aozhe.element.ElementResistanceRegistry.modifyDamage(target, element, damage);
	}

	// ===== 元素对立/克制表 API =====

	/** 元素克制乘区（攻方克制守方）。 */
	public static final double ELEMENT_ADVANTAGE_MULTIPLIER = com.zeroday.aozhe.element.ElementOpposition.ADVANTAGE_MULTIPLIER;
	/** 元素被克乘区（攻方被守方克制）。 */
	public static final double ELEMENT_DISADVANTAGE_MULTIPLIER = com.zeroday.aozhe.element.ElementOpposition.DISADVANTAGE_MULTIPLIER;

	/** 注册/声明“attacker 克制 defender”关系（A==B 或 null 忽略；可重复调用）。 */
	public static void registerElementCounter(AozheElement attacker, AozheElement defender) {
		com.zeroday.aozhe.element.ElementOpposition.registerCounter(attacker, defender);
	}

	/** 移除一条元素克制关系，返回是否移除成功。 */
	public static boolean removeElementCounter(AozheElement attacker, AozheElement defender) {
		return com.zeroday.aozhe.element.ElementOpposition.removeCounter(attacker, defender);
	}

	/** attacker 是否克制 defender。 */
	public static boolean doesElementCounter(AozheElement attacker, AozheElement defender) {
		return com.zeroday.aozhe.element.ElementOpposition.counters(attacker, defender);
	}

	/** 该元素克制的全部元素（只读快照）。 */
	public static java.util.Set<AozheElement> getElementCounters(AozheElement attacker) {
		return com.zeroday.aozhe.element.ElementOpposition.counteredElements(attacker);
	}

	/** 克制该元素的全部元素（谁克制它，只读快照）。 */
	public static java.util.Set<AozheElement> getElementsCountering(AozheElement defender) {
		return com.zeroday.aozhe.element.ElementOpposition.counteringElements(defender);
	}

	/** 攻防元素倍率：克制 ×1.5；被克 ×0.75；同系/无关/空元素 ×1.0。 */
	public static double getElementCounterMultiplier(AozheElement attacker, AozheElement defender) {
		return com.zeroday.aozhe.element.ElementOpposition.multiplier(attacker, defender);
	}

	/** 攻方元素对目标实体的克制倍率（按目标当前个体/默认元素）。 */
	public static double getElementCounterMultiplierAgainst(LivingEntity target, AozheElement attacker) {
		return com.zeroday.aozhe.element.ElementOpposition.multiplierAgainstEntity(attacker, target);
	}

	/** 全部元素克制关系只读快照（攻击方 -> 被克方集合）。 */
	public static java.util.Map<AozheElement, java.util.Set<AozheElement>> getElementCounters() {
		return com.zeroday.aozhe.element.ElementOpposition.all();
	}

	// ===== 扩展武器/盔甲接入（其他模组物品接入等级、品质、词条体系） =====

	/** 注册外部模组近战武器判定器；注册后自动接入合成/拾取初始化、升级台、词条面板与伤害结算。 */
	public static void registerMeleeWeapon(Identifier id, java.util.function.Predicate<ItemStack> predicate) {
		AozheWeaponApi.registerMeleeWeapon(id, predicate);
	}

	public static void registerMeleeWeapon(Identifier id, net.minecraft.world.item.Item... items) {
		AozheWeaponApi.registerMeleeWeapon(id, items);
	}

	public static boolean unregisterMeleeWeapon(Identifier id) {
		return AozheWeaponApi.unregisterMeleeWeapon(id);
	}

	public static boolean isMeleeWeapon(ItemStack stack) {
		return AozheWeaponApi.isMeleeWeapon(stack);
	}

	public static com.zeroday.aozhe.melee.MeleeWeaponData initializeMeleeWeapon(ItemStack stack,
			net.minecraft.util.RandomSource random, int sourceLevel, AozheElement affinity) {
		return AozheWeaponApi.initializeMelee(stack, random, sourceLevel, affinity);
	}

	public static com.zeroday.aozhe.melee.MeleeWeaponData initializeMeleeWeaponForPlayer(ServerPlayer player,
			ItemStack stack) {
		return AozheWeaponApi.initializeMeleeForPlayer(player, stack);
	}

	public static com.zeroday.aozhe.melee.MeleeWeaponData getMeleeWeaponData(ItemStack stack) {
		return AozheWeaponApi.getMeleeData(stack);
	}

	public static void reapplyMeleeWeaponAttributes(ItemStack stack) {
		AozheWeaponApi.reapplyMeleeAttributes(stack);
	}

	public static void registerArmorType(Identifier id, java.util.function.Predicate<ItemStack> predicate) {
		AozheWeaponApi.registerArmorType(id, predicate);
	}

	public static boolean unregisterArmorType(Identifier id) {
		return AozheWeaponApi.unregisterArmorType(id);
	}

	public static com.zeroday.aozhe.armor.ArmorQualitySystem.Data initializeArmor(ItemStack stack,
			net.minecraft.util.RandomSource random, int sourceLevel) {
		return AozheWeaponApi.initializeArmor(stack, random, sourceLevel);
	}

	public static com.zeroday.aozhe.armor.ArmorQualitySystem.Data initializeArmorForPlayer(ServerPlayer player,
			ItemStack stack) {
		return AozheWeaponApi.initializeArmorForPlayer(player, stack);
	}

	public static void registerSpecialAttribute(Identifier id, CustomSpecialAttribute attribute) {
		AozheWeaponApi.registerSpecialAttribute(id, attribute);
	}

	public static boolean unregisterSpecialAttribute(Identifier id) {
		return AozheWeaponApi.unregisterSpecialAttribute(id);
	}

	public static void addSpecialAttribute(ItemStack stack, Identifier id, double value) {
		AozheWeaponApi.addSpecialAttribute(stack, id, value);
	}

	public static boolean removeSpecialAttribute(ItemStack stack, Identifier id) {
		return AozheWeaponApi.removeSpecialAttribute(stack, id);
	}

	public static java.util.Map<Identifier, Double> getSpecialAttributes(ItemStack stack) {
		return AozheWeaponApi.getSpecialAttributes(stack);
	}

	// ===== 完整写入/扩展接口 =====
	public static void setLevel(ServerPlayer player, int level) { AozheLevelService.setLevel(player, level); }
	public static void setExp(ServerPlayer player, double exp) {
		if (player == null) return;
		com.zeroday.aozhe.AozhePlayerData data = AozheLevelService.data(player);
		data.exp = Double.isFinite(exp) ? Math.max(0.0, exp) : 0.0;
		AozheAttachments.setData(player, data);
		AozheLevelService.sync(player);
	}
	public static void setAltarTier(ServerPlayer player, int tier) { AozheLevelService.setAltarTier(player, tier); }
	public static void setAttributePoints(ServerPlayer player, String key, int points) {
		if (player == null || key == null || !AozheLevelService.ATTRIBUTE_KEYS.contains(key)) return;
		com.zeroday.aozhe.AozhePlayerData data = AozheLevelService.data(player);
		data.attributePoints.put(key, Math.max(0, points));
		AozheAttachments.setData(player, data);
		AozheLevelService.applyAttributes(player);
		AozheLevelService.sync(player);
	}
	public static void addAttributePoints(ServerPlayer player, String key, int delta) {
		if (player == null || key == null || !AozheLevelService.ATTRIBUTE_KEYS.contains(key)) return;
		com.zeroday.aozhe.AozhePlayerData data = AozheLevelService.data(player);
		data.attributePoints.put(key, Math.max(0, data.attributePoints.getOrDefault(key, 0) + delta));
		AozheAttachments.setData(player, data);
		AozheLevelService.applyAttributes(player);
		AozheLevelService.sync(player);
	}

	public static void registerCustomAffix(AozheWeaponApi.AffixPool pool, Identifier id, double weight,
			int minQualityOrdinal, double defaultValue, CustomSpecialAttribute attribute) {
		AozheWeaponApi.registerCustomAffix(pool, id, weight, minQualityOrdinal, defaultValue, attribute);
	}
	public static boolean unregisterCustomAffix(AozheWeaponApi.AffixPool pool, Identifier id) {
		return AozheWeaponApi.unregisterCustomAffix(pool, id);
	}
	public static java.util.Set<Identifier> getRegisteredCustomAffixIds(AozheWeaponApi.AffixPool pool) {
		return AozheWeaponApi.getRegisteredCustomAffixIds(pool);
	}
	public static void registerWandType(Identifier id, net.minecraft.world.item.Item item) {
		AozheWeaponApi.registerWandType(id, item);
	}
	public static boolean unregisterWandType(Identifier id) { return AozheWeaponApi.unregisterWandType(id); }
	public static ItemStack createRegisteredWand(Identifier id, com.zeroday.aozhe.wand.WandQuality quality,
			int level, net.minecraft.util.RandomSource random) {
		return AozheWeaponApi.createRegisteredWand(id, quality, level, random);
	}
	public static java.util.Set<Identifier> getRegisteredWandTypeIds() { return AozheWeaponApi.getRegisteredWandTypeIds(); }

	public static void onLevelUp(java.util.function.Consumer<AozheEventApi.LevelUpEvent> l) { AozheEventApi.onLevelUp(l); }
	public static void onAltarUpgrade(java.util.function.Consumer<AozheEventApi.AltarUpgradeEvent> l) { AozheEventApi.onAltarUpgrade(l); }
	public static void onSpellCast(java.util.function.Consumer<AozheEventApi.SpellCastEvent> l) { AozheEventApi.onSpellCast(l); }
	public static void onMeleeHit(java.util.function.Consumer<AozheEventApi.MeleeHitEvent> l) { AozheEventApi.onMeleeHit(l); }
	public static void onKill(java.util.function.Consumer<AozheEventApi.KillEvent> l) { AozheEventApi.onKill(l); }
	public static void onLootGenerate(java.util.function.Consumer<AozheEventApi.LootGenerateEvent> l) { AozheEventApi.onLootGenerate(l); }

	public static void registerBossType(EntityType<?> type) { AozheMobApi.registerBossType(type); }
	public static boolean unregisterBossType(EntityType<?> type) { return AozheMobApi.unregisterBossType(type); }
	public static void setKillXpMultiplier(EntityType<?> type, double multiplier) { AozheMobApi.setKillXpMultiplier(type, multiplier); }
	public static double getKillXpMultiplier(EntityType<?> type) { return AozheMobApi.getKillXpMultiplier(type); }
	public static void setMobLevelBonus(EntityType<?> type, int bonus) { AozheMobApi.setLevelBonus(type, bonus); }
	public static int getMobLevelBonus(EntityType<?> type) { return AozheMobApi.getLevelBonus(type); }
	public static int getMobLevel(net.minecraft.world.entity.Mob mob) { return AozheMobApi.getMobLevel(mob); }
	public static void setMobLevel(net.minecraft.world.entity.Mob mob, int level) { AozheMobApi.setMobLevel(mob, level); }

	public static int spawnCustomVfx(ServerLevel level, net.minecraft.world.phys.Vec3 pos, Identifier vfxId) {
		return AozheVfxApi.spawn(level, pos, vfxId);
	}

	public static boolean setGuildShield(String guildId, double max, double current) {
		com.zeroday.aozhe.guild.GuildManager.Guild g = com.zeroday.aozhe.guild.GuildManager.getGuild(guildId);
		if (g == null) return false;
		g.shieldMax = Math.max(1.0, max);
		g.shieldCurrent = Math.max(0.0, Math.min(g.shieldMax, current));
		return true;
	}
	public static boolean setGuildCore(String guildId, double max, double current) {
		com.zeroday.aozhe.guild.GuildManager.Guild g = com.zeroday.aozhe.guild.GuildManager.getGuild(guildId);
		if (g == null) return false;
		g.coreMax = Math.max(1.0, max);
		g.coreCurrent = Math.max(0.0, Math.min(g.coreMax, current));
		return true;
	}
	public static boolean setGuildHalfSize(String guildId, int halfSize) {
		com.zeroday.aozhe.guild.GuildManager.Guild g = com.zeroday.aozhe.guild.GuildManager.getGuild(guildId);
		if (g == null) return false;
		g.halfSize = Math.max(1, Math.min(1024, halfSize));
		return true;
	}
	public static boolean setGuildAntiCheatById(String guildId, boolean enabled) {
		com.zeroday.aozhe.guild.GuildManager.Guild g = com.zeroday.aozhe.guild.GuildManager.getGuild(guildId);
		if (g == null) return false;
		g.antiCheat = enabled;
		return true;
	}
}
