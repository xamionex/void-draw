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
@Mixin(targets = "net.irisshaders.iris.samplers.ProgramSamplers")
public class ProgramSamplersMixin {
    //? if >=26.3 {
    @Inject(method = "finish", at = @At("HEAD"))
    private void paintedvoid$addSheet(CallbackInfo ci) {
        if (IrisLooks.isCopying()) IrisLooks.addSheet(this);
    }
    //?}
}
