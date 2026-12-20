package com.paintedvoid.client.mixin;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.ShapeTextures;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.ShieldEntityModel;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.item.model.special.ShieldModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.ComponentMap;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shields are invisible until painted, then drawn in their real 3D shape with the painting. */
@Mixin(ShieldModelRenderer.class)
public class ShieldModelRendererMixin {
    @Shadow @Final private ShieldEntityModel model;

    @Inject(method = "render(Lnet/minecraft/component/ComponentMap;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IIZ)V",
            at = @At("HEAD"), cancellable = true)
    private void paintedvoid$paintedShield(@Nullable ComponentMap data, ItemDisplayContext ctx, MatrixStack matrices,
                                           VertexConsumerProvider consumers, int light, int overlay, boolean glint, CallbackInfo ci) {
        ci.cancel();
        Identifier tex = ShapeTextures.full(PaintKeys.SHIELD);
        if (tex == null) return;
        matrices.push();
        matrices.scale(1f, -1f, -1f);
        VertexConsumer vc = ItemRenderer.getItemGlintConsumer(consumers, RenderLayer.getEntityCutoutNoCull(tex),
                ctx == ItemDisplayContext.GUI, glint);
        model.getHandle().render(matrices, vc, light, overlay);
        model.getPlate().render(matrices, vc, light, overlay);
        matrices.pop();
    }
}
