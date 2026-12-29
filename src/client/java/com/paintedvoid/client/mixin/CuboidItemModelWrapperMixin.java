package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.PaintedItems;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Items: drawn with the look of unpainted ones, or with their painting. */
@Mixin(CuboidItemModelWrapper.class)
public class CuboidItemModelWrapperMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setQuads(Lnet/minecraft/client/resources/model/geometry/ItemQuads;)V"))
    private ItemQuads paintedvoid$paintQuads(ItemQuads quads, @Local(argsOnly = true) ItemStack stack) {
        return PaintedItems.quadsFor(stack.getItem(), quads);
    }
}
