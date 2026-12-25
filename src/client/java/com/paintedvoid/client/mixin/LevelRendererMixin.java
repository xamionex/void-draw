package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.paintedvoid.client.PaintedBlockModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow @Final private OptionsRenderState optionsRenderState;

    @Shadow protected abstract boolean shouldRenderSky();
    @Shadow protected abstract void blitSky(RenderPass renderPass, GpuSampler sampler);

    /** With the "improved fog" setting, the game only draws the sky after all solid blocks. Clear blocks need it before that (see SkyBlocks). */
    @Inject(method = "executeSolid", at = @At("HEAD"))
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) RenderPass renderPass) {
        if (optionsRenderState.improvedFog && shouldRenderSky()) blitSky(renderPass, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
    }

    /** Cracks show on clear blocks too, so you can see what you're breaking. */
    @ModifyExpressionValue(method = "submitBlockDestroyAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockStateModelSet;get(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;"))
    private BlockStateModel paintedvoid$crackNormalShape(BlockStateModel model) {
        return model instanceof PaintedBlockModel pm ? pm.wrapped() : model;
    }
}
