package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.compat.Drawing;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
//? if >=1.21.2
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//? if >=1.21.9
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
//? if <26.1
/*import net.minecraft.core.Direction;*/
//? if <1.21.2 {
/*import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
*///?}
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Heads that players and mobs wear. */
@Mixin(CustomHeadLayer.class)
public class CustomHeadLayerMixin {
    @Unique
    private static Block paintedvoid$head(SkullBlock.Type type) {
        return type instanceof SkullBlock.Types t ? switch (t) {
            case SKELETON -> Blocks.SKELETON_SKULL;
            case WITHER_SKELETON -> Blocks.WITHER_SKELETON_SKULL;
            case PLAYER -> Blocks.PLAYER_HEAD;
            case ZOMBIE -> Blocks.ZOMBIE_HEAD;
            case CREEPER -> Blocks.CREEPER_HEAD;
            case DRAGON -> Blocks.DRAGON_HEAD;
            case PIGLIN -> Blocks.PIGLIN_HEAD;
        } : Blocks.AIR;
    }

    //? if >=26.1 {
    @WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/SkullBlockRenderer;submitSkull(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/model/object/skull/SkullModelBase;Lnet/minecraft/client/renderer/rendertype/RenderType;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void paintedvoid$paint(float animation, PoseStack pose, SubmitNodeCollector collector, int light, SkullModelBase model, RenderType type, int outline,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress, Operation<Void> original, @Local(argsOnly = true) LivingEntityRenderState state) {
        ModelPaint.draw(paintedvoid$head(state.wornHeadType), new Drawing(collector), Look.Kind.ITEM,
                () -> original.call(animation, pose, collector, light, model, type, outline, breakProgress));
    }
    //?} else if >=1.21.9 {
    /*@WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/SkullBlockRenderer;submitSkull(Lnet/minecraft/core/Direction;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/model/object/skull/SkullModelBase;Lnet/minecraft/client/renderer/rendertype/RenderType;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void paintedvoid$paint(Direction facing, float turn, float animation, PoseStack pose, SubmitNodeCollector collector, int light, SkullModelBase model, RenderType type, int outline,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress, Operation<Void> original, @Local(argsOnly = true) LivingEntityRenderState state) {
        ModelPaint.draw(paintedvoid$head(state.wornHeadType), new Drawing(collector), Look.Kind.ITEM,
                () -> original.call(facing, turn, animation, pose, collector, light, model, type, outline, breakProgress));
    }
    *///?} else {
    /*@WrapOperation(
            //? if >=1.21.2 {
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            //?} else
            /^method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",^/
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/SkullBlockRenderer;renderSkull(Lnet/minecraft/core/Direction;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/SkullModelBase;Lnet/minecraft/client/renderer/RenderType;)V"))
    private void paintedvoid$paint(Direction facing, float turn, float animation, PoseStack pose, MultiBufferSource buffers, int light, SkullModelBase model, RenderType type,
                                   Operation<Void> original, @Local(argsOnly = true) /^? if >=1.21.2 {^/LivingEntityRenderState/^?} else {^//^¹LivingEntity¹^//^?}^/ state) {
        //? if >=1.21.4 {
        Block head = paintedvoid$head(state.wornHeadType);
        //?} else if >=1.21.2 {
        /^Block head = Block.byItem(state.headItem.getItem());
        ^///?} else
        /^Block head = Block.byItem(state.getItemBySlot(EquipmentSlot.HEAD).getItem());^/
        ModelPaint.draw(head, new Drawing(buffers), Look.Kind.ITEM,
                () -> original.call(facing, turn, animation, pose, Drawing.watched(buffers), light, model, type));
    }
    *///?}
}
