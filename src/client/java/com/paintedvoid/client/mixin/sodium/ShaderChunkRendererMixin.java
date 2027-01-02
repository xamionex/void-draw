package com.paintedvoid.client.mixin.sodium;

//? if <26.2 {
/*import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.compat.SodiumLook;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Sodium makes a shader for each layer here. The one of the "solid" layer gets the look of clear blocks (see SodiumLook). From 26.2 on, SodiumTerrainPipelinesMixin does this. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer"/*? if <1.21.2 {*//*, "me.jellysquid.mods.sodium.client.render.chunk.ShaderChunkRenderer"*//*?}*/})
public class ShaderChunkRendererMixin {
    //? if <26.2 {
    /*@Inject(method = "createShader", at = @At("HEAD"))
    private void paintedvoid$rememberLayer(String path, @Coerce Object options, CallbackInfoReturnable<?> info, @Share("clear") LocalBooleanRef clear) { clear.set(SodiumLook.isClearLayer(options)); }

    /^* The second one is for the pixels. ShaderLoaderMixin knows what this name means. ^/
    @ModifyArg(method = "createShader", at = @At(value = "INVOKE", target = "loadShader", ordinal = 1), index = 1)
    private Identifier paintedvoid$look(Identifier shader, @Share("clear") LocalBooleanRef clear) {
        return clear.get() ? Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, shader.getPath()) : shader;
    }
    *///?}
}
