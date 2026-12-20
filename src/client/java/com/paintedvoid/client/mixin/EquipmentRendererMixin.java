package com.paintedvoid.client.mixin;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.ShapeTextures;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Worn armour is invisible until someone paints it, then it's drawn with the painting. */
@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    /** Set at the start of each render call (render thread only): is this painted body armour? */
    private boolean paintedvoid$painted;

    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/util/Identifier;)V";

    private static Identifier paintedvoid$key(EquipmentModel.LayerType type, RegistryKey<EquipmentAsset> asset) {
        if (type != EquipmentModel.LayerType.HUMANOID && type != EquipmentModel.LayerType.HUMANOID_LEGGINGS) return null;
        return PaintKeys.armor(asset);
    }

    @Inject(method = RENDER, at = @At("HEAD"), cancellable = true)
    private void paintedvoid$hide(EquipmentModel.LayerType type, RegistryKey<EquipmentAsset> asset, Model model, ItemStack stack,
                                  MatrixStack matrices, VertexConsumerProvider consumers, int light, @Nullable Identifier texture,
                                  CallbackInfo ci) {
        Identifier key = paintedvoid$key(type, asset);
        paintedvoid$painted = key != null;
        if (key != null && ClientPaints.get(key) == null) ci.cancel();
    }

    @Redirect(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/RenderLayer;getArmorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer paintedvoid$texture(Identifier tex, EquipmentModel.LayerType type, RegistryKey<EquipmentAsset> asset, Model model,
                                            ItemStack stack, MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                            @Nullable Identifier texture) {
        Identifier key = paintedvoid$key(type, asset);
        Identifier painted = key == null ? null : ShapeTextures.armor(key, type == EquipmentModel.LayerType.HUMANOID_LEGGINGS);
        return RenderLayer.getArmorCutoutNoCull(painted == null ? tex : painted);
    }

    /** Painted armour shows the painted colours, not tinted by leather dye. */
    @ModifyArg(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"),
            index = 4)
    private int paintedvoid$noTint(int color) {
        return paintedvoid$painted ? -1 : color;
    }
}
