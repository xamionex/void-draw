package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Turns off anisotropic filtering. It looks so far beyond the edges of a painting that it would mix in the ones next to it (see PaintSheet). */
@Mixin(Options.class)
public class OptionsMixin {
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;maxAnisotropyValue()I"))
    private int paintedvoid$keepPaintingsApart(int original) {
        return 1;
    }
}
