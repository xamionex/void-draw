package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.paintedvoid.client.LookUniforms;
import com.paintedvoid.client.SkyBlocks;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.TerrainRenderPipelineVariant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gives the "solid" layer the shader for the looks of clear blocks (see SkyBlocks). */
@Mixin(RenderPipelines.class)
public class RenderPipelinesMixin {
    @WrapOperation(method = "lambda$terrain$0", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;withFragmentShader(Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;"))
    private static RenderPipeline.Builder paintedvoid$look(RenderPipeline.Builder builder, String shader, Operation<RenderPipeline.Builder> original,
                                                           @Local(argsOnly = true, ordinal = 0) RenderPipelines.TerrainParameters params) {
        return params.variant() == TerrainRenderPipelineVariant.SOLID ? builder.withFragmentShader(SkyBlocks.SHADER).withBindGroupLayout(LookUniforms.LAYOUT) : original.call(builder, shader);
    }
}
