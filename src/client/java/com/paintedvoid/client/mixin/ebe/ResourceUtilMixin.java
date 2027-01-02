package com.paintedvoid.client.mixin.ebe;

//? if <1.21.5 {
/*import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.Identifier;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
//? if <1.21.5 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** Enhanced Block Entities also replaces the items of chests, shulker boxes and beds. They look the same without that, and only the game's own ones can show a painting. */
@Pseudo
@Mixin(targets = "foundationgames.enhancedblockentities.util.ResourceUtil")
public class ResourceUtilMixin {
    //? if <1.21.5 {
    /*@Inject(method = /^? if >=1.21.4 {^/{"addChestItemDefinition", "addBedItemDefinition"}/^?} else {^//^¹"addChestItemModel"¹^//^?}^/, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void paintedvoid$keepItems(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "addParentModel", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void paintedvoid$keepItemModels(CallbackInfo ci, @Local(argsOnly = true) Identifier model) { if (model.getPath().startsWith("item/")) ci.cancel(); }
    *///?}
}
