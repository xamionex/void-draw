package com.paintedvoid.client.mixin;

//? if >=26.2 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.paintedvoid.client.compat.LookUniforms;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?} else
/*import net.minecraft.client.Minecraft;*/
import org.spongepowered.asm.mixin.Mixin;

/** Hands the looks to the shaders. Before 26.2, GlStateManagerMixin does that. */
//? if >=26.2 {
@Mixin(RenderSystem.class)
//?} else
/*@Mixin(Minecraft.class)*/
public class RenderSystemMixin {
    //? if >=26.2 {
    @Inject(method = "bindDefaultUniforms", at = @At("TAIL"))
    private static void paintedvoid$bindLooks(RenderPass pass, CallbackInfo ci) {
        LookUniforms.bind(pass);
    }
    //?}
}
