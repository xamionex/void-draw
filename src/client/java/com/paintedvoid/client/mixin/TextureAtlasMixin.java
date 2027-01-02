package com.paintedvoid.client.mixin;

import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.PaintSheet;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
public class TextureAtlasMixin {
    @Inject(method = "upload", at = @At("HEAD"))
    private void paintedvoid$beforeUpload(SpriteLoader.Preparations preparations, CallbackInfo ci) { PaintSheet.cutMipmaps(preparations); }

    @Inject(method = "upload", at = @At("RETURN"))
    private void paintedvoid$afterUpload(SpriteLoader.Preparations preparations, CallbackInfo ci) {
        TextureAtlas atlas = (TextureAtlas) (Object) this;
        if (atlas.location().equals(TextureAtlas.LOCATION_BLOCKS)) ClientPaints.onAtlasUploaded(atlas);
    }
}
