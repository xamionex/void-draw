package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.PaintedItems;
//? if <1.21.5 {
/*import com.paintedvoid.client.compat.PaintedItemModel;
import net.minecraft.client.resources.model.BakedModel;
*///?}
//? if <26.1 {
/*import com.paintedvoid.client.compat.ItemLooks;
//? if >=1.21.4 {
import net.minecraft.client.renderer.item.BlockModelWrapper;
//?} else
/^import net.minecraft.client.renderer.entity.ItemRenderer;^/
import net.minecraft.client.renderer.rendertype.RenderType;
*///?} else
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
//? if >=1.21.5 <26.3
/*import net.minecraft.client.resources.model.geometry.BakedQuad;*/
//? if >=26.3
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
//? if <26.3
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;*/
//? if <1.21.4
/*import org.spongepowered.asm.mixin.Unique;*/

//? if >=1.21.5 <26.3 {
/*import java.util.Collection;
import java.util.List;
import java.util.function.Function;
*///?}

/** Items: drawn with the look of unpainted ones, or with their painting. */
//? if >=26.1 {
@Mixin(CuboidItemModelWrapper.class)
//?} else if >=1.21.4 {
/*@Mixin(BlockModelWrapper.class)
*///?} else
/*@Mixin(ItemRenderer.class)*/
public class CuboidItemModelWrapperMixin {
    //? if >=26.3 {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setQuads(Lnet/minecraft/client/resources/model/geometry/ItemQuads;)V"))
    private ItemQuads paintedvoid$paintQuads(ItemQuads quads, @Local(argsOnly = true) ItemStack stack) {
        return PaintedItems.quadsFor(stack.getItem(), quads, ItemQuads::all, ItemQuads::split);
    }
    //?} else if >=1.21.5 {
    /*@SuppressWarnings("unchecked")
    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
    private Collection<?> paintedvoid$paintQuads(Collection<?> quads, @Local(argsOnly = true) ItemStack stack) {
        return PaintedItems.quadsFor(stack.getItem(), (List<BakedQuad>) quads, Function.identity(), Function.identity());
    }
    *///?} else if >=1.21.4 {
    /*@ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setupBlockModel(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/client/renderer/RenderType;)V"))
    private BakedModel paintedvoid$paintModel(BakedModel model, @Local(argsOnly = true) ItemStack stack) { return PaintedItemModel.of(stack.getItem(), model); }

    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setupBlockModel(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/client/renderer/RenderType;)V"))
    private RenderType paintedvoid$look(RenderType type, @Local(argsOnly = true) ItemStack stack) { return ItemLooks.type(stack.getItem(), type); }
    *///?} else {
    /*@Unique
    private static final String RENDER = /^? if >=1.21.2 {^/"renderItem"/^?} else {^//^¹"render"¹^//^?}^/;

    @ModifyArg(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V"))
    private BakedModel paintedvoid$paintModel(BakedModel model, @Local(argsOnly = true) ItemStack stack) { return PaintedItemModel.of(stack.getItem(), model); }

    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE",
            //? if >=1.21.2 {
            target = "Lnet/minecraft/client/renderer/ItemBlockRenderTypes;getRenderType(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/renderer/RenderType;"))
            //?} else
            /^target = "Lnet/minecraft/client/renderer/ItemBlockRenderTypes;getRenderType(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/client/renderer/RenderType;"))^/
    private RenderType paintedvoid$look(RenderType type, @Local(argsOnly = true) ItemStack stack) { return ItemLooks.type(stack.getItem(), type); }
    *///?}

    //? if >=1.21.5 <26.1 {
    /*/^* The sides don't say how they're drawn. ^/
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setRenderType(Lnet/minecraft/client/renderer/rendertype/RenderType;)V"))
    private RenderType paintedvoid$look(RenderType type, @Local(argsOnly = true) ItemStack stack) { return ItemLooks.type(stack.getItem(), type); }
    *///?}

    //? if <26.3 {
    /*/^* Unpainted items have no enchantment glint, which would show the shape of invisible ones. From 26.3 on, the look itself leaves it out (see BakedQuads). ^/
    //? if >=1.21.4 {
    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    //?} else
    /^@ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))^/
    private boolean paintedvoid$glint(boolean glint, @Local(argsOnly = true) ItemStack stack) { return glint && !PaintedItems.isUnpainted(stack.getItem()); }
    *///?}
}
