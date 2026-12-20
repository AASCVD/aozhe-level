package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.AozheMobLeveling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;

/**
 * 粒子球实体类型与掉落入口：
 * - 法力粒子球 aozhe:mana_orb：吸收恢复法力；挖魔法矿（秘石矿/裂石矿及其深板岩变种）100% 掉落；
 *   高法力怪物（法力上限 ≥ 300）死亡时按概率掉落；
 * - 法力经验球 aozhe:exp_orb：吸收增加奥者经验；同样 100% 由魔法矿掉落、高法力怪物概率掉落。
 */
public final class AozheOrbEntities {
	public static final EntityType<AozheOrbEntity> MANA_ORB = register("mana_orb");
	public static final EntityType<AozheOrbEntity> EXP_ORB = register("exp_orb");

	/** 高法力怪物门槛：法力上限至少达到该值才参与掉落判定。 */
	public static final double HIGH_MANA_THRESHOLD = 300.0;
	public static final double MAX_MOB_ORB_CHANCE = 0.35;

	private AozheOrbEntities() {
	}

	private static EntityType<AozheOrbEntity> register(String name) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, AozheMod.id(name));
		EntityType<AozheOrbEntity> type = EntityType.Builder.<AozheOrbEntity>of(AozheOrbEntity::new, MobCategory.MISC)
				.sized(0.25F, 0.25F)
				.clientTrackingRange(6)
				.updateInterval(10)
				.build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	public static void init() {
	}

	public static AozheOrbEntity spawnMana(ServerLevel level, Vec3 pos, int value) {
		return spawn(level, MANA_ORB, pos, value);
	}

	public static AozheOrbEntity spawnExp(ServerLevel level, Vec3 pos, int value) {
		return spawn(level, EXP_ORB, pos, value);
	}

	private static AozheOrbEntity spawn(ServerLevel level, EntityType<AozheOrbEntity> type, Vec3 pos, int value) {
		AozheOrbEntity orb = new AozheOrbEntity(type, level);
		orb.setOrbValue(Math.max(1, value));
		orb.setPos(pos.x, pos.y, pos.z);
		RandomSource random = level.getRandom();
		orb.setDeltaMovement((random.nextDouble() - 0.5) * 0.18, 0.12 + random.nextDouble() * 0.14, (random.nextDouble() - 0.5) * 0.18);
		level.addFreshEntity(orb);
		return orb;
	}

	/** 魔法矿必定掉落：秘石矿 奥者经验球 80 + 法力球 40；裂石矿 奥者经验球 40 + 法力球 20。 */
	public static void dropMagicOre(ServerLevel level, BlockPos pos, boolean aetherTier) {
		Vec3 center = Vec3.atCenterOf(pos);
		spawnExp(level, center, aetherTier ? 80 : 40);
		spawnMana(level, center, aetherTier ? 40 : 20);
	}

	/** 高法力怪物被击杀时概率掉落两种球：掉落概率 = min(0.35, 法力上限 / 4000)，两种球各自独立判定。 */
	public static void onHighManaMobKilled(ServerLevel level, Mob mob, int mobLevel) {
		double maxMana = AozheMobLeveling.maxManaFor(mobLevel);
		if (maxMana < HIGH_MANA_THRESHOLD) {
			return;
		}
		double chance = Math.min(MAX_MOB_ORB_CHANCE, maxMana / 4000.0);
		RandomSource random = level.getRandom();
		Vec3 pos = mob.position().add(0.0, Math.max(0.3, mob.getBbHeight() * 0.5), 0.0);
		if (random.nextDouble() < chance) {
			spawnMana(level, pos, Math.max(5, (int) Math.round(maxMana * 0.05)));
		}
		if (random.nextDouble() < chance) {
			spawnExp(level, pos, Math.max(5, mobLevel * 4));
		}
	}
}
