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
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws boats and rafts with their painting, or like the sky (see MobRender). */
@Mixin(AbstractBoatRenderer.class)
public class AbstractBoatRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V", at = @At("TAIL"))
    private void paintedvoid$rememberKey(AbstractBoat boat, BoatRenderState state, float partialTicks, CallbackInfo ci) {
        state.setData(MobRender.KEY, PaintKeys.of(boat));
    }

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/resources/Identifier;III)V"))
    private void paintedvoid$drawPainting(SubmitNodeCollector collector, Model<Object> model, Object modelState, PoseStack pose, Identifier texture, int light, int overlay,
                                          int outline, Operation<Void> original, @Local(argsOnly = true) BoatRenderState state) {
        if (MobShape.isCapturing()) MobShape.capture(model, modelState, pose, texture, -1);
        else if (!MobRender.submit(collector, model, modelState, state, pose, texture, light, overlay, outline))
            original.call(collector, model, modelState, pose, texture, light, overlay, outline);
    }
}
