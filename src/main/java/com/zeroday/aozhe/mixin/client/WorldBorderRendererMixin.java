package com.zeroday.aozhe.mixin.client;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.zeroday.aozhe.client.GuildWorldBorderRenderer;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在原版世界边界渲染入口附加多公会边界绘制，复用原版 WORLD_BORDER 管线与 forcefield.png。 */
@Mixin(WorldBorderRenderer.class)
public abstract class WorldBorderRendererMixin {
	@Inject(method = "prepare(Lnet/minecraft/client/renderer/state/level/WorldBorderRenderState;Lnet/minecraft/world/phys/Vec3;DD)V",
			at = @At("HEAD"))
	private void aozhe$prepareGuildBorders(WorldBorderRenderState state, Vec3 cameraPos, double renderDistance,
			double depthFar, CallbackInfo ci) {
		GuildWorldBorderRenderer.prepareGuildBorders(cameraPos, renderDistance);
	}

	@Inject(method = "render(Lnet/minecraft/client/renderer/state/level/WorldBorderRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/world/phys/Vec3;D)V",
			at = @At("HEAD"))
	private void aozhe$renderGuildBorders(WorldBorderRenderState state, RenderPass renderPass, Vec3 cameraPos,
			double renderDistance, CallbackInfo ci) {
		GuildWorldBorderRenderer.renderGuildBorders(renderPass, cameraPos, renderDistance);
	}
}
