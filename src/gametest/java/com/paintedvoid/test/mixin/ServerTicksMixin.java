package com.paintedvoid.test.mixin;

import com.paintedvoid.test.compat.Speed;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server doesn't wait for the rest of its 50 ms, see Speed. It still needs some time for the chunks, which it loads between two ticks. */
@Mixin(MinecraftServer.class)
public class ServerTicksMixin {
    @Shadow private long nextTickTimeNanos;
    @Shadow private long delayedTasksMaxNextTickTimeNanos;

    @Inject(method = "waitUntilNextTick", at = @At("HEAD"))
    private void paintedvoid$soon(CallbackInfo ci) {
        if (Speed.fast) nextTickTimeNanos = delayedTasksMaxNextTickTimeNanos = Util.getNanos() + 5_000_000L;
    }
}
