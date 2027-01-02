package com.paintedvoid.client.mixin;

//? if >=26.4 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
//?} else if >=1.21.11
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;*/
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.11
import org.spongepowered.asm.mixin.injection.At;

/** Turns off anisotropic filtering, which exists from 1.21.11 on. It looks so far beyond the edges of a painting that it would mix in the ones next to it (see PaintSheet). */
@Mixin(Options.class)
public class OptionsMixin {
    //? if >=26.4 {
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;maxAnisotropyValue()I"))
    private int paintedvoid$keepPaintingsApart(int original) {
        return 1;
    }
    //?} else if >=1.21.11 {
    /*@ModifyReturnValue(method = "maxAnisotropyValue", at = @At("RETURN"))
    private int paintedvoid$keepPaintingsApart(int original) {
        return 1;
    }
    *///?}
}
