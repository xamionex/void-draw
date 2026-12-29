package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.ModelShape;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The items of chests, heads and so on are drawn by the same models as the blocks. */
@Mixin(SpecialModelWrapper.class)
public class SpecialModelWrapperMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setupSpecialModel(Lnet/minecraft/client/renderer/special/SpecialModelRenderer;Ljava/lang/Object;)V"))
    private SpecialModelRenderer<?> paintedvoid$paint(SpecialModelRenderer<?> renderer, @Local(argsOnly = true) ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && ModelShape.isSpecial(item.getBlock()) ? new ModelPaint.Painted<>(item.getBlock(), renderer, Look.Kind.ITEM) : renderer;
    }
}
