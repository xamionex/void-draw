package com.paintedvoid.client.mixin;

//? if >=26.1
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.1
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the graphics settings from putting painted leaves in the "solid" layer, where nothing shows (see SkyBlocks). Before 26.1 they say their layer themselves, see BakedQuads. */
@Mixin(ModelBlockRenderer.class)
public class ModelBlockRendererMixin {
    //? if >=26.1 {
    @ModifyReturnValue(method = "forceOpaque", at = @At("RETURN"))
    private static boolean paintedvoid$keepClearPixels(boolean original) {
        return false;
    }
    //?}
}
