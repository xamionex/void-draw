package com.paintedvoid.client.mixin;

import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** You can see through the clear pixels of painted leaves, so the sides between two of them are always drawn. */
@Mixin(LeavesBlock.class)
public class LeavesBlockMixin {
    @ModifyVariable(method = "setCutoutLeaves", at = @At("HEAD"), argsOnly = true)
    private static boolean paintedvoid$keepInnerSides(boolean cutoutLeaves) {
        return true;
    }
}
