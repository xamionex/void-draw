package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.PaintFlag;
import com.paintedvoid.client.PersonalOptions;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game keeps finished item icons, so it has to know when an item looks different because of a painting. */
@Mixin(ItemModelResolver.class)
public class ItemModelResolverMixin {
    @Inject(method = "appendItemLayers", at = @At("HEAD"))
    private void paintedvoid$identify(CallbackInfo ci, @Local(argsOnly = true) ItemStackRenderState output, @Local(argsOnly = true) ItemStack stack) {
        if (PaintFlag.painted(stack.getItem())) output.appendModelIdentityElement(ClientPaints.get(ClientPaints.keyOf(stack.getItem())));
        else if (PaintFlag.visible(stack.getItem())) output.appendModelIdentityElement(true);
        else {
            output.appendModelIdentityElement(PersonalOptions.itemIdentity());
            if (PersonalOptions.look(Look.Kind.ITEM).isAnimated()) output.setAnimated();
        }
    }
}
