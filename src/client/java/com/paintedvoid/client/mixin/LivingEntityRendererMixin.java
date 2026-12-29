package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.MobShape;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws mobs with their painting, or like the sky (see MobRender). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Shadow public abstract Identifier getTextureLocation(LivingEntityRenderState state);

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void paintedvoid$rememberKey(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
        state.setData(MobRender.KEY, entity instanceof Mob mob ? PaintKeys.of(mob) : null);
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"))
    private void paintedvoid$drawPainting(SubmitNodeCollector collector, Model<Object> model, Object modelState, PoseStack pose, RenderType type, int light, int overlay,
                                          int tint, UvMapping uv, int outline, Operation<Void> original, @Local(argsOnly = true) LivingEntityRenderState state) {
        if (MobShape.isCapturing()) MobShape.capture(model, modelState, pose, getTextureLocation(state), tint);
        else if (!MobRender.submit(collector, model, modelState, state, pose, getTextureLocation(state), light, overlay, outline))
            original.call(collector, model, modelState, pose, type, light, overlay, tint, uv, outline);
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"))
    private void paintedvoid$drawLayers(RenderLayer<?, ?> layer, PoseStack pose, SubmitNodeCollector collector, int light, EntityRenderState state, float yRot, float xRot,
                                        Operation<Void> original) {
        Runnable drawing = () -> original.call(layer, pose, collector, light, state, yRot, xRot);
        if (!MobShape.isCapturing()) MobRender.drawLayer(layer, state, collector, drawing);
        else if (MobShape.wants(MobRender.layerOf(layer, state))) drawing.run();
    }
}
