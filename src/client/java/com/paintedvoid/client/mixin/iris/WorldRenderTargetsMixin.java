package com.paintedvoid.client.mixin.iris;

import com.paintedvoid.client.IrisLooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.targets.WorldRenderTargets")
public class WorldRenderTargetsMixin {
    /** Copies draw to where their original does, which is known already and can't be added to any more. */
    @Inject(method = "register", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$sameAsOriginal(CallbackInfo ci) {
        if (IrisLooks.isCopying()) ci.cancel();
    }
}
