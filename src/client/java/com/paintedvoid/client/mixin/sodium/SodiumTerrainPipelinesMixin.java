package com.paintedvoid.client.mixin.sodium;

//? if >=26.2 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//? if <26.3
/*import com.llamalad7.mixinextras.sugar.Local;*/
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
//? if <26.3
/*import com.paintedvoid.client.Look;*/
import com.paintedvoid.client.compat.LookUniforms;
//? if <26.3
/*import com.paintedvoid.client.compat.OldIrisLooks;*/
import com.paintedvoid.client.compat.SkyBlocks;
//? if <26.3
/*import com.paintedvoid.client.compat.SodiumLook;*/
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.injection.At;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Sodium draws chunks with its own settings, so this takes over the ones of the "solid" layer from Minecraft (see SkyBlocks). Before 26.2, ShaderChunkRendererMixin does this. */
@Pseudo
//? if >=26.4 {
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines")
//?} else
/*@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer")*/
public class SodiumTerrainPipelinesMixin {
    //? if >=26.2 {
    @ModifyExpressionValue(method = "createShader", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;getPipeline()Lcom/mojang/blaze3d/pipeline/RenderPipeline;"))
    private static RenderPipeline paintedvoid$rememberLayer(RenderPipeline pipeline, @Share("layer") LocalRef<RenderPipeline> layer) {
        layer.set(pipeline);
        return pipeline;
    }

    @ModifyExpressionValue(method = "createShader", at = @At(value = "FIELD",
            target = "Lcom/mojang/renderpearl/api/pipeline/ColorTargetState;DEFAULT:Lcom/mojang/renderpearl/api/pipeline/ColorTargetState;"))
    private static ColorTargetState paintedvoid$onlyBlockView(ColorTargetState original, @Share("layer") LocalRef<RenderPipeline> layer) {
        return SkyBlocks.isClearLayer(layer.get()) ? SkyBlocks.OVER_SKY : original;
    }

    @WrapOperation(method = "createShader", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;withFragmentShader(Lnet/minecraft/resources/Identifier;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;"))
    private static RenderPipeline.Builder paintedvoid$look(RenderPipeline.Builder builder, Identifier shader, Operation<RenderPipeline.Builder> original, @Share("layer") LocalRef<RenderPipeline> layer) {
        if (!SkyBlocks.isClearLayer(layer.get())) return original.call(builder, shader);
        //? if <26.3
        /*if (SodiumLook.hasOldFadeName()) builder.withShaderDefine("OLD_FADE_NAME");*/
        return original.call(builder, SkyBlocks.SODIUM_SHADER).withBindGroupLayout(LookUniforms.LAYOUT);
    }

    //? if <26.3 {
    /*@ModifyExpressionValue(method = "createShader", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;build()Lcom/mojang/blaze3d/pipeline/RenderPipeline;"))
    private static RenderPipeline paintedvoid$forShaderPacks(RenderPipeline pipeline, @Local RenderPipeline.Builder builder, @Share("layer") LocalRef<RenderPipeline> layer) {
        if (SkyBlocks.isClearLayer(layer.get())) OldIrisLooks.add(pipeline, builder, Look.Kind.BLOCK, false);
        return pipeline;
    }
    *///?}

    /** Both of the layers that ask for this cut out clear pixels in the same way. */
    @ModifyExpressionValue(method = "createShader", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;supportsFragmentDiscard()Z"))
    private static boolean paintedvoid$cutOutClearPixels(boolean original) {
        return true;
    }
    //?}
}
