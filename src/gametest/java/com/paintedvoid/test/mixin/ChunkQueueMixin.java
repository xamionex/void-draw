package com.paintedvoid.test.mixin;

//? if >=1.21.6 <1.21.9 {
/*import net.minecraft.client.renderer.chunk.CompileTaskDynamicQueue;
*///?} else
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.6 <1.21.9 {
/*import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
*///?}

/** Minecraft 1.21.6 to 1.21.8 still counts chunks whose update was cancelled, so waiting for the last one would never end. */
//? if >=1.21.6 <1.21.9 {
/*@Mixin(CompileTaskDynamicQueue.class)
*///?} else
@Mixin(LevelRenderer.class)
public class ChunkQueueMixin {
    //? if >=1.21.6 <1.21.9 {
    /*@Shadow @Final private List<?> tasks;

    @Inject(method = "size", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$onlyReal(CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(tasks.size()); }
    *///?}
}
