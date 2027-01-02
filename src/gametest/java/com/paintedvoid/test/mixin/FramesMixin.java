package com.paintedvoid.test.mixin;

import com.paintedvoid.test.compat.Speed;
//? if >=1.21.2 {
import com.mojang.blaze3d.platform.FramerateLimitTracker;
//?} else
/*import net.minecraft.client.Minecraft;*/
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Menus only have 60 frames per second, and a game without a player who does something even fewer, see Speed. */
//? if >=1.21.2 {
@Mixin(FramerateLimitTracker.class)
//?} else
/*@Mixin(Minecraft.class)*/
public class FramesMixin {
    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$unlimited(CallbackInfoReturnable<Integer> cir) {
        if (Speed.fast) cir.setReturnValue(260);
    }
}
