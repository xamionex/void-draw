package com.paintedvoid.client.mixin.iris;

//? if >=26.3 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.paintedvoid.client.compat.IrisLooks;
import com.paintedvoid.client.compat.SkyBlocks;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
//?} elif >=1.21.5 {
/*//? if >=26.2 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
//?}
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.paintedvoid.client.compat.OldIrisLooks;
//? if >=26.2
import com.paintedvoid.client.compat.SkyBlocks;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Iris asks here which program of the shader pack should draw something (see IrisLooks). */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisPipelines")
public class IrisPipelinesMixin {
    //? if >=26.3 {
    /** Iris doesn't know ours, and would leave out everything that uses them. */
    @ModifyVariable(method = "getPipeline(Lnet/irisshaders/iris/pipeline/IrisRenderingPipeline;Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/irisshaders/iris/targets/WorldRenderTargets$Phase;)Lnet/irisshaders/iris/pipeline/programs/ShaderKey;",
            at = @At("HEAD"), argsOnly = true)
    private static RenderPipeline paintedvoid$standIn(RenderPipeline pipeline) { return IrisLooks.standIn(pipeline); }

    /** It takes every layer that is blended for water, and water can't be drawn together with solid blocks. */
    @ModifyExpressionValue(method = "sodiumPipeline", at = @At(value = "INVOKE", target = "Ljava/util/Optional;isPresent()Z"))
    private static boolean paintedvoid$solidIsNotWater(boolean blended, @Local(argsOnly = true) RenderPipeline pipeline) {
        return blended && !SkyBlocks.isClearLayer(pipeline);
    }
    //?} elif >=1.21.5 {
    /*/^* Iris doesn't know ours, and would leave out everything that uses them. ^/
    @ModifyVariable(method = "getPipeline", at = @At("HEAD"), argsOnly = true)
    private static RenderPipeline paintedvoid$standIn(RenderPipeline pipeline) { return OldIrisLooks.standIn(pipeline); }

    //? if >=26.2 {
    /^* It takes every layer that is blended for water. ^/
    @ModifyExpressionValue(method = "getPipeline", at = @At(value = "INVOKE", target = "Ljava/util/Optional;isPresent()Z"))
    private static boolean paintedvoid$solidIsNotWater(boolean blended, @Local(argsOnly = true) RenderPipeline pipeline) {
        return blended && !SkyBlocks.isClearLayer(pipeline);
    }
    //?}
    *///?}
}
