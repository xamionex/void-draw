package com.paintedvoid.client.mixin.iris;

import com.paintedvoid.client.IrisLooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.samplers.ProgramSamplers")
public class ProgramSamplersMixin {
    @Inject(method = "finish", at = @At("HEAD"))
    private void paintedvoid$addSheet(CallbackInfo ci) {
        if (IrisLooks.isCopying()) IrisLooks.addSheet(this);
    }
}
