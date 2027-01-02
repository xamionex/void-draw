package com.paintedvoid.client.mixin;

//? if <26.3 {
/*import com.mojang.blaze3d.opengl.GlStateManager;
import com.paintedvoid.client.compat.GlLooks;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?} else
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** Hands the looks to every shader that wants them. From 26.2 on, RenderSystemMixin does that, and this is only for shader packs. */
//? if <26.3 {
/*@Mixin(GlStateManager.class)
*///?} else
@Mixin(Minecraft.class)
public class GlStateManagerMixin {
    //? if <26.3 {
    /*@Inject(method = "glLinkProgram", at = @At("TAIL"), remap = false)
    private static void paintedvoid$connect(int program, CallbackInfo ci) { GlLooks.connect(program); }
    *///?}
}
