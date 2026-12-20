package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintFlag;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.fluid.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Clear blocks go in the "solid" layer, which only blocks the view (see SkyBlocks).
 * Painted blocks can have see-through pixels, so they're drawn as cutout (or stay translucent).
 */
@Mixin(RenderLayers.class)
public class RenderLayersMixin {
    @Inject(method = "getBlockLayer", at = @At("RETURN"), cancellable = true)
    private static void paintedvoid$layer(BlockState state, CallbackInfoReturnable<RenderLayer> cir) {
        if (com.paintedvoid.client.SeeThrough.VANILLA.get()) return;
        cir.setReturnValue(paintedvoid$pick(state, cir.getReturnValue()));
    }

    /** Pistons and falling blocks too. */
    @Inject(method = "getMovingBlockLayer", at = @At("RETURN"), cancellable = true)
    private static void paintedvoid$movingLayer(BlockState state, CallbackInfoReturnable<RenderLayer> cir) {
        cir.setReturnValue(paintedvoid$pick(state, cir.getReturnValue()));
    }

    private static RenderLayer paintedvoid$pick(BlockState state, RenderLayer vanilla) {
        if (!PaintFlag.painted(state.getBlock())) return RenderLayer.getSolid();
        return vanilla == RenderLayer.getSolid() ? RenderLayer.getCutoutMipped() : vanilla;
    }

    /** Painted liquids can be see-through (lava too), so every liquid is drawn translucent. */
    @Inject(method = "getFluidLayer", at = @At("RETURN"), cancellable = true)
    private static void paintedvoid$translucentFluids(FluidState state, CallbackInfoReturnable<RenderLayer> cir) {
        cir.setReturnValue(RenderLayer.getTranslucent());
    }
}
