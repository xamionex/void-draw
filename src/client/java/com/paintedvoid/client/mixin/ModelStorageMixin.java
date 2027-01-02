package com.paintedvoid.client.mixin;

//? if >=1.21.9 <26.2 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.compat.LookTypes;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.injection.At;
*///?} else
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** The looks that go over the sky are blended, but have to be drawn together with what's solid. From 26.2 on, ModelMixin does that. */
//? if >=1.21.9 <26.2 {
/*@Mixin(ModelFeatureRenderer.Storage.class)
*///?} else
@Mixin(Minecraft.class)
public class ModelStorageMixin {
    //? if >=26.1 <26.2 {
    /*@ModifyExpressionValue(method = "add", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderType;hasBlending()Z"))
    private boolean paintedvoid$solid(boolean blended, @Local(argsOnly = true) RenderType type) { return blended && !LookTypes.isOverSky(type.pipeline()); }
    *///?} else if >=1.21.9 <26.1 {
    /*@ModifyExpressionValue(method = "add", at = @At(value = "INVOKE", target = "Ljava/util/Optional;isEmpty()Z"))
    private boolean paintedvoid$solid(boolean solid, @Local(argsOnly = true) RenderType type) { return solid || LookTypes.isOverSky(type.pipeline()); }
    *///?}
}
