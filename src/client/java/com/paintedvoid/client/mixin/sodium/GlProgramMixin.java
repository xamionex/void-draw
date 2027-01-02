package com.paintedvoid.client.mixin.sodium;

//? if <26.2 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.paintedvoid.client.compat.GlLooks;
import org.spongepowered.asm.mixin.injection.At;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Does for Sodium what GlStateManagerMixin does for Minecraft itself. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.gl.shader.GlProgram$Builder"/*? if <1.21.2 {*//*, "me.jellysquid.mods.sodium.client.gl.shader.GlProgram$Builder"*//*?}*/})
public class GlProgramMixin {
    //? if <26.2 {
    /*@WrapOperation(method = "link", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL20C;glLinkProgram(I)V"))
    private void paintedvoid$connect(int program, Operation<Void> original) {
        original.call(program);
        GlLooks.connect(program);
    }
    *///?}
}
