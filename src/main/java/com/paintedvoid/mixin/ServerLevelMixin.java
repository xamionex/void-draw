package com.paintedvoid.mixin;

import com.paintedvoid.PaintedVoid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mobs hold still while they're painted. Turning off their AI wouldn't be enough, creepers would still explode, and it would be saved with the world. */
@Mixin(ServerLevel.class)
public class ServerLevelMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$holdStill(Entity entity, CallbackInfo ci) {
        if (!(entity instanceof Player) && PaintedVoid.isPosing(entity)) ci.cancel();
    }
}
