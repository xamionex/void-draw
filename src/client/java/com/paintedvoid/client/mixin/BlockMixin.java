package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintFlag;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An invisible neighbour must not hide the faces of a painted block. */
@Mixin(Block.class)
public class BlockMixin {
    @Inject(method = "shouldDrawSide", at = @At("HEAD"), cancellable = true)
    private static void paintedvoid$drawNextToVoid(BlockState state, BlockState other, Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (!other.isAir() && !PaintFlag.painted(other.getBlock())) cir.setReturnValue(true);
    }
}
