package com.paintedvoid.client.mixin.bbe;

//? if >=1.21.6 <1.21.11 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.ModelPaint;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
//? if >=1.21.6 <1.21.11 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** Better Block Entities for 1.21.6 to 1.21.10 decides here if the game may draw chests, bells and so on, and which ones are part of the chunks. The game has to draw the painted ones, see ModelPaint. */
@Pseudo
@Mixin(targets = "betterblockentities.util.BlockEntityManager")
public class BlockEntityManagerMixin {
    //? if >=1.21.6 <1.21.11 {
    /*@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
    private static void paintedvoid$leaveModels(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) BlockEntity be) {
        if (ModelPaint.isOurs(be.getBlockState().getBlock())) cir.setReturnValue(true);
    }

    /^* They have no normal model in the chunks either. ^/
    @ModifyReturnValue(method = "isSupportedBlock", at = @At("RETURN"), require = 0)
    private static boolean paintedvoid$leaveModels(boolean supported, @Local(argsOnly = true) Block block) { return supported && !ModelPaint.isOurs(block); }
    *///?}
}
