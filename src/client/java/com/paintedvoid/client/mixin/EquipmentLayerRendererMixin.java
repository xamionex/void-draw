package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
//? if <1.21.2
/*import com.mojang.blaze3d.vertex.PoseStack;*/
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.ClientOptions;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.compat.LookTypes;
import com.paintedvoid.client.ShapeTextures;
//? if >=1.21.4
import com.paintedvoid.compat.Compat;
//? if <1.21.2 {
/*import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
*///?} else
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
//? if >=1.21.2
import net.minecraft.client.renderer.rendertype.RenderType;
//? if >=1.21.4
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
//? if >=1.21.4
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.4 {
import net.minecraft.world.item.equipment.EquipmentAsset;
//?} else if >=1.21.2
/*import net.minecraft.world.item.equipment.EquipmentModel;*/
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Worn armour has the look of unpainted items until someone paints it, then it's drawn with the painting. */
//? if >=1.21.2 {
@Mixin(EquipmentLayerRenderer.class)
//?} else
/*@Mixin(HumanoidArmorLayer.class)*/
public class EquipmentLayerRendererMixin {
    //? if >=1.21.2 {
    @Unique
    private static final String RENDER = "renderLayers("
            //? if >=1.21.4 {
            + "Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;"
            //?} else
            /*+ "Lnet/minecraft/world/item/equipment/EquipmentModel$LayerType;Lnet/minecraft/resources/Identifier;Lnet/minecraft/client/model/Model;"*/
            //? if >=1.21.9
            + "Ljava/lang/Object;"
            + "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;"
            //? if >=26.4 {
            + "II)I";
            //?} else if >=1.21.9 {
            /*+ "II)V";
            *///?} else
            /*+ ")V";*/

    /** The key of the armour, or null if this is something else (saddles, elytra, wolf armour...). */
    @Unique
    private static Identifier paintedvoid$key(EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset, ItemStack stack) {
        return switch (type) {
            case HUMANOID, HUMANOID_LEGGINGS/*? if >=26.1 {*/, HUMANOID_BABY/*?}*/ -> ClientPaints.armorKey(PaintKeys.armor(/*? if >=1.21.4 {*/Compat.id(asset)/*?} else {*//*asset*//*?}*/), stack);
            default -> null;
        };
    }

    @Unique
    private static boolean paintedvoid$isPainted(EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset, ItemStack stack) {
        Identifier key = paintedvoid$key(type, asset, stack);
        return key != null && ClientPaints.get(key) != null;
    }

    @Unique
    private static boolean paintedvoid$hasLook(EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset, ItemStack stack) {
        return paintedvoid$key(type, asset, stack) != null && !paintedvoid$isPainted(type, asset, stack) && ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS);
    }

    @WrapOperation(method = RENDER, at = {
            //? if >=26.3
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCullGlint(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCull(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;")})
    private RenderType paintedvoid$paint(Identifier texture, Operation<RenderType> original, @Local(argsOnly = true) EquipmentClientInfo.LayerType type,
                                         @Local(argsOnly = true, ordinal = 0) ResourceKey<EquipmentAsset> asset, @Local(argsOnly = true) ItemStack stack) {
        if (paintedvoid$hasLook(type, asset, stack)) return LookTypes.worn(texture);
        if (!paintedvoid$isPainted(type, asset, stack)) return original.call(texture);
        Identifier key = paintedvoid$key(type, asset, stack);
        //? if >=26.1
        if (type == EquipmentClientInfo.LayerType.HUMANOID_BABY) return original.call(ShapeTextures.babyArmor(key));
        return original.call(ShapeTextures.armor(key, type == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS));
    }

    /** Nothing gives away what it is. */
    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
    private Object paintedvoid$noTrim(Object trim, @Local(argsOnly = true) EquipmentClientInfo.LayerType type,
                                      @Local(argsOnly = true, ordinal = 0) ResourceKey<EquipmentAsset> asset, @Local(argsOnly = true) ItemStack stack) {
        return paintedvoid$hasLook(type, asset, stack) ? null : trim;
    }

    //? if <26.3 {
    /*/^* The glint is drawn on its own here, and would show that it's enchanted. ^/
    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    private boolean paintedvoid$noGlint(boolean foil, @Local(argsOnly = true) EquipmentClientInfo.LayerType type,
                                        @Local(argsOnly = true, ordinal = 0) ResourceKey<EquipmentAsset> asset, @Local(argsOnly = true) ItemStack stack) {
        return foil && !paintedvoid$hasLook(type, asset, stack);
    }
    *///?}

    /** Painted armour shows the painted colours, not tinted by leather dye. */
    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/EquipmentLayerRenderer;getColorForLayer(Lnet/minecraft/client/resources/model/EquipmentClientInfo$Layer;I)I"))
    private int paintedvoid$noTint(int color, @Local(argsOnly = true) EquipmentClientInfo.LayerType type,
                                   @Local(argsOnly = true, ordinal = 0) ResourceKey<EquipmentAsset> asset, @Local(argsOnly = true) ItemStack stack) {
        return paintedvoid$isPainted(type, asset, stack) ? -1 : color;
    }
    //?} else {
    /*/^* The key of the armour, or null if this is something else. ^/
    @Unique
    private static Identifier paintedvoid$key(ItemStack stack) {
        Identifier piece = PaintKeys.armorOf(stack);
        return piece == null ? null : ClientPaints.armorKey(PaintKeys.armorSet(piece), stack);
    }

    @Unique
    private static boolean paintedvoid$hasLook(ItemStack stack) {
        Identifier key = paintedvoid$key(stack);
        return key != null && ClientPaints.get(key) == null && ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS);
    }

    /^* Painted armour shows the painted colours, not tinted by leather dye. ^/
    @WrapOperation(method = "renderArmorPiece", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/HumanoidModel;ILnet/minecraft/resources/Identifier;)V"))
    private void paintedvoid$paint(HumanoidArmorLayer<?, ?, ?> layer, PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> model, int tint, Identifier texture, Operation<Void> original,
                                   @Local ItemStack stack, @Local(argsOnly = true) EquipmentSlot slot) {
        Identifier key = paintedvoid$key(stack);
        if (paintedvoid$hasLook(stack)) model.renderToBuffer(pose, buffers.getBuffer(LookTypes.worn(texture)), light, OverlayTexture.NO_OVERLAY);
        else if (key != null && ClientPaints.get(key) != null) original.call(layer, pose, buffers, light, model, -1, ShapeTextures.armor(key, slot == EquipmentSlot.LEGS));
        else original.call(layer, pose, buffers, light, model, tint, texture);
    }

    /^* Nothing gives away what it is. ^/
    @ModifyExpressionValue(method = "renderArmorPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
    private Object paintedvoid$noTrim(Object trim, @Local ItemStack stack) { return paintedvoid$hasLook(stack) ? null : trim; }

    /^* The glint is drawn on its own here, and would show that it's enchanted. ^/
    @ModifyExpressionValue(method = "renderArmorPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    private boolean paintedvoid$noGlint(boolean foil, @Local ItemStack stack) { return foil && !paintedvoid$hasLook(stack); }
    *///?}
}
