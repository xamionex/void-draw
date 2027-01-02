package com.paintedvoid.client.mixin.sodium;

//? if <26.2 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.compat.SodiumLook;
import net.minecraft.resources.Identifier;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** What ShaderChunkRendererMixin asks for is the shader of Sodium with a change. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader"/*? if <1.21.2 {*//*, "me.jellysquid.mods.sodium.client.gl.shader.ShaderLoader"*//*?}*/})
public class ShaderLoaderMixin {
    //? if <26.2 {
    /*@WrapMethod(method = "getShaderSource")
    private static String paintedvoid$look(Identifier shader, Operation<String> original) {
        return shader.getNamespace().equals(PaintedVoid.MOD_ID) && shader.getPath().endsWith(".fsh") ? SodiumLook.change(original.call(Identifier.fromNamespaceAndPath("sodium", shader.getPath()))) : original.call(shader);
    }
    *///?}
}
