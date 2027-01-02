package com.paintedvoid.client.mixin.iris;

//? if >=26.3 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import com.paintedvoid.client.compat.IrisLooks;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if >=26.3 {
import java.util.List;
import java.util.Map;
//?}

/** A program of the shader pack. Unpainted things are drawn with changed copies of it (see IrisLooks). */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.programs.ExtendedShader")
public abstract class ExtendedShaderMixin /*? if >=26.3 {*/implements IrisLooks.Program/*?}*/ {
    //? if >=26.3 {
    @Unique private IrisLooks paintedvoid$looks;

    @Shadow public abstract FrontendRenderPipeline override(RenderPipeline source, FrontendRenderPipeline original, List<VertexFormat> formats);

    @Inject(method = "<init>", at = @At("RETURN"))
    private void paintedvoid$remember(@Coerce Object parent, String name, Map<?, String> sources, @Coerce Object directives, int[] drawBuffers, @Coerce Object blend,
                                      @Coerce Object alpha, @Coerce Object inputs, VertexFormat format, @Coerce Object key, CallbackInfo ci) {
        if (!IrisLooks.isCopying()) paintedvoid$looks = new IrisLooks(getClass(), parent, name, sources, directives, drawBuffers, blend, alpha, inputs, format, key);
    }

    @Inject(method = "override(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/frontend/FrontendRenderPipeline;Ljava/util/List;)Lcom/mojang/renderpearl/frontend/FrontendRenderPipeline;",
            at = @At("HEAD"), cancellable = true)
    private void paintedvoid$useCopy(RenderPipeline source, FrontendRenderPipeline original, List<VertexFormat> formats, CallbackInfoReturnable<FrontendRenderPipeline> cir) {
        IrisLooks.Program copy = paintedvoid$looks == null ? null : paintedvoid$looks.copyFor(source);
        if (copy != null) cir.setReturnValue(copy.paintedvoid$override(source, original, formats));
    }

    @Inject(method = "close", at = @At("RETURN"))
    private void paintedvoid$closeCopies(CallbackInfo ci) {
        if (paintedvoid$looks != null) paintedvoid$looks.close();
    }

    @Override
    public FrontendRenderPipeline paintedvoid$override(RenderPipeline source, FrontendRenderPipeline original, List<VertexFormat> formats) { return override(source, original, formats); }
    //?}
}
