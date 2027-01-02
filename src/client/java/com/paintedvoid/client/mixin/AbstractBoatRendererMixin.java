package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//? if <1.21.9
/*import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;*/
import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.21.9
/*import com.mojang.blaze3d.vertex.VertexConsumer;*/
//? if >=1.21.2
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.compat.Drawing;
//? if >=1.21.2
import com.paintedvoid.client.compat.MobStates;
//? if <1.21.9
/*import com.paintedvoid.client.compat.ModelBuffers;*/
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
//?} else
/*import net.minecraft.client.renderer.entity.BoatRenderer;*/
//? if >=1.21.9
import net.minecraft.client.renderer.state.level.CameraRenderState;
//? if <1.21.9
/*import net.minecraft.client.renderer.rendertype.RenderType;*/
//? if >=1.21.2 {
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
//?} else
/*import net.minecraft.world.entity.vehicle.Boat;*/
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws boats and rafts with their painting, or like the sky (see MobRender). */
//? if >=1.21.2 {
@Mixin(AbstractBoatRenderer.class)
//?} else
/*@Mixin(BoatRenderer.class)*/
public class AbstractBoatRendererMixin {
    //? if >=1.21.9 {
    @Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";
    //?} else if >=1.21.2 {
    /*@Unique
    private static final String SUBMIT = "render(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    *///?} else {
    /*@Unique
    private static final String SUBMIT = "render(Lnet/minecraft/world/entity/vehicle/Boat;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    *///?}

    //? if >=1.21.2 {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V", at = @At("TAIL"))
    private void paintedvoid$rememberKey(AbstractBoat boat, BoatRenderState state, float partialTicks, CallbackInfo ci) {
        MobStates.rememberKey(state, PaintKeys.of(boat));
    }
    //?}

    //? if >=1.21.9 {
    @WrapMethod(method = SUBMIT)
    private void paintedvoid$drawBody(BoatRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original) {
        MobRender.draw(new Drawing(collector), state, () -> original.call(state, pose, collector, camera));
    }
    //?} elif >=1.21.2 {
    /*@WrapMethod(method = SUBMIT)
    private void paintedvoid$drawBody(BoatRenderState state, PoseStack pose, MultiBufferSource buffers, int light, Operation<Void> original) {
        MobRender.draw(new Drawing(buffers), state, () -> original.call(state, pose, buffers, light));
    }
    *///?} else {
    /*@WrapMethod(method = SUBMIT)
    private void paintedvoid$drawBody(Boat mob, float yRot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, Operation<Void> original) {
        MobRender.draw(new Drawing(buffers), mob, () -> original.call(mob, yRot, partialTick, pose, buffers, light));
    }
    *///?}

    //? if <1.21.9 {
    /*@WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer paintedvoid$watchBody(MultiBufferSource buffers, RenderType type, Operation<VertexConsumer> original) { return original.call(ModelBuffers.watch(buffers), type); }
    *///?}
}
