package com.paintedvoid.client.mixin;

//? if >=1.21.5 <26.3 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.opengl.GlRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.paintedvoid.client.compat.OldIrisLooks;
*///?} else
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** Iris replaces the program of everything here if there's a shader pack, and looks also need other settings then. Only a wrapper also gets what Iris returns. */
//? if >=1.21.5 <26.3 {
/*@Mixin(targets = "com.mojang.blaze3d.opengl.GlDevice")
*///?} else
@Mixin(Minecraft.class)
public class GlDeviceMixin {
    //? if >=1.21.5 <26.3 {
    /*@WrapMethod(method = "getOrCompilePipeline")
    private GlRenderPipeline paintedvoid$forShaderPacks(RenderPipeline pipeline, Operation<GlRenderPipeline> original) { return OldIrisLooks.adjust(original.call(pipeline)); }
    *///?}
}
