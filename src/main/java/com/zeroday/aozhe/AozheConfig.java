package com.zeroday.aozhe;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 主配置：config/aozhe/aozhe_config.json；经验曲线单独放 exp_segments.json。 */
public final class AozheConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static volatile AozheConfig instance = new AozheConfig();
	private static volatile ExpCurve curve = ExpCurveGenerator.defaultCurve(200, 0.2, 4.5, 25000, 1_000_000.0);
	private static volatile Path configDir;

	public int startingLevel = 0;
	public double baseMana = 100.0;
	public CapCfg health = new CapCfg(1.0, 20.0, 5.0);
	public CapCfg strength = new CapCfg(0.5, 15.0, 5.0);
	public CapCfg mana = new CapCfg(150.0, 1500.0, 150.0);
	public AltarCfg altar = new AltarCfg();
	public PvpCfg pvp = new PvpCfg();
	public MobXpCfg mobXp = new MobXpCfg();
	public MobStatsCfg mobStats = new MobStatsCfg();
	public ArcaneCfg arcane = new ArcaneCfg();
	public BossCfg boss = new BossCfg();
	public MobLevelCfg mobLevel = new MobLevelCfg();
	public OreCfg ore = new OreCfg();
	public ExpCurveCfg expCurve = new ExpCurveCfg();
	public Map<String, Double> miningXp = defaultMiningXp();

	public static AozheConfig get() {
		return instance;
	}

	public static ExpCurve curve() {
		return curve;
	}

	public static Path configDir() {
		return configDir;
	}

	public static synchronized void reload() {
		load();
	}

	public static synchronized void load() {
		configDir = FabricLoader.getInstance().getConfigDir().resolve("aozhe");
		AozheConfig defaults = new AozheConfig();
		Path file = configDir.resolve("aozhe_config.json");
		AozheConfig loaded = defaults;
		try {
			Files.createDirectories(configDir);
			if (Files.exists(file)) {
				String json = Files.readString(file, StandardCharsets.UTF_8);
				AozheConfig parsed = GSON.fromJson(json, AozheConfig.class);
				if (parsed != null) {
					loaded = parsed;
				}
			} else {
				Files.writeString(file, GSON.toJson(defaults) + "\n", StandardCharsets.UTF_8);
			}
		} catch (Exception ex) {
			AozheMod.LOGGER.error("Failed to read {}; using built-in defaults: {}", file, ex.toString());
			loaded = defaults;
		}
		loaded.sanitize();
		instance = loaded;
		curve = ExpCurveConfig.loadOrCreate(configDir.resolve("exp_segments.json"), loaded);
		AozheMod.LOGGER.info("Aozhe config loaded: {} segments, fixedFromLevel={}, EXP_FIXED={}",
				curve.segments().size(), curve.fixedFromLevel(), curve.expFixed());
	}

	private void sanitize() {
		if (startingLevel < 0) startingLevel = 0;
		if (!(baseMana >= 0.0) || !Double.isFinite(baseMana)) baseMana = 100.0;
		health = sanitizeCap(health, new CapCfg(1.0, 20.0, 5.0));
		// 旧版默认力量每级 +1.0，统一迁移为新规则每级 +0.5（上限 15）
		if (Math.abs(strength.perLevel - 1.0) < 1.0E-9) strength.perLevel = 0.5;
		strength = sanitizeCap(strength, new CapCfg(0.5, 15.0, 5.0));
		mana = sanitizeCap(mana, new CapCfg(150.0, 1500.0, 150.0));
		if (altar == null) altar = new AltarCfg();
		altar.requiredLevel = Math.max(0, altar.requiredLevel);
		altar.manaCost = Math.max(0.0, altar.manaCost);
		altar.mysticCost = Math.max(0, altar.mysticCost);
		altar.diamondCost = Math.max(0, altar.diamondCost);
		altar.goldBlockCost = Math.max(0, altar.goldBlockCost);
		if (altar.platformRadius < 1 || altar.platformRadius > 16) altar.platformRadius = 1;
		if (pvp == null) pvp = new PvpCfg();
		pvp.xpPerVictimLevel = Math.max(0.0, pvp.xpPerVictimLevel);
		pvp.deathLevelLoss = Math.max(0, pvp.deathLevelLoss);
		pvp.repeatWindowMinutes = Math.max(0.0, pvp.repeatWindowMinutes);
		pvp.repeatDecay = Math.max(0.0, Math.min(1.0, pvp.repeatDecay));
		pvp.minMultiplier = Math.max(0.0, Math.min(1.0, pvp.minMultiplier));
		if (mobXp == null) mobXp = new MobXpCfg();
		mobXp.healthFactor = Math.max(0.0, mobXp.healthFactor);
		mobXp.attackFactor = Math.max(0.0, mobXp.attackFactor);
		mobXp.levelFactor = Math.max(0.0, mobXp.levelFactor);
		mobXp.minXp = Math.max(0.0, mobXp.minXp);
		if (mobStats == null) mobStats = new MobStatsCfg();
		if (!(mobStats.healthPerLevel >= 0.0) || !Double.isFinite(mobStats.healthPerLevel)) mobStats.healthPerLevel = 1.5;
		if (!(mobStats.healthBaseGrowthPerLevel > 0.0) || !Double.isFinite(mobStats.healthBaseGrowthPerLevel)) mobStats.healthBaseGrowthPerLevel = 0.05;
		if (!(mobStats.attackPerLevel >= 0.0) || !Double.isFinite(mobStats.attackPerLevel)) mobStats.attackPerLevel = 1.5;
		if (!(mobStats.manaPerLevel >= 0.0) || !Double.isFinite(mobStats.manaPerLevel)) mobStats.manaPerLevel = 150.0;
		if (!(mobStats.baseMana >= 0.0) || !Double.isFinite(mobStats.baseMana)) mobStats.baseMana = 0.0;
		if (arcane == null) arcane = new ArcaneCfg();
		if (!(arcane.scale >= 16.0) || !Double.isFinite(arcane.scale)) arcane.scale = 384.0;
		arcane.octaves = Math.max(1, Math.min(8, arcane.octaves));
		if (!(arcane.persistence >= 0.0) || !Double.isFinite(arcane.persistence)) arcane.persistence = 0.5;
		arcane.persistence = Math.min(1.0, arcane.persistence);
		if (!(arcane.contrast >= 0.1) || !Double.isFinite(arcane.contrast)) arcane.contrast = 1.6;
		arcane.contrast = Math.min(8.0, arcane.contrast);
		if (!(arcane.minConcentration >= 0.0) || !Double.isFinite(arcane.minConcentration)) arcane.minConcentration = 0.0;
		if (!(arcane.maxConcentration >= arcane.minConcentration) || !Double.isFinite(arcane.maxConcentration)) {
			arcane.maxConcentration = Math.max(100.0, arcane.minConcentration);
		}
		if (!(arcane.manaRegenBasePerSecond >= 0.0) || !Double.isFinite(arcane.manaRegenBasePerSecond)) arcane.manaRegenBasePerSecond = 2.0;
		if (!(arcane.manaRegenPerConcentration >= 0.0) || !Double.isFinite(arcane.manaRegenPerConcentration)) arcane.manaRegenPerConcentration = 0.08;
		if (!(arcane.mobHealthFactorPer100 >= 0.0) || !Double.isFinite(arcane.mobHealthFactorPer100)) arcane.mobHealthFactorPer100 = 0.5;
		if (!(arcane.mobAttackFactorPer100 >= 0.0) || !Double.isFinite(arcane.mobAttackFactorPer100)) arcane.mobAttackFactorPer100 = 0.5;
		if (boss == null) boss = new BossCfg();
		boss.extraPerLevel = Math.max(0.0, boss.extraPerLevel);
		boss.levelDivisor = boss.levelDivisor <= 0.0 ? 10.0 : boss.levelDivisor;
		if (!"CAP".equalsIgnoreCase(boss.mode) && !"CAP_X1_2".equalsIgnoreCase(boss.mode)) boss.mode = "CAP_X1_2";
		boss.capMultiplier = Math.max(0.0, boss.capMultiplier);
		if (boss.entityIds == null) boss.entityIds = BossCfg.defaultEntityIds();
		if (mobLevel == null) mobLevel = new MobLevelCfg();
		if (mobLevel.stepDistance <= 0.0) mobLevel.stepDistance = 2000.0;
		mobLevel.capPerStep = Math.max(0, mobLevel.capPerStep);
		mobLevel.minRoll = Math.max(0.0, mobLevel.minRoll);
		mobLevel.maxRoll = Math.max(mobLevel.minRoll, mobLevel.maxRoll);
		if (mobLevel.dimensions == null) mobLevel.dimensions = MobLevelCfg.defaultDimensions();
		if (ore == null) ore = new OreCfg();
		ore.mysticDropChance = Math.max(0.0, Math.min(1.0, ore.mysticDropChance));
		ore.pityThreshold = Math.max(1, ore.pityThreshold);
		if (expCurve == null) expCurve = new ExpCurveCfg();
		expCurve.widthStep = Math.max(1, expCurve.widthStep);
		expCurve.exponentStep = Math.max(0.0, expCurve.exponentStep);
		expCurve.exponentCap = Math.max(1.0, expCurve.exponentCap);
		expCurve.maxLevel = Math.max(1550, expCurve.maxLevel);
		if (!(expCurve.expFixed > 0.0) || !Double.isFinite(expCurve.expFixed)) expCurve.expFixed = 1_000_000.0;
		if (miningXp == null) {
			miningXp = defaultMiningXp();
		} else {
			miningXp.replaceAll((key, value) -> value == null || !(value >= 0.0) ? 0.0 : value);
			// 魔法矿不再通过挖矿直接给奥者经验（改为掉落法力粒子球/法力经验球）
			miningXp.remove("aozhe:aether_ore");
			miningXp.remove("aozhe:deepslate_aether_ore");
			miningXp.remove("aozhe:fracture_ore");
			miningXp.remove("aozhe:deepslate_fracture_ore");
			// 旧配置文件自动补齐后续版本新增的默认条目（已有键值不覆盖）
			defaultMiningXp().forEach(miningXp::putIfAbsent);
		}
	}

	private static CapCfg sanitizeCap(CapCfg cfg, CapCfg fallback) {
		if (cfg == null) return fallback;
		if (!(cfg.perLevel >= 0.0) || !Double.isFinite(cfg.perLevel)) cfg.perLevel = fallback.perLevel;
		if (!(cfg.initialCap >= 0.0) || !Double.isFinite(cfg.initialCap)) cfg.initialCap = fallback.initialCap;
		if (!(cfg.capPerTier >= 0.0) || !Double.isFinite(cfg.capPerTier)) cfg.capPerTier = fallback.capPerTier;
		return cfg;
	}

	public static Map<String, Double> defaultMiningXp() {
		Map<String, Double> map = new LinkedHashMap<>();
		map.put("minecraft:stone", 1.0);
		map.put("minecraft:deepslate", 1.0);
		map.put("minecraft:coal_ore", 3.0);
		map.put("minecraft:deepslate_coal_ore", 3.0);
		map.put("minecraft:copper_ore", 3.0);
		map.put("minecraft:deepslate_copper_ore", 3.0);
		map.put("minecraft:iron_ore", 6.0);
		map.put("minecraft:deepslate_iron_ore", 6.0);
		map.put("minecraft:gold_ore", 12.0);
		map.put("minecraft:deepslate_gold_ore", 12.0);
		map.put("minecraft:nether_gold_ore", 12.0);
		map.put("minecraft:redstone_ore", 12.0);
		map.put("minecraft:deepslate_redstone_ore", 12.0);
		map.put("minecraft:lapis_ore", 12.0);
		map.put("minecraft:deepslate_lapis_ore", 12.0);
		map.put("minecraft:diamond_ore", 30.0);
		map.put("minecraft:deepslate_diamond_ore", 30.0);
		map.put("minecraft:emerald_ore", 30.0);
		map.put("minecraft:deepslate_emerald_ore", 30.0);
		return map;
	}

	public static final class CapCfg {
		public double perLevel;
		public double initialCap;
		public double capPerTier;

		public CapCfg() {
			this(0.0, 0.0, 0.0);
		}

		public CapCfg(double perLevel, double initialCap, double capPerTier) {
			this.perLevel = perLevel;
			this.initialCap = initialCap;
			this.capPerTier = capPerTier;
		}
	}

	public static final class AltarCfg {
		public int requiredLevel = 10;
		public double manaCost = 100.0;
		public int mysticCost = 1;
		public int diamondCost = 8;
		public int goldBlockCost = 4;
		public int platformRadius = 1;
	}

	public static final class PvpCfg {
		public double xpPerVictimLevel = 0.2;
		public int deathLevelLoss = 2;
		public double repeatWindowMinutes = 30.0;
		public double repeatDecay = 0.5;
		public double minMultiplier = 0.05;
	}

	public static final class MobXpCfg {
		public double healthFactor = 0.5;
		public double attackFactor = 1.0;
		public double levelFactor = 1.2;
		public double minXp = 1.0;
	}

	/** 怪物等级带来的属性加成：生命 = 基础生命 × (1 + 等级×baseGrowth) + 等级×1.5；攻击 +1.5/级；法力上限 +150/级。 */
	public static final class MobStatsCfg {
		public double healthPerLevel = 1.5;
		/** 基础生命随等级成长的线性比例（0.05 = 每级 +5% 基础生命）。 */
		public double healthBaseGrowthPerLevel = 0.05;
		public double attackPerLevel = 1.5;
		public double manaPerLevel = 150.0;
		public double baseMana = 0.0;
	}

	/** 隐藏的奥法浓度：空间梯度噪声、法力恢复、怪物强度倍率。 */
	public static final class ArcaneCfg {
		public double scale = 384.0;
		public int octaves = 3;
		public double persistence = 0.5;
		public double contrast = 1.6;
		public double minConcentration = 0.0;
		public double maxConcentration = 100.0;
		/** 浓度 0 时的每秒法力恢复。 */
		public double manaRegenBasePerSecond = 2.0;
		/** 每 1 点浓度额外增加的每秒法力恢复。 */
		public double manaRegenPerConcentration = 0.08;
		/** 浓度 100 时怪物生命倍率加成（0.5 => ×1.5）。 */
		public double mobHealthFactorPer100 = 0.5;
		/** 浓度 100 时怪物攻击倍率加成（0.5 => ×1.5）。 */
		public double mobAttackFactorPer100 = 0.5;
	}

	public static final class BossCfg {
		public double extraPerLevel = 0.1;
		public double levelDivisor = 10.0;
		public String mode = "CAP_X1_2";
		public double capMultiplier = 1.2;
		public List<String> entityIds = defaultEntityIds();

		public static List<String> defaultEntityIds() {
			List<String> ids = new ArrayList<>();
			ids.add("minecraft:ender_dragon");
			ids.add("minecraft:wither");
			ids.add("minecraft:warden");
			ids.add("minecraft:elder_guardian");
			return ids;
		}
	}

	public static final class MobLevelCfg {
		public double originX = 0.0;
		public double originZ = 0.0;
		public double stepDistance = 2000.0;
		public int capPerStep = 100;
		public double minRoll = 0.8;
		public double maxRoll = 1.0;
		public List<String> dimensions = defaultDimensions();

		public static List<String> defaultDimensions() {
			List<String> dims = new ArrayList<>();
			dims.add("minecraft:overworld");
			return dims;
		}
	}

	public static final class OreCfg {
		public double mysticDropChance = 0.0005;
		public boolean pityEnabled = true;
		public int pityThreshold = 500;
	}

	public static final class ExpCurveCfg {
		public int widthStep = 200;
		public double exponentStep = 0.2;
		public double exponentCap = 4.5;
		public int maxLevel = 25000;
		public double expFixed = 1_000_000.0;
	}
}
