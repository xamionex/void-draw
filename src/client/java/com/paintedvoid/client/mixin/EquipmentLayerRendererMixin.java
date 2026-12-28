package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.ClientOptions;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.ShapeTextures;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Worn armour is invisible until someone paints it, then it's drawn with the painting. */
@Mixin(EquipmentLayerRenderer.class)
public class EquipmentLayerRendererMixin {
    @Unique
    private static final String RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)I";

    /** The key of the armour, or null if this is something else (saddles, elytra, wolf armour...). */
    @Unique
    private static Identifier paintedvoid$key(EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset, ItemStack stack) {
        return switch (type) {
            case HUMANOID, HUMANOID_LEGGINGS, HUMANOID_BABY -> ClientPaints.armorKey(PaintKeys.armor(asset), stack);
            default -> null;
        };
    }

    @Inject(method = RENDER, at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hide(CallbackInfoReturnable<Integer> cir, @Local(argsOnly = true) EquipmentClientInfo.LayerType type,
                                  @Local(argsOnly = true) ResourceKey<EquipmentAsset> asset, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true, ordinal = 2) int order) {
        Identifier key = paintedvoid$key(type, asset, stack);
        if (key != null && ClientPaints.get(key) == null && ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS)) cir.setReturnValue(order);
    }

    @ModifyVariable(method = RENDER, at = @At("STORE"), name = "layerTexture")
    private Identifier paintedvoid$texture(Identifier tex, @Local(argsOnly = true) EquipmentClientInfo.LayerType type,
                                           @Local(argsOnly = true) ResourceKey<EquipmentAsset> asset, @Local(argsOnly = true) ItemStack stack) {
        Identifier key = paintedvoid$key(type, asset, stack);
        if (key == null || ClientPaints.get(key) == null) return tex;
        return type == EquipmentClientInfo.LayerType.HUMANOID_BABY ? ShapeTextures.babyArmor(key)
                : ShapeTextures.armor(key, type == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS);
    }

    /** Painted armour shows the painted colours, not tinted by leather dye. */
    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/EquipmentLayerRenderer;getColorForLayer(Lnet/minecraft/client/resources/model/EquipmentClientInfo$Layer;I)I"))
    private int paintedvoid$noTint(int color, @Local(argsOnly = true) EquipmentClientInfo.LayerType type,
                                   @Local(argsOnly = true) ResourceKey<EquipmentAsset> asset, @Local(argsOnly = true) ItemStack stack) {
        Identifier key = paintedvoid$key(type, asset, stack);
        return key != null && ClientPaints.get(key) != null ? -1 : color;
    }
}
