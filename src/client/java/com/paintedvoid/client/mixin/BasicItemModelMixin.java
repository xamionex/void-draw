package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintedItems;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.model.BasicItemModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collection;
import java.util.List;

/** Items: invisible until painted, then drawn with the painting. */
@Mixin(BasicItemModel.class)
public class BasicItemModelMixin {
    @SuppressWarnings("unchecked")
    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
    private boolean paintedvoid$paintQuads(List<BakedQuad> target, Collection<? extends BakedQuad> quads,
                                           ItemRenderState state, ItemStack stack, ItemModelManager resolver,
                                           ItemDisplayContext ctx, ClientWorld world, LivingEntity user, int seed) {
        List<BakedQuad> painted = PaintedItems.quadsFor(stack.getItem(), (List<BakedQuad>) quads);
        return painted != null && target.addAll(painted);
    }
}
