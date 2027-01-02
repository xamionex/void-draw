package com.paintedvoid.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {
    @Accessor("originalImage")
    NativeImage paintedvoid$getImage();

    @Accessor("byMipLevel")
    NativeImage[] paintedvoid$getMipmaps();

    @Accessor("byMipLevel")
    void paintedvoid$setMipmaps(NativeImage[] images);
}
