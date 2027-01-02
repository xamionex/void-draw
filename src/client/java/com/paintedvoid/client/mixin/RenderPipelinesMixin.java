package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//? if >=1.21.5
import com.mojang.blaze3d.pipeline.RenderPipeline;
//? if <1.21.5
/*import com.mojang.blaze3d.vertex.VertexFormat;*/
//? if >=26.4
import com.llamalad7.mixinextras.sugar.Local;
//? if >=26.4
import com.paintedvoid.client.compat.LookUniforms;
import com.paintedvoid.client.compat.SkyBlocks;
//? if <1.21.5
/*import net.minecraft.client.renderer.RenderType;*/
//? if >=26.4
import net.minecraft.client.renderer.pipeline.variant.TerrainRenderPipelineVariant;
//? if >=1.21.5
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.5 <26.4
/*import org.spongepowered.asm.mixin.Unique;*/
import org.spongepowered.asm.mixin.injection.At;

/** Gives the "solid" layer the shader for the looks of clear blocks (see SkyBlocks). */
//? if >=1.21.5 {
@Mixin(RenderPipelines.class)
//?} else
/*@Mixin(RenderType.class)*/
public class RenderPipelinesMixin {
    //? if >=26.4 {
    @WrapOperation(method = "lambda$terrain$0", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;withFragmentShader(Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;"))
    private static RenderPipeline.Builder paintedvoid$look(RenderPipeline.Builder builder, String shader, Operation<RenderPipeline.Builder> original,
                                                           @Local(argsOnly = true, ordinal = 0) RenderPipelines.TerrainParameters params) {
        return params.variant() == TerrainRenderPipelineVariant.SOLID ? builder.withFragmentShader(SkyBlocks.SHADER).withBindGroupLayout(LookUniforms.LAYOUT) : original.call(builder, shader);
    }
    //?} elif >=1.21.5 {
    /*@Unique
    private static String paintedvoid$name;

    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;withLocation(Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;"))
    private static RenderPipeline.Builder paintedvoid$rememberName(RenderPipeline.Builder builder, String name, Operation<RenderPipeline.Builder> original) {
        paintedvoid$name = name;
        return original.call(builder, name);
    }

    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;build()Lcom/mojang/blaze3d/pipeline/RenderPipeline;"))
    private static RenderPipeline paintedvoid$look(RenderPipeline.Builder builder, Operation<RenderPipeline> original) {
        if (paintedvoid$name.equals("pipeline/solid") || paintedvoid$name.startsWith("pipeline/solid_terrain")) SkyBlocks.change(builder);
        return original.call(builder);
    }
    *///?} else {
    /*@WrapOperation(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/RenderType;create(Ljava/lang/String;Lcom/mojang/blaze3d/vertex/VertexFormat;Lcom/mojang/blaze3d/vertex/VertexFormat$Mode;IZZLnet/minecraft/client/renderer/RenderType$CompositeState;)Lnet/minecraft/client/renderer/RenderType$CompositeRenderType;"))
    private static RenderType.CompositeRenderType paintedvoid$look(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean cracks, boolean sorted, RenderType.CompositeState state,
                                                                   Operation<RenderType.CompositeRenderType> original) {
        return original.call(name, format, mode, size, cracks, sorted, name.equals("solid") ? SkyBlocks.layer() : state);
    }
    *///?}
}
