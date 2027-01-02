package com.paintedvoid.client.mixin;

import net.minecraft.client.main.Main;
import org.spongepowered.asm.mixin.Mixin;
//? if <26.3 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.GraphicsEnvironment;
import java.util.Locale;
*///?}

/**
 * The game tells Java that there are no windows, which is only needed on macOS. Java remembers that once anything asks, even for a color, and then has no clipboard (see SystemClipboard).
 * So this asks before the game does that. From 26.3 on, the game has a clipboard for pictures.
 */
@Mixin(Main.class)
public class MainMixin {
    //? if <26.3 {
    /*@Inject(method = "<clinit>", at = @At("HEAD"))
    private static void paintedvoid$findWindows(CallbackInfo ci) {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac")) GraphicsEnvironment.isHeadless();
    }
    *///?}
}
