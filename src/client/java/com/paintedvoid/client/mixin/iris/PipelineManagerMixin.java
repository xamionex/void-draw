package com.paintedvoid.client.mixin.iris;

//? if <1.21.9 {
/*import com.mojang.blaze3d.opengl.GlStateManager;
import org.lwjgl.opengl.GL33C;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.PipelineManager")
public class PipelineManagerMixin {
    //? if <1.21.9 {
    /*/^*
     * When a world closes, Iris takes away the textures without telling the game. The game then thinks that they are still there, and the next world can be completely black.
     * Iris fixed that for 1.21.9 and later. If they are already gone in the way of the game, there's nothing left for Iris to do.
     ^/
    @Inject(method = "resetTextureState", at = @At("HEAD"))
    private void paintedvoid$tellTheGame(CallbackInfo ci) {
        for (int i = 0; i < 16; i++) {
            GlStateManager._activeTexture(GL33C.GL_TEXTURE0 + i);
            GlStateManager._bindTexture(0);
        }

        GlStateManager._activeTexture(GL33C.GL_TEXTURE0);
    }
    *///?}
}
