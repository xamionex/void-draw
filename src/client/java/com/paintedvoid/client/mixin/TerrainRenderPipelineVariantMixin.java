package com.paintedvoid.client.mixin;

//? if >=26.4 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.paintedvoid.client.compat.SkyBlocks;
import net.minecraft.client.renderer.pipeline.variant.TerrainRenderPipelineVariant;
import org.spongepowered.asm.mixin.injection.At;
//?} else
/*import net.minecraft.client.Minecraft;*/
import org.spongepowered.asm.mixin.Mixin;

/** Makes the "solid" layer block the view and lets the sky show (see SkyBlocks). Before 26.4, RenderPipelinesMixin does that. */
//? if >=26.4 {
@Mixin(TerrainRenderPipelineVariant.class)
//?} else
/*@Mixin(Minecraft.class)*/
public class TerrainRenderPipelineVariantMixin {
    //? if >=26.4 {
    @WrapOperation(method = "<clinit>", at = @At(value = "NEW", target = "net/minecraft/client/renderer/pipeline/variant/TerrainRenderPipelineVariant", ordinal = 0))
    private static TerrainRenderPipelineVariant paintedvoid$onlyBlockView(String name, ColorTargetState color, boolean supportsOit, boolean cutout,
                                                                          float threshold, int faceSize, int bakedFaceSize,
                                                                          Operation<TerrainRenderPipelineVariant> original) {
        return original.call(name, SkyBlocks.OVER_SKY, supportsOit, true, SkyBlocks.ALPHA_CUTOUT, faceSize, bakedFaceSize);
    }
    //?}
}
