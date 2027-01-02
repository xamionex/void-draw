package com.paintedvoid.client.mixin;

import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21.5
/*import org.spongepowered.asm.mixin.gen.Accessor;*/

/** From 1.21.5 on, the texture itself knows this. */
@Mixin(TextureAtlas.class)
public interface TextureAtlasAccessor {
    //? if <1.21.5 {
    /*@Accessor("mipLevel")
    int paintedvoid$getMipLevel();
    *///?}
}
