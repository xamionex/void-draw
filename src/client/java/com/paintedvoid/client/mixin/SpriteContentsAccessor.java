package com.paintedvoid.client.mixin;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {
    @Accessor("image")
    NativeImage paintedvoid$getImage();

    @Accessor("mipmapLevelsImages")
    NativeImage[] paintedvoid$getMipmaps();

    @Accessor("mipmapLevelsImages")
    void paintedvoid$setMipmaps(NativeImage[] images);
}
