package com.paintedvoid.client.mixin.bbe;

import com.paintedvoid.client.ChestShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Better Block Entities would make painted chests part of the chunks with their normal look. This leaves them to the game, see ChestRendererMixin. It comes after their mixin, which adds the method. */
@Mixin(value = BlockEntity.class, priority = 1500)
public abstract class BlockEntityMixin {
    @Shadow public abstract BlockState getBlockState();

    @Inject(method = "bbe$isSupportedBlockEntity", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void paintedvoid$leaveChests(CallbackInfoReturnable<Boolean> cir) {
        if (ChestShape.isChanged(getBlockState().getBlock())) cir.setReturnValue(false);
    }
}
