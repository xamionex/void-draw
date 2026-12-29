package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.LookUniforms;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GlobalSettingsUniform.class)
public class GlobalSettingsUniformMixin {
    @Inject(method = "update", at = @At("TAIL"))
    private void paintedvoid$updateLooks(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) int width, @Local(argsOnly = true, ordinal = 1) int height, @Local(argsOnly = true) Vec3 camera) {
        LookUniforms.update(width, height, camera);
    }
}
