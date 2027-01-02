package com.paintedvoid.client.mixin.sodium;

//? if >=1.21.6 <1.21.11 {
/*import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.ModelShape;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
*///?}
//? if <26.1 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if >=1.21.6 <1.21.11
/^import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;^/
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Before 26.1, Sodium moves blocks without see-through pixels to the "solid" layer, where they wouldn't show (see SkyBlocks). */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer")
public class BlockRendererMixin {
    //? if <26.1 {
    /*@Inject(method = "attemptPassDowngrade", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$keepLayer(CallbackInfoReturnable<?> info) { info.setReturnValue(null); }

    //? if >=1.21.6 <1.21.11 {
    /^/^¹* Better Block Entities gives these a normal model too, which isn't painted. Only the frame of bells is a normal model in the game itself. ¹^/
    @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$leaveOut(CallbackInfo ci, @Local(argsOnly = true) BlockState state) {
        if (ModelShape.isChanged(state.getBlock()) && !(state.getBlock() instanceof BellBlock)) ci.cancel();
    }
    ^///?}
    *///?}
}
