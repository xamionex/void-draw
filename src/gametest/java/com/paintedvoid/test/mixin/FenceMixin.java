package com.paintedvoid.test.mixin;

//? if !(>=26.2 <26.3)
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.2 <26.3 {
/*import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
*///?}

/** Minecraft 26.2 waits up to 292 years for a frame. Mesa's Zink, which draws the tests on the graphics card, can't count that far and gives up at once, and then the game crashes. */
//? if >=26.2 <26.3 {
/*@Mixin(targets = "com.mojang.blaze3d.opengl.GlCommandEncoder")
*///?} else
@Mixin(LevelRenderer.class)
public class FenceMixin {
    //? if >=26.2 <26.3 {
    /*@ModifyConstant(method = "submit", constant = @Constant(longValue = Long.MAX_VALUE))
    private long paintedvoid$tenSeconds(long forever) { return 10_000_000_000L; }
    *///?}
}
