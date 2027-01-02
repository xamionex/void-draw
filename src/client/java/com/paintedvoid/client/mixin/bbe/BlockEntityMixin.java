package com.paintedvoid.client.mixin.bbe;

import com.paintedvoid.client.ModelPaint;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Better Block Entities would make painted chests, bells and so on part of the chunks with their normal look. This leaves them to the game, see ModelPaint.
 * It comes after their mixin, which adds the methods. Their names depend on the version, and the ones for 1.21.6 to 1.21.10 work in another way, see BlockEntityManagerMixin.
 */
@Mixin(value = BlockEntity.class, priority = 1500)
public abstract class BlockEntityMixin {
    @Shadow public abstract BlockState getBlockState();

    @Inject(method = {"bbe$isSupportedBlockEntity", "supportedBlockEntity()Z", "terrainRenderingReady()Z"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void paintedvoid$leaveModels(CallbackInfoReturnable<Boolean> cir) {
        if (ModelPaint.isOurs(getBlockState().getBlock())) cir.setReturnValue(false);
    }
}
