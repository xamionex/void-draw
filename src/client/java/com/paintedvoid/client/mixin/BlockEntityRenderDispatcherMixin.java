package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.ModelShape;
import com.paintedvoid.client.PaintFlag;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What blocks show in addition to their model, like the text of signs, is hidden until they're painted too. Blocks pushed by a piston aren't hidden, because their models already depend on that. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hide(BlockEntity be, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breakProgress,
                                  boolean isGloballyRendered, CallbackInfoReturnable<BlockEntityRenderState> cir) {
        Block block = be.getBlockState().getBlock();
        if (!(be instanceof PistonMovingBlockEntity) && !ModelShape.isSpecial(block) && !PaintFlag.visible(block)) cir.setReturnValue(null);
    }

    /** Chests, heads and so on are nothing but that, so they get their painting here. */
    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;submit(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void paintedvoid$paint(BlockEntityRenderer<?, BlockEntityRenderState> renderer, BlockEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                   CameraRenderState camera, Operation<Void> original) {
        ModelPaint.draw(((BlockEntityRenderStateAccessor) state).paintedvoid$getBlockState().getBlock(), collector, Look.Kind.BLOCK, () -> original.call(renderer, state, pose, collector, camera));
    }
}
