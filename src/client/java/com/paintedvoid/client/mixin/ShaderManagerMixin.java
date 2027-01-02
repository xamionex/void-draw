package com.paintedvoid.client.mixin;

//? if >=26.2 <26.3 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.paintedvoid.PaintedVoid;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.injection.At;
*///?} else
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** The shader for Sodium includes files of Sodium. In 26.2, the game can't load any resources if a file like that is missing. */
//? if >=26.2 <26.3 {
/*@Mixin(ShaderManager.class)
*///?} else
@Mixin(Minecraft.class)
public abstract class ShaderManagerMixin {
    //? if >=26.2 <26.3 {
    /*@ModifyReturnValue(method = "isShader", at = @At("RETURN"))
    private static boolean paintedvoid$withoutSodium(boolean shader, Identifier file) {
        return shader && !(file.getNamespace().equals(PaintedVoid.MOD_ID) && file.getPath().endsWith("look_sodium.fsh") && !FabricLoader.getInstance().isModLoaded("sodium"));
    }
    *///?}
}
