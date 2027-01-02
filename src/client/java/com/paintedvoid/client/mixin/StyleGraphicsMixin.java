package com.paintedvoid.client.mixin;

import com.paintedvoid.client.style.Styles;
//? if >=1.21.6 <26.4
/*import com.mojang.blaze3d.pipeline.RenderPipeline;*/
//? if <1.21.2
/*import com.mojang.blaze3d.systems.RenderSystem;*/
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=26.4
import net.minecraft.client.gui.GuiPipeline;
//? if >=1.21.2 <1.21.6
/*import net.minecraft.client.renderer.RenderType;*/
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.2 <1.21.6 {

/*import java.util.function.Function;
*///?}

/** Draws our screens in the style that the player chose. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class StyleGraphicsMixin {
    //? if >=26.4 {
    @Inject(method = "blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledSprite(GuiPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
    //?} else if >=1.21.6 {
    /*@Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledSprite(RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
    *///?} else if >=1.21.2 {
    /*@Inject(method = "blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledSprite(Function<Identifier, RenderType> pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "blitSprite(Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledSprite(Identifier sprite, int x, int y, int z, int width, int height, CallbackInfo ci) {
        int color = Math.round(RenderSystem.getShaderColor()[3] * 255) << 24;
    *///?}
        if (Styles.sprite((GuiGraphicsExtractor) (Object) this, sprite, x, y, width, height, color)) ci.cancel();
    }

    //? if >=26.4 {
    @Inject(method = "innerBlit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledTexture(GuiPipeline pipeline, Identifier texture, int x0, int x1, int y0, int y1, float u0, float u1, float v0, float v1, int color, CallbackInfo ci) {
    //?} else if >=1.21.6 {
    /*@Inject(method = "innerBlit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledTexture(RenderPipeline pipeline, Identifier texture, int x0, int x1, int y0, int y1, float u0, float u1, float v0, float v1, int color, CallbackInfo ci) {
    *///?} else if >=1.21.2 {
    /*@Inject(method = "innerBlit(Ljava/util/function/Function;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledTexture(Function<Identifier, RenderType> pipeline, Identifier texture, int x0, int x1, int y0, int y1, float u0, float u1, float v0, float v1, int color, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "innerBlit(Lnet/minecraft/resources/Identifier;IIIIIFFFF)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$styledTexture(Identifier texture, int x0, int x1, int y0, int y1, int z, float u0, float u1, float v0, float v1, CallbackInfo ci) {
    *///?}
        if (Styles.texture((GuiGraphicsExtractor) (Object) this, texture, x0, x1, y0, y1)) ci.cancel();
    }
}
