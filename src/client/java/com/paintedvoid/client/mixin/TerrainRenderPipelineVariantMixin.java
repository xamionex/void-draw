package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.paintedvoid.client.SkyBlocks;
import net.minecraft.client.renderer.pipeline.variant.TerrainRenderPipelineVariant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Makes the "solid" layer block the view without drawing anything (see SkyBlocks). */
@Mixin(TerrainRenderPipelineVariant.class)
public class TerrainRenderPipelineVariantMixin {
    @WrapOperation(method = "<clinit>", at = @At(value = "NEW", target = "net/minecraft/client/renderer/pipeline/variant/TerrainRenderPipelineVariant", ordinal = 0))
    private static TerrainRenderPipelineVariant paintedvoid$onlyBlockView(String name, ColorTargetState color, boolean supportsOit, boolean cutout,
                                                                          float threshold, int faceSize, int bakedFaceSize,
                                                                          Operation<TerrainRenderPipelineVariant> original) {
        return original.call(name, SkyBlocks.NO_COLOR, supportsOit, true, SkyBlocks.ALPHA_CUTOUT, faceSize, bakedFaceSize);
    }
}
