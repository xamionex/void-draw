package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintFlag;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chests, signs etc. are hidden until painted too. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hide(BlockEntity be, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breakProgress,
                                  boolean isGloballyRendered, CallbackInfoReturnable<BlockEntityRenderState> cir) {
        if (!PaintFlag.painted(be.getBlockState().getBlock())) cir.setReturnValue(null);
    }
}
