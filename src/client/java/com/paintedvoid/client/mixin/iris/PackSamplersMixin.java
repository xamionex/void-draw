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
@Mixin(targets = "net.irisshaders.iris.samplers.PackSamplers")
public class PackSamplersMixin {
    //? if >=26.3 {
    /** Every texture has to be known before the first frame, but the programs that need this one are made later. */
    @Inject(method = "<init>(Lnet/irisshaders/iris/gl/buffer/ShaderStorageBufferHolder;)V", at = @At("RETURN"))
    private void paintedvoid$reserveSheet(CallbackInfo ci) { IrisLooks.reserveSheet(this); }
    //?}
}
