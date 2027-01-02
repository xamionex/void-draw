package com.paintedvoid.client.mixin.ebe;

//? if <1.21.5 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.paintedvoid.client.compat.EnhancedModels;
import net.minecraft.world.level.block.Block;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
//? if <1.21.5 {
/*import org.spongepowered.asm.mixin.injection.At;

import java.util.HashSet;
*///?}

/** Enhanced Block Entities draws the blocks in this list itself, and the game draws all others. */
@Pseudo
@Mixin(targets = "foundationgames.enhancedblockentities.EnhancedBlockEntityRegistry")
public class EnhancedBlockEntityRegistryMixin {
    //? if <1.21.5 {
    /*@ModifyExpressionValue(method = "<clinit>", at = @At(value = "NEW", target = "java/util/HashSet"), remap = false, require = 0)
    private static HashSet<Block> paintedvoid$leaveModels(HashSet<Block> blocks) { return new EnhancedModels.Blocks(); }
    *///?}
}
