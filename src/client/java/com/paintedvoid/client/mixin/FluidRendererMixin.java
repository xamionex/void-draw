package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.PaintFlag;
//? if >=26.1 {
import net.minecraft.client.renderer.block.FluidRenderer;
//?} else
/*import net.minecraft.client.renderer.block.LiquidBlockRenderer;*/
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Water and lava stay invisible until someone paints them (the first time someone touches them). */
//? if >=26.1 {
@Mixin(FluidRenderer.class)
//?} else
/*@Mixin(LiquidBlockRenderer.class)*/
public class FluidRendererMixin {
    @Inject(method = "tesselate", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hideFluid(CallbackInfo ci, @Local(argsOnly = true) FluidState state) {
        if (!PaintFlag.visible(state.createLegacyBlock().getBlock())) ci.cancel();
    }
}
