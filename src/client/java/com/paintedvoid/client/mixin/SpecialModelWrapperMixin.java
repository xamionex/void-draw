package com.paintedvoid.client.mixin;

//? if <1.21.4 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
*///?}
//? if >=1.21.4
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.Look;
//? if <1.21.4 {
/*import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.compat.Drawing;
*///?}
//? if >=1.21.4
import com.paintedvoid.client.compat.PaintedModel;
import com.paintedvoid.client.ModelShape;
//? if <1.21.4 {
/*import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
//? if >=1.21.4 {
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
//?}
import net.minecraft.world.item.BlockItem;
//? if <1.21.4
/*import net.minecraft.world.item.ItemDisplayContext;*/
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.4 {
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
//?}

/** The items of chests, heads and so on are drawn by the same models as the blocks. */
//? if >=1.21.4 {
@Mixin(SpecialModelWrapper.class)
//?} else
/*@Mixin(BlockEntityWithoutLevelRenderer.class)*/
public class SpecialModelWrapperMixin {
    //? if >=1.21.4 {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            //? if >=1.21.5 {
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setupSpecialModel(Lnet/minecraft/client/renderer/special/SpecialModelRenderer;Ljava/lang/Object;)V"))
            //?} else
            /*target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setupSpecialModel(Lnet/minecraft/client/renderer/special/SpecialModelRenderer;Ljava/lang/Object;Lnet/minecraft/client/resources/model/BakedModel;)V"))*/
    private SpecialModelRenderer<?> paintedvoid$paint(SpecialModelRenderer<?> renderer, @Local(argsOnly = true) ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && ModelShape.isSpecial(item.getBlock()) ? new PaintedModel<>(item.getBlock(), renderer, Look.Kind.ITEM) : renderer;
    }
    //?} else {
    /*/^* This also draws the blocks that entities show, like chests in minecarts. Those aren't shown in any special way. ^/
    @WrapMethod(method = "renderByItem")
    private void paintedvoid$paint(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        if (stack.getItem() instanceof BlockItem item && ModelShape.isSpecial(item.getBlock())) {
            ModelPaint.draw(item.getBlock(), new Drawing(buffers), context == ItemDisplayContext.NONE ? Look.Kind.BLOCK : Look.Kind.ITEM,
                    () -> original.call(stack, context, pose, Drawing.watched(buffers), light, overlay));
        } else original.call(stack, context, pose, buffers, light, overlay);
    }
    *///?}
}
