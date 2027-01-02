package com.paintedvoid.test.mixin;

//? if >=26.1 <26.2 {
/*import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.DeltaTracker;
*///?}
//? if <1.21.2
/*import net.minecraft.client.Minecraft;*/
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.1 <26.2 {
/*import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
*///?}
//? if <1.21.2 || >=26.1 <26.2 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** The test tools draw a frame for every screenshot, and forget something in some versions. */
@Mixin(GameRenderer.class)
public abstract class ScreenshotMixin {
    //? if <1.21.2 {
    /*/^* Where the game has to draw it, or all blocks would be missing. ^/
    @Inject(method = "render", at = @At("HEAD"))
    private void paintedvoid$drawIntoPicture(CallbackInfo ci) { Minecraft.getInstance().getMainRenderTarget().bindWrite(true); }
    *///?}

    //? if >=26.1 <26.2 {
    /*@Unique private boolean paintedvoid$updated;

    @Shadow public abstract void update(DeltaTracker time, boolean inLevel);

    @Inject(method = "update", at = @At("TAIL"))
    private void paintedvoid$updated(CallbackInfo ci) { paintedvoid$updated = true; }

    /^* The first step of a frame, which Sodium relies on. ^/
    @Inject(method = "extract", at = @At("HEAD"))
    private void paintedvoid$updateFirst(CallbackInfo ci, @Local(argsOnly = true) DeltaTracker time, @Local(argsOnly = true) boolean inLevel) {
        if (!paintedvoid$updated) update(time, inLevel);
        paintedvoid$updated = false;
    }
    *///?}
}
