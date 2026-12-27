package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.ChestShape;
import com.paintedvoid.client.ClientOptions;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.ShapeTextures;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws chests with their painting. Where they're clear they look like the sky, the same way as mobs (see MobRender). */
@Mixin(ChestRenderer.class)
public class ChestRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
    private void paintedvoid$rememberBlock(BlockEntity chest, ChestRenderState state, float partialTicks, Vec3 camera,
                                           ModelFeatureRenderer.CrumblingOverlay breakProgress, CallbackInfo ci) {
        Block block = chest.getBlockState().getBlock();
        state.setData(ChestShape.CHANGED, ChestShape.isChanged(block) ? block : null);
    }

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"))
    private void paintedvoid$drawPainting(SubmitNodeCollector collector, Model<Object> model, Object open, PoseStack pose, int light, int overlay, int tint,
                                          SpriteId sprite, SpriteGetter sprites, int outline, Operation<Void> original, @Local(argsOnly = true) ChestRenderState state) {
        Block block = state.getData(ChestShape.CHANGED);
        if (block == null) {
            original.call(collector, model, open, pose, light, overlay, tint, sprite, sprites, outline);
            return;
        }
        if (ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS)) MobRender.submitSky(collector, model, open, pose, ChestShape.normalTexture(block, state.type), light, overlay);
        Identifier paint = ShapeTextures.chest(PaintKeys.of(block), state.type);
        if (paint != null) collector.submitModel(model, open, pose, RenderTypes.entityCutoutCull(paint), light, overlay, outline);
    }
}
