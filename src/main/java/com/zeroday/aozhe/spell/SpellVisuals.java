package com.zeroday.aozhe.spell;

import com.zeroday.aozhe.entity.SpellVfxEntities;
import com.zeroday.aozhe.entity.SpellVfxEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * 法术表现：生成自定义特效实体（由客户端 SpellVfxRenderer 以自绘几何渲染，不使用原版粒子），并播放音效。
 */
public final class SpellVisuals {
	private SpellVisuals() {
	}

	/** 拉弓吟唱：视觉全部由客户端本地 ChantVfxController + SpellVfxRenderer 绘制，这里只在刚就绪时响一声提示音。 */
	public static void chant(ServerPlayer player, String spellId, boolean ready) {
		if (!ready) {
			return;
		}
		boolean heal = spellId != null && spellId.endsWith("rejuvenation");
		player.level().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, heal ? 1.5F : 1.9F);
	}

	/** 复春释放：生成治疗光环特效实体 + 音效。 */
	public static void rejuvenation(ServerPlayer player) {
		ServerLevel level = player.level();
		double x = player.getX();
		double y = player.getY();
		double z = player.getZ();
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.HEAL_VFX, level);
		entity.setPos(x, y, z);
		level.addFreshEntity(entity);
		level.playSound(null, x, y + 0.9, z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.55F);
		level.playSound(null, x, y + 0.9, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.25F);
		level.playSound(null, x, y + 0.9, z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.35F, 1.6F);
	}

	/** 剑刃射出：生成剑刃特效/伤害实体（服务端推进，客户端渲染）+ 音效。 */
	public static void bladeCast(ServerPlayer player, Vec3 start, Vec3 dir, double damage, CastRuntime runtime) {
		ServerLevel level = player.level();
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.BLADE_VFX, level);
		entity.setPos(start);
		entity.setDir(dir);
		entity.damage = damage;
		entity.owner = player.getUUID();
		entity.castRuntime = runtime;
		entity.speedMultiplier = runtime != null ? runtime.projectileSpeedMultiplier() : 1.0;
		entity.ownerRef = player;
		level.addFreshEntity(entity);
		Vec3 eye = player.getEyePosition();
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, 1.25F);
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.55F, 1.7F);
	}

	/** 强化怪物施放剑刃：无玩家特殊属性，仅按给定伤害与速度生成剑刃实体。 */
	public static void bladeCastForMob(ServerLevel level, net.minecraft.world.entity.LivingEntity owner, Vec3 start, Vec3 dir, double damage, double speedMultiplier) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.BLADE_VFX, level);
		entity.setPos(start);
		entity.setDir(dir);
		entity.damage = damage;
		entity.owner = owner.getUUID();
		entity.ownerRef = owner;
		entity.speedMultiplier = Math.max(0.1, speedMultiplier);
		level.addFreshEntity(entity);
		level.playSound(null, owner.getX(), owner.getEyeY(), owner.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 0.55F, 0.85F);
	}

	/** 强化怪物治疗：复用治疗光环特效实体。 */
	public static void healMob(ServerLevel level, net.minecraft.world.entity.LivingEntity mob) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.HEAL_VFX, level);
		entity.setPos(mob.getX(), mob.getY(), mob.getZ());
		level.addFreshEntity(entity);
	}

	/** 剑刃命中：生成命中爆裂特效实体 + 音效。 */
	public static void bladeHit(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.HIT_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.8F, 1.3F);
	}

	/** 爆雷落雷特效：在指定位置生成从天空劈落到地面的闪电特效实体（纯视觉，无伤害）。 */
	public static void thunderStrike(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.THUNDER_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
	}

	/** 震荡箭射出：生成震荡箭飞行/伤害实体（服务端推进，客户端渲染）+ 音效。 */
	public static void shockArrowCast(ServerPlayer player, double damage, CastRuntime runtime) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getViewVector(1.0F).normalize();
		Vec3 start = eye.add(dir.scale(1.2));
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.SHOCK_ARROW_VFX, level);
		entity.setPos(start);
		entity.setDir(dir);
		entity.damage = damage;
		entity.owner = player.getUUID();
		entity.castRuntime = runtime;
		entity.speedMultiplier = runtime != null ? runtime.projectileSpeedMultiplier() : 1.0;
		entity.ownerRef = player;
		level.addFreshEntity(entity);
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F, 0.85F);
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.6F, 1.45F);
	}

	/** 强化怪物施放震荡箭。 */
	public static void shockArrowCastForMob(ServerLevel level, net.minecraft.world.entity.LivingEntity owner, Vec3 start, Vec3 dir, double damage, double speedMultiplier) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.SHOCK_ARROW_VFX, level);
		entity.setPos(start);
		entity.setDir(dir);
		entity.damage = damage;
		entity.owner = owner.getUUID();
		entity.ownerRef = owner;
		entity.speedMultiplier = Math.max(0.1, speedMultiplier);
		level.addFreshEntity(entity);
		level.playSound(null, owner.getX(), owner.getEyeY(), owner.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 0.9F, 0.75F);
	}

	/** 雷矛投出：生成雷矛飞行实体（命中后附带麻痹与雷链）。 */
	public static void thunderSpearCast(ServerPlayer player, double spearDamage, double chainDamage, CastRuntime runtime) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getViewVector(1.0F).normalize();
		Vec3 start = eye.add(dir.scale(1.2));
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.THUNDER_SPEAR_VFX, level);
		entity.setPos(start);
		entity.setDir(dir);
		entity.damage = spearDamage;
		entity.secondaryDamage = chainDamage;
		entity.owner = player.getUUID();
		entity.castRuntime = runtime;
		entity.speedMultiplier = runtime != null ? runtime.projectileSpeedMultiplier() : 1.0;
		entity.ownerRef = player;
		level.addFreshEntity(entity);
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.95F, 1.0F);
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.65F, 1.35F);
	}

	/** 强化怪物投出雷矛。 */
	public static void thunderSpearCastForMob(ServerLevel level, net.minecraft.world.entity.LivingEntity owner, Vec3 start, Vec3 dir,
			double spearDamage, double chainDamage, double speedMultiplier) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.THUNDER_SPEAR_VFX, level);
		entity.setPos(start);
		entity.setDir(dir);
		entity.damage = spearDamage;
		entity.secondaryDamage = chainDamage;
		entity.owner = owner.getUUID();
		entity.ownerRef = owner;
		entity.speedMultiplier = Math.max(0.1, speedMultiplier);
		level.addFreshEntity(entity);
		level.playSound(null, owner.getX(), owner.getEyeY(), owner.getZ(), SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 0.9F, 0.85F);
	}

	/** 雷链脉冲：从载体到目标的锯齿电弧（style 1）或从天而降落到目标的落雷（style 2）。 */
	public static void chainStrike(ServerLevel level, Vec3 from, Vec3 to, int style) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.THUNDER_CHAIN_STRIKE_VFX, level);
		entity.setPos(from.x, from.y, from.z);
		entity.linkStart = Vec3.ZERO;
		entity.setLinkEnd(to.subtract(from));
		entity.setVfxStyle(style);
		level.addFreshEntity(entity);
	}

	/** 冰霜陷阱触发爆裂：多层冰环 + 放射冰晶。 */
	public static void frostBurst(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.FROST_BURST_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
	}

	/** 石墙生成/消散土尘环 + 石屑。 */
	public static void stoneWallBurst(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.STONE_WALL_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
	}

	/** 镜面反射触发：玻璃镜片碎裂 + 反射光环。 */
	public static void mirrorBurst(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.MIRROR_BURST_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
	}

	/** 洞察之眼施放：眼眶扫描光环（纯视觉，30t）。 */
	public static void insightEye(ServerLevel level, Vec3 eyePos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.INSIGHT_EYE_VFX, level);
		entity.setPos(eyePos);
		level.addFreshEntity(entity);
		level.playSound(null, eyePos.x, eyePos.y, eyePos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.55F);
		level.playSound(null, eyePos.x, eyePos.y, eyePos.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.55F, 1.6F);
	}

	/** 寒霜护甲触发减速攻击者：紧凑冰环与冰晶爆裂（12t）。 */
	public static void frostArmorTrigger(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.FROST_ARMOR_TRIGGER_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
	}

	/** 暗影步起跳/落点：暗紫影环 + 黑紫残影碎片 + 虚空裂隙（16t）。 */
	public static void shadowStepBurst(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.SHADOW_STEP_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
	}

	/** 嘲讽旗被击破：红金冲击波 + 旗帜残片爆裂（18t）。 */
	public static void bannerBurst(ServerLevel level, Vec3 pos) {
		SpellVfxEntity entity = new SpellVfxEntity(SpellVfxEntities.BANNER_BURST_VFX, level);
		entity.setPos(pos);
		level.addFreshEntity(entity);
	}
}
