package com.paintedvoid.client.mixin;

import net.minecraft.world.level.block.BaseEntityBlock;
//? if <1.21.4 {
/*import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SignBlock;
*///?}
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21.4 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** Before 1.21.4, chunks leave out the model of signs, which is where their painting is (see SignModels). */
@Mixin(BaseEntityBlock.class)
public abstract class SignBlockMixin {
    //? if <1.21.4 {
    /*@Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$showModel(CallbackInfoReturnable<RenderShape> cir) {
        if ((Object) this instanceof SignBlock) cir.setReturnValue(RenderShape.MODEL);
    }
    *///?}
}
