package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//?}
//? if >=1.21.9
import net.minecraft.client.renderer.state.level.CameraRenderState;
//? if <1.21.9
/*import net.minecraft.client.renderer.rendertype.RenderType;*/
//? if <1.21.2
/*import net.minecraft.world.entity.Entity;*/
import net.minecraft.world.entity.LivingEntity;
//? if >=1.21.2
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws mobs with their painting, or like the sky (see MobRender). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    //? if >=1.21.9 {
    @Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";
    @Unique
    private static final String LAYER = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V";
    //?} else if >=1.21.2 {
    /*@Unique
    private static final String SUBMIT = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    @Unique
    private static final String LAYER = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V";
    *///?} else {
    /*@Unique
    private static final String SUBMIT = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    @Unique
    private static final String LAYER = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V";
    *///?}

    //? if >=1.21.2 {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void paintedvoid$rememberKey(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
        MobStates.rememberKey(state, entity instanceof Mob mob ? PaintKeys.of(mob) : null);
    }
    //?}

    //? if >=1.21.9 {
    @WrapMethod(method = SUBMIT)
    private void paintedvoid$drawBody(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original) {
        MobRender.draw(new Drawing(collector), state, () -> original.call(state, pose, collector, camera));
    }
    //?} elif >=1.21.2 {
    /*@WrapMethod(method = SUBMIT)
    private void paintedvoid$drawBody(LivingEntityRenderState state, PoseStack pose, MultiBufferSource buffers, int light, Operation<Void> original) {
        MobRender.draw(new Drawing(buffers), state, () -> original.call(state, pose, buffers, light));
    }
    *///?} else {
    /*@WrapMethod(method = SUBMIT)
    private void paintedvoid$drawBody(LivingEntity mob, float yRot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, Operation<Void> original) {
        MobRender.draw(new Drawing(buffers), mob, () -> original.call(mob, yRot, partialTick, pose, buffers, light));
    }
    *///?}

    //? if <1.21.9 {
    /*@WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer paintedvoid$watchBody(MultiBufferSource buffers, RenderType type, Operation<VertexConsumer> original) { return original.call(ModelBuffers.watch(buffers), type); }
    *///?}

    //? if >=1.21.2 {
    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = LAYER))
    private void paintedvoid$drawLayers(RenderLayer<?, ?> layer, PoseStack pose, SubmitNodeCollector collector, int light, EntityRenderState state, float yRot, float xRot,
                                        Operation<Void> original) {
        MobRender.drawLayer(layer, state, new Drawing(collector), () -> original.call(layer, pose, Drawing.watched(collector), light, state, yRot, xRot));
    }
    //?} else {
    /*@WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = LAYER))
    private void paintedvoid$drawLayers(RenderLayer<?, ?> layer, PoseStack pose, MultiBufferSource buffers, int light, Entity mob, float walk, float speed, float partialTick, float age, float yRot, float xRot,
                                        Operation<Void> original) {
        MobRender.drawLayer(layer, mob, new Drawing(buffers), () -> original.call(layer, pose, Drawing.watched(buffers), light, mob, walk, speed, partialTick, age, yRot, xRot));
    }
    *///?}
}
