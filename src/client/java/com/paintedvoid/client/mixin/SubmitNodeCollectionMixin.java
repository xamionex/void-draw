package com.paintedvoid.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.ModelPaint;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** All models come through here, whatever they belong to (see ModelPaint and MobRender). */
@Mixin(SubmitNodeCollection.class)
public class SubmitNodeCollectionMixin {
    @Inject(method = "submitModel", at = @At("HEAD"), cancellable = true)
    private <S> void paintedvoid$paint(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint,
                                       UvMapping texture, int outline, CallbackInfo ci) {
        if (ModelPaint.replace(model, state, pose, light, overlay, texture, outline)
                || MobRender.replaceLayer((SubmitNodeCollection) (Object) this, model, state, pose, type, light, overlay, tint, outline)) ci.cancel();
    }
}
