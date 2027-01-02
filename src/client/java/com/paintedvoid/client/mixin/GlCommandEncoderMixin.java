package com.paintedvoid.client.mixin;

//? if >=1.21.5 <26.3 {
/*import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.paintedvoid.client.compat.OldIrisLooks;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?} else
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** Tells the programs of shader packs before every draw if it's something unpainted. */
//? if >=1.21.5 <26.3 {
/*@Mixin(targets = "com.mojang.blaze3d.opengl.GlCommandEncoder")
*///?} else
@Mixin(Minecraft.class)
public class GlCommandEncoderMixin {
    //? if >=1.21.5 <26.3 {
    /*@Shadow private @Nullable RenderPipeline lastPipeline;
    @Shadow private @Nullable GlProgram lastProgram;

    @Inject(method = "trySetup", at = @At("RETURN"))
    private void paintedvoid$switchLook(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && lastPipeline != null && lastProgram != null) OldIrisLooks.prepare(lastPipeline, lastProgram);
    }
    *///?}
}
