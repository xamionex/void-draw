package com.paintedvoid.client.mixin;

import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.PaintedItems;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.SpriteLoader;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteAtlasTexture.class)
public class SpriteAtlasTextureMixin {
    @Shadow @Final private Identifier id;

    @Inject(method = "upload", at = @At("RETURN"))
    private void paintedvoid$afterUpload(SpriteLoader.StitchResult result, CallbackInfo ci) {
        if (id.equals(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE)) {
            ClientPaints.atlasMipLevel = result.mipLevel();
            PaintedItems.clearCache();
        }
    }
}
