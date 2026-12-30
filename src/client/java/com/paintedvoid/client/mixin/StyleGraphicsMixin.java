package com.paintedvoid.client.mixin;

import com.paintedvoid.client.style.Styles;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws our screens in the style that the player chose. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class StyleGraphicsMixin {
    @Inject(method = "blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledSprite(GuiPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
        if (Styles.sprite((GuiGraphicsExtractor) (Object) this, sprite, x, y, width, height, color)) ci.cancel();
    }

    @Inject(method = "innerBlit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledTexture(GuiPipeline pipeline, Identifier texture, int x0, int x1, int y0, int y1, float u0, float u1, float v0, float v1, int color, CallbackInfo ci) {
        if (Styles.texture((GuiGraphicsExtractor) (Object) this, texture, x0, x1, y0, y1)) ci.cancel();
    }
}
