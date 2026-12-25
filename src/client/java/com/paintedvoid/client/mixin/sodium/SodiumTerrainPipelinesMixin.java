package com.paintedvoid.client.mixin.sodium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Sodium draws chunks with its own settings, so this takes over the ones of the "solid" layer from Minecraft (see SkyBlocks). */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines")
public class SodiumTerrainPipelinesMixin {
    @ModifyExpressionValue(method = "createShader", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;getPipeline()Lcom/mojang/blaze3d/pipeline/RenderPipeline;"))
    private static RenderPipeline paintedvoid$rememberLayer(RenderPipeline pipeline, @Share("layer") LocalRef<RenderPipeline> layer) {
        layer.set(pipeline);
        return pipeline;
    }

    @ModifyExpressionValue(method = "createShader", at = @At(value = "FIELD",
            target = "Lcom/mojang/renderpearl/api/pipeline/ColorTargetState;DEFAULT:Lcom/mojang/renderpearl/api/pipeline/ColorTargetState;"))
    private static ColorTargetState paintedvoid$onlyBlockView(ColorTargetState original, @Share("layer") LocalRef<RenderPipeline> layer) {
        return layer.get().getColorTargetStates().getFirst();
    }

    /** Both of the layers that ask for this cut out clear pixels in the same way. */
    @ModifyExpressionValue(method = "createShader", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;supportsFragmentDiscard()Z"))
    private static boolean paintedvoid$cutOutClearPixels(boolean original) {
        return true;
    }
}
