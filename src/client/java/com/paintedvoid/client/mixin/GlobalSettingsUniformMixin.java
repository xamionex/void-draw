package com.paintedvoid.client.mixin;

//? if >=26.1
import com.llamalad7.mixinextras.sugar.Local;
//? if <26.1
/*import com.paintedvoid.client.LookData;*/
import com.paintedvoid.client.compat.LookUniforms;
//? if <26.1 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
*///?}
//? if >=26.1 {
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.world.phys.Vec3;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Updates the looks at the start of every frame. Before 26.1, LevelRendererMixin does that in the world. */
//? if >=26.1 {
@Mixin(GlobalSettingsUniform.class)
//?} else
/*@Mixin(GameRenderer.class)*/
public class GlobalSettingsUniformMixin {
    //? if >=26.1 {
    @Inject(method = "update", at = @At("TAIL"))
    private void paintedvoid$updateLooks(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) int width, @Local(argsOnly = true, ordinal = 1) int height, @Local(argsOnly = true) Vec3 camera) {
        LookUniforms.update(width, height, camera);
    }
    //?} else {
    /*@Inject(method = "render", at = @At("HEAD"))
    private void paintedvoid$updateLooks(CallbackInfo ci) {
        var client = Minecraft.getInstance();
        if (client.level == null) LookUniforms.update(LookData.View.menu(client.getWindow().getWidth(), client.getWindow().getHeight()));
    }
    *///?}
}
