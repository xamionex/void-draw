package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the graphics settings from putting painted leaves in the "solid" layer, where nothing shows (see SkyBlocks). */
@Mixin(ModelBlockRenderer.class)
public class ModelBlockRendererMixin {
    @ModifyReturnValue(method = "forceOpaque", at = @At("RETURN"))
    private static boolean paintedvoid$keepClearPixels(boolean original) {
        return false;
    }
}
