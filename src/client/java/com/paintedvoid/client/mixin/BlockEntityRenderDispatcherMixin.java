package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.ModelShape;
import com.paintedvoid.client.PaintFlag;
import com.paintedvoid.client.compat.Drawing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
//? if >=1.21.9 {
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?}
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
//? if >=1.21.5 <1.21.9
/*import net.minecraft.world.phys.Vec3;*/
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if <1.21.9
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;*/
//? if >=1.21.9
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What blocks show in addition to their model, like the text of signs, is hidden until they're painted too. Blocks pushed by a piston aren't hidden, because their models already depend on that. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @Unique
    private static boolean paintedvoid$isHidden(BlockEntity be) {
        Block block = be.getBlockState().getBlock();
        return !(be instanceof PistonMovingBlockEntity) && !ModelShape.isSpecial(block) && !PaintFlag.visible(block);
    }

    //? if >=1.21.9 {
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hide(CallbackInfoReturnable<BlockEntityRenderState> cir, @Local(argsOnly = true) BlockEntity be) {
        if (paintedvoid$isHidden(be)) cir.setReturnValue(null);
    }

    /** Chests, heads and so on are nothing but that, so they get their painting here. */
    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;submit(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void paintedvoid$paint(BlockEntityRenderer<?, BlockEntityRenderState> renderer, BlockEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                   CameraRenderState camera, Operation<Void> original) {
        ModelPaint.draw(((BlockEntityRenderStateAccessor) state).paintedvoid$getBlockState().getBlock(), new Drawing(collector), Look.Kind.BLOCK, () -> original.call(renderer, state, pose, collector, camera));
    }
    //?} else {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hide(CallbackInfo ci, @Local(argsOnly = true) BlockEntity be) {
        if (paintedvoid$isHidden(be)) ci.cancel();
    }

    //? if >=1.21.5 {
    /^* Chests, heads and so on are nothing but that, so they get their painting here. ^/
    @WrapOperation(method = "setupAndRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/world/phys/Vec3;)V"))
    private static void paintedvoid$paint(BlockEntityRenderer<BlockEntity> renderer, BlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                          Vec3 camera, Operation<Void> original) {
        ModelPaint.draw(be.getBlockState().getBlock(), new Drawing(buffers), Look.Kind.BLOCK, () -> original.call(renderer, be, partialTick, pose, Drawing.watched(buffers), light, overlay, camera));
    }
    //?} else {
    /^/^¹* Chests, heads and so on are nothing but that, so they get their painting here. ¹^/
    @WrapOperation(method = "setupAndRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
    private static void paintedvoid$paint(BlockEntityRenderer<BlockEntity> renderer, BlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                          Operation<Void> original) {
        ModelPaint.draw(be.getBlockState().getBlock(), new Drawing(buffers), Look.Kind.BLOCK, () -> original.call(renderer, be, partialTick, pose, Drawing.watched(buffers), light, overlay));
    }
    ^///?}
    *///?}
}
