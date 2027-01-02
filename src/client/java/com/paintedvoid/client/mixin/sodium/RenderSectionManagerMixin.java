package com.paintedvoid.client.mixin.sodium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.paintedvoid.client.ClientPaints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager"/*? if <1.21.2 {*//*, "me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager"*//*?}*/})
public class RenderSectionManagerMixin {
    /** Sodium ignores updates of chunks that it's just building for the first time. A painting that arrives in that moment would never show there. */
    @ModifyExpressionValue(method = "scheduleRebuild", at = @At(value = "INVOKE", target = "isBuilt()Z"))
    private boolean paintedvoid$updateUnfinishedChunks(boolean built) {
        return built || ClientPaints.isUpdatingChunks();
    }
}
