package com.paintedvoid.client.mixin;

//? if <1.21.11 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
*///?} else
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if >=1.21.11
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** You can see through the clear pixels of painted leaves, so the sides between two of them are always drawn. Before 1.21.11 only other mods leave them out. */
//? if >=1.21.11 {
@Mixin(LeavesBlock.class)
//?} else
/*@Mixin(BlockBehaviour.BlockStateBase.class)*/
public class LeavesBlockMixin {
    //? if >=1.21.11 {
    @ModifyVariable(method = "setCutoutLeaves", at = @At("HEAD"), argsOnly = true)
    private static boolean paintedvoid$keepInnerSides(boolean cutoutLeaves) {
        return true;
    }
    //?} else {
    /*@ModifyReturnValue(method = "skipRendering", at = @At("RETURN"))
    private boolean paintedvoid$keepInnerSides(boolean skipped, @Local(argsOnly = true) BlockState other) {
        return skipped && !(other.getBlock() instanceof LeavesBlock);
    }
    *///?}
}
