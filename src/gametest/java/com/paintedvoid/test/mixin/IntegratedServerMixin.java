package com.paintedvoid.test.mixin;

//? if <26.2 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
*///?}
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
//? if <26.2
/*import org.spongepowered.asm.mixin.injection.At;*/

/** When a world closes, the game waits for its server. In the test tools before 26.2, the server can wait for the game at the same time, forever. The newer ones have this too. */
@Mixin(IntegratedServer.class)
public class IntegratedServerMixin {
    //? if <26.2 {
    /*@WrapOperation(method = "halt", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/server/IntegratedServer;executeBlocking(Ljava/lang/Runnable;)V"))
    private void paintedvoid$dontWait(IntegratedServer server, Runnable task, Operation<Void> original) {
        if (server.isSameThread()) original.call(server, task);
        else if (!server.isStopped()) server.execute(task);
    }
    *///?}
}
