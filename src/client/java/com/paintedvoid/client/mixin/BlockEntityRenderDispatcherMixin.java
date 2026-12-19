package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintFlag;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chests, signs, beds etc. are hidden until painted too. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void paintedvoid$hide(E be, float tickProgress, MatrixStack matrices,
                                                         VertexConsumerProvider consumers, CallbackInfo ci) {
        if (!PaintFlag.painted(be.getCachedState().getBlock())) ci.cancel();
    }
}
