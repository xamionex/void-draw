package com.paintedvoid.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.BusyPlayers;
//? if <1.21.9 {
/*import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
*///?} else
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=26.1 || <1.21.9
import net.minecraft.client.renderer.entity.EntityRenderer;
//? if >=1.21.9 <26.1
/*import net.minecraft.client.renderer.entity.player.AvatarRenderer;*/
//? if <1.21.9
/*import net.minecraft.client.renderer.entity.player.PlayerRenderer;*/
//? if >=1.21.9
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//? if >=26.1
import net.minecraft.client.renderer.entity.state.EntityRenderState;
//? if >=1.21.2 <1.21.9
/*import net.minecraft.client.renderer.entity.state.PlayerRenderState;*/
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else if >=1.21.9
/*import net.minecraft.client.renderer.state.CameraRenderState;*/
//? if <1.21.9
/*import net.minecraft.network.chat.Component;*/
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Above the name, and only when the name shows too, so it doesn't give away invisible players. Labels of other mods stack. */
//? if >=26.1 {
@Mixin(EntityRenderer.class)
public abstract class BusyPlayerMixin {
//?} else if >=1.21.9 {
/*@Mixin(AvatarRenderer.class)
public abstract class BusyPlayerMixin {
*///?} else if >=1.21.2 {
/*@Mixin(PlayerRenderer.class)
public abstract class BusyPlayerMixin extends EntityRenderer<AbstractClientPlayer, PlayerRenderState> {
    private BusyPlayerMixin() { super(null); }

*///?} else {
/*@Mixin(PlayerRenderer.class)
public abstract class BusyPlayerMixin extends EntityRenderer<AbstractClientPlayer> {
    private BusyPlayerMixin() { super(null); }

*///?}
    /** The same distance that the game has between the name and the score below it. */
    @Unique private static final float LINE = 9 * 1.15f * 0.025f;

    //? if >=26.1 {
    @Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void paintedvoid$showBusy(EntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, int offset, CallbackInfo ci) {
        if (state.nameTag == null || !(state instanceof AvatarRenderState player) || !BusyPlayers.contains(player.id)) return;
        pose.translate(0, LINE, 0);
        collector.submitNameTag(pose, state.nameTagAttachment, offset, BusyPlayers.LABEL, !state.isDiscrete, state.lightCoords, /*? if <26.2 {*//*state.distanceToCameraSq, *//*?}*/camera);
    }
    //?} else if >=1.21.9 {
    /*@Inject(method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void paintedvoid$showBusy(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (state.nameTag == null || !BusyPlayers.contains(state.id)) return;
        pose.translate(0, LINE, 0);
        collector.submitNameTag(pose, state.nameTagAttachment, state.showExtraEars ? -10 : 0, BusyPlayers.LABEL, !state.isDiscrete, state.lightCoords, state.distanceToCameraSq, camera);
    }
    *///?} else if >=1.21.2 {
    /*@Inject(method = "renderNameTag(Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void paintedvoid$showBusy(PlayerRenderState state, Component name, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!BusyPlayers.contains(state.id)) return;
        pose.translate(0, LINE, 0);
        super.renderNameTag(state, BusyPlayers.LABEL, pose, buffers, light);
    }
    *///?} else {
    /*@Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void paintedvoid$showBusy(AbstractClientPlayer player, Component name, PoseStack pose, MultiBufferSource buffers, int light, float delta, CallbackInfo ci) {
        if (!BusyPlayers.contains(player.getId())) return;
        pose.translate(0, LINE, 0);
        super.renderNameTag(player, BusyPlayers.LABEL, pose, buffers, light, delta);
    }
    *///?}
}
