package com.paintedvoid.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.ClientOptions;
import com.paintedvoid.client.LookTypes;
import com.paintedvoid.client.ShapeTextures;
import net.minecraft.client.model.object.equipment.ShieldModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shields have the look of unpainted items until painted, then they are drawn in their real 3D shape with the painting. */
@Mixin(ShieldSpecialRenderer.class)
public class ShieldSpecialRendererMixin {
    @Shadow @Final private SpriteGetter sprites;
    @Shadow @Final private ShieldModel model;

    @Inject(method = "submit(Lnet/minecraft/core/component/DataComponentMap;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V",
            at = @At("HEAD"), cancellable = true)
    private void paintedvoid$paintedShield(@Nullable DataComponentMap components, PoseStack poseStack, SubmitNodeCollector collector,
                                           int light, int overlay, boolean glint, int outlineColor, CallbackInfo ci) {
        Identifier tex = ShapeTextures.full(PaintKeys.SHIELD);
        if (tex == null && !ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS)) return;
        ci.cancel();
        if (tex == null) {
            collector.submitModel(model, Unit.INSTANCE, poseStack, LookTypes.shield(), light, overlay, outlineColor);
            return;
        }
        collector.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(tex), light, overlay, outlineColor);
        if (glint) {
            // drawn separately, like on shields with banner patterns
            collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.patternedShieldGlint(), light, overlay, -1,
                    sprites.get(Sheets.SHIELD_BASE), 0);
        }
    }
}
