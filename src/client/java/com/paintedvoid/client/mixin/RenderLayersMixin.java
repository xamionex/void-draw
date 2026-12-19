package com.paintedvoid.client.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.fluid.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Paintings can have see-through pixels, so solid blocks are drawn as cutout. */
@Mixin(RenderLayers.class)
public class RenderLayersMixin {
    @Inject(method = "getBlockLayer", at = @At("RETURN"), cancellable = true)
    private static void paintedvoid$cutout(BlockState state, CallbackInfoReturnable<RenderLayer> cir) {
        if (cir.getReturnValue() == RenderLayer.getSolid()) cir.setReturnValue(RenderLayer.getCutoutMipped());
    }

    /** Painted liquids can be see-through (lava too), so every liquid is drawn translucent. */
    @Inject(method = "getFluidLayer", at = @At("RETURN"), cancellable = true)
    private static void paintedvoid$translucentFluids(FluidState state, CallbackInfoReturnable<RenderLayer> cir) {
        cir.setReturnValue(RenderLayer.getTranslucent());
    }
}
