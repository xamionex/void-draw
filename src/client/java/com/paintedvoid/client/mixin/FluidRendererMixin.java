package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintFlag;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Water and lava stay invisible until someone paints them (the first time someone touches them). */
@Mixin(FluidRenderer.class)
public class FluidRendererMixin {
    @Inject(method = "tesselate", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hideFluid(BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output,
                                       BlockState blockState, FluidState fluidState, CallbackInfo ci) {
        if (!PaintFlag.painted(fluidState.createLegacyBlock().getBlock())) ci.cancel();
    }
}
