package com.zeroday.aozhe.entity;

import com.zeroday.aozhe.guild.GuildManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** 公会控制中心：10,000,000 基础血量，仅公会会长可打开；保护罩未破时攻击伤害转由保护罩承受（单次上限 1,000,000），核心归零则公会解散。 */
public class GuildCoreEntity extends PathfinderMob implements Enemy {
	private String guildId = "";

	public GuildCoreEntity(EntityType<? extends GuildCoreEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
		this.setNoAi(true);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, GuildManager.BASE_CORE)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 0.0);
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	public String guildId() {
		return guildId == null ? "" : guildId;
	}

	public void configureGuild(String id, String name, double coreMax, double coreCurrent) {
		this.guildId = id == null ? "" : id;
		this.setCustomName(Component.literal(name == null ? "" : name));
		this.setCustomNameVisible(true);
		var attr = getAttribute(Attributes.MAX_HEALTH);
		if (attr != null) {
			attr.setBaseValue(Math.max(1.0, coreMax));
		}
		this.setHealth((float) Math.max(1.0, Math.min(coreMax, coreCurrent)));
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		GuildManager.Guild g = GuildManager.getGuild(guildId());
		if (g == null) {
			discard();
			return;
		}
		if (g.coreCurrent <= 0.0 || getHealth() <= 0.0F) {
			GuildManager.destroyGuild(g, null, serverLevel.getServer());
		}
	}

	/** 核心防 /kill 与任何直接击杀：只能通过破罩后由非公会玩家攻击将血量打到 0 才由管理器解散。 */
	@Override
	public void kill(ServerLevel level) {
		// 忽略 /kill 指令及直接 kill 调用
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason == RemovalReason.KILLED) {
			return;
		}
		super.remove(reason);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) {
			GuildManager.interactCore(sp, this);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isRemoved() || isDeadOrDying()) {
			return false;
		}
		GuildManager.Guild g = GuildManager.getGuild(guildId());
		if (g == null) {
			discard();
			return false;
		}
		if (!(source.getEntity() instanceof ServerPlayer attacker)) {
			// 只允许玩家（非公会成员）通过法术/攻击削减核心，避免环境与野生怪物破坏
			return false;
		}
		if (g.contains(attacker.getUUID())) {
			return false;
		}
		if (g.shieldCurrent > 0.0) {
			GuildManager.damageShield(g, amount, attacker, level);
			return false;
		}
		float capped = (float) Math.min(GuildManager.MAX_DAMAGE_PER_HIT, Math.max(0.0F, amount));
		if (capped <= 0.0F) {
			return false;
		}
		boolean hurt = super.hurtServer(level, source, capped);
		if (hurt) {
			g.coreCurrent = Math.max(0.0, Math.min(g.coreMax, getHealth()));
			attacker.sendSystemMessage(Component.translatable("message.aozhe.guild.core_hit",
					String.format(java.util.Locale.ROOT, "%,.0f", capped),
					String.format(java.util.Locale.ROOT, "%,.0f", g.coreCurrent),
					String.format(java.util.Locale.ROOT, "%,.0f", g.coreMax)), true);
			GuildManager.save(level.getServer());
			if (getHealth() <= 0.0F || g.coreCurrent <= 0.0) {
				GuildManager.destroyGuild(g, attacker, level.getServer());
			}
		}
		return hurt;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return net.minecraft.sounds.SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return net.minecraft.sounds.SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return net.minecraft.sounds.SoundEvents.SHULKER_AMBIENT;
	}
}
