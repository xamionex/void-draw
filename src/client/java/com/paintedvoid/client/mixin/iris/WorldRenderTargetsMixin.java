package com.paintedvoid.client.mixin.iris;

//? if >=26.3 {
import com.paintedvoid.client.compat.IrisLooks;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.targets.WorldRenderTargets")
public class WorldRenderTargetsMixin {
    //? if >=26.3 {
    /** Copies draw to where their original does, which is known already and can't be added to any more. */
    @Inject(method = "register", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$sameAsOriginal(CallbackInfo ci) {
        if (IrisLooks.isCopying()) ci.cancel();
    }
    //?}
}
