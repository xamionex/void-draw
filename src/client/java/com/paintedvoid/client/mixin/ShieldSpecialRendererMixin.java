package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.ClientOptions;
import com.paintedvoid.client.compat.Drawing;
import com.paintedvoid.client.compat.LookTypes;
import com.paintedvoid.client.compat.PosedModel;
import com.paintedvoid.client.compat.SpecialModels;
import com.paintedvoid.client.ShapeTextures;
import net.minecraft.client.model.object.equipment.ShieldModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//? if >=1.21.4 {
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
//?} else
/*import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;*/
//? if >=1.21.9
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.resources.Identifier;
//? if >=1.21.9
import net.minecraft.util.Unit;
//? if <1.21.4 {
/*import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
*///?}
//? if >=1.21.4
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shields have the look of unpainted items until painted, then they are drawn in their real 3D shape with the painting. */
//? if >=1.21.4 {
@Mixin(ShieldSpecialRenderer.class)
//?} else
/*@Mixin(BlockEntityWithoutLevelRenderer.class)*/
public class ShieldSpecialRendererMixin {
    //? if >=26.1 {
    @Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/core/component/DataComponentMap;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V";
    @Shadow @Final private SpriteGetter sprites;
    //?} else if >=1.21.9 {
    /*@Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/core/component/DataComponentMap;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V";
    @Shadow @Final private SpriteGetter materials;
    *///?} else if >=1.21.4 {
    /*@Unique
    private static final String SUBMIT = "render(Lnet/minecraft/core/component/DataComponentMap;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IIZ)V";
    *///?} else {
    /*@Unique
    private static final String SUBMIT = "renderByItem";
    *///?}
    //? if >=1.21.4 {
    @Shadow @Final private ShieldModel model;
    //?} else
    /*@Shadow private ShieldModel shieldModel;*/

    @Inject(method = SUBMIT, at = @At("HEAD"), cancellable = true)
    private void paintedvoid$paintedShield(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack, @Local(argsOnly = true) SubmitNodeCollector collector,
                                           @Local(argsOnly = true, ordinal = 0) int light, @Local(argsOnly = true, ordinal = 1) int overlay
                                           //? if >=1.21.4 {
                                           , @Local(argsOnly = true) boolean glint
                                           //?} else
                                           /*, @Local(argsOnly = true) ItemStack stack*/
                                           /*? if >=1.21.9 {*/, @Local(argsOnly = true, ordinal = 2) int outline/*?}*/) {
        //? if <1.21.4
        /*if (!stack.is(Items.SHIELD)) return;*/
        Identifier tex = ShapeTextures.full(PaintKeys.SHIELD);
        if (tex == null && !ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS)) return;
        ci.cancel();
        //? if <1.21.9
        /*int outline = 0;*/
        //? if <26.1 {
        /*// later versions did this before
        poseStack.pushPose();
        poseStack.scale(1, -1, -1);
        *///?}
        //? if >=1.21.9 {
        PosedModel shield = new PosedModel(model, Unit.INSTANCE, poseStack);
        //?} else if >=1.21.4 {
        /*PosedModel shield = new PosedModel(model.root(), poseStack);
        *///?} else {
        /*boolean glint = stack.hasFoil();
        PosedModel shield = new PosedModel(shieldModel.handle(), poseStack).with(new PosedModel(shieldModel.plate(), poseStack)).standStill();
        *///?}
        new Drawing(collector).model(shield, tex == null ? LookTypes.shield() : Drawing.painted(tex), light, overlay, -1, outline);
        if (tex != null && glint) {
            // drawn separately, like on shields with banner patterns
            //? if >=26.3 {
            collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.patternedShieldGlint(), light, overlay, -1, sprites.get(SpecialModels.SHIELD), 0);
            //?} else if >=26.1 {
            /*collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityGlint(), light, overlay, -1, sprites.get(SpecialModels.SHIELD), 0, null);
            *///?} else if >=1.21.9 {
            /*collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityGlint(), light, overlay, -1, materials.get(SpecialModels.SHIELD), 0, null);
            *///?} else if >=1.21.4 {
            /*model.renderToBuffer(poseStack, SpecialModels.SHIELD.sprite().wrap(collector.getBuffer(RenderTypes.entityGlint())), light, overlay);
            *///?} else {
            /*var into = SpecialModels.SHIELD.sprite().wrap(collector.getBuffer(RenderTypes.entityGlint()));
            shieldModel.handle().render(poseStack, into, light, overlay);
            shieldModel.plate().render(poseStack, into, light, overlay);
            *///?}
        }
        //? if <26.1
        /*poseStack.popPose();*/
    }
}
