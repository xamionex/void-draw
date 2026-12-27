package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.ChestShape;
import com.paintedvoid.client.PaintedChestItem;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.ChestSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The items of chests are drawn by the same model as the blocks (see ChestShape). */
@Mixin(SpecialModelWrapper.class)
public class SpecialModelWrapperMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setupSpecialModel(Lnet/minecraft/client/renderer/special/SpecialModelRenderer;Ljava/lang/Object;)V"))
    private void paintedvoid$paintChest(ItemStackRenderState.LayerRenderState layer, SpecialModelRenderer<?> renderer, Object argument,
                                        Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        boolean changed = renderer instanceof ChestSpecialRenderer && stack.getItem() instanceof BlockItem item && ChestShape.isChanged(item.getBlock());
        original.call(layer, changed ? new PaintedChestItem(((BlockItem) stack.getItem()).getBlock()) : renderer, argument);
    }
}
