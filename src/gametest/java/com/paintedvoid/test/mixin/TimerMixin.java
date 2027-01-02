package com.paintedvoid.test.mixin;

import com.paintedvoid.test.compat.Speed;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One tick per frame, see Speed. */
@Mixin(DeltaTracker.Timer.class)
public class TimerMixin {
    @Shadow private float deltaTicks;
    @Shadow private float deltaTickResidual;
    @Shadow private long lastMs;

    @Inject(method = "advanceGameTime", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$everyFrame(long now, CallbackInfoReturnable<Integer> cir) {
        if (!Speed.fast) return;
        lastMs = now;
        deltaTicks = 1;
        deltaTickResidual = 0;
        cir.setReturnValue(1);
    }
}
