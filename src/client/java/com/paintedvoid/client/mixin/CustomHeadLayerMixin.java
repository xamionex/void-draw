package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelPaint;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Heads that players and mobs wear. */
@Mixin(CustomHeadLayer.class)
public class CustomHeadLayerMixin {
    @WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/SkullBlockRenderer;submitSkull(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/model/object/skull/SkullModelBase;Lnet/minecraft/client/renderer/rendertype/RenderType;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void paintedvoid$paint(float animation, PoseStack pose, SubmitNodeCollector collector, int light, SkullModelBase model, RenderType type, int outline,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress, Operation<Void> original, @Local(argsOnly = true) LivingEntityRenderState state) {
        Block block = state.wornHeadType instanceof SkullBlock.Types t ? switch (t) {
            case SKELETON -> Blocks.SKELETON_SKULL;
            case WITHER_SKELETON -> Blocks.WITHER_SKELETON_SKULL;
            case PLAYER -> Blocks.PLAYER_HEAD;
            case ZOMBIE -> Blocks.ZOMBIE_HEAD;
            case CREEPER -> Blocks.CREEPER_HEAD;
            case DRAGON -> Blocks.DRAGON_HEAD;
            case PIGLIN -> Blocks.PIGLIN_HEAD;
        } : Blocks.AIR;
        ModelPaint.draw(block, collector, Look.Kind.ITEM, () -> original.call(animation, pose, collector, light, model, type, outline, breakProgress));
    }
}
