package com.paintedvoid.client.mixin;

//? if <1.21.9
/*import com.mojang.blaze3d.vertex.VertexConsumer;*/
import net.minecraft.client.renderer.SpriteCoordinateExpander;
//? if <1.21.9
/*import net.minecraft.client.renderer.texture.TextureAtlasSprite;*/
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21.9
/*import org.spongepowered.asm.mixin.gen.Accessor;*/

/** Only needed before 1.21.9, see ModelBuffers. */
@Mixin(SpriteCoordinateExpander.class)
public interface SpriteCoordinateExpanderAccessor {
    //? if <1.21.9 {
    /*@Accessor("delegate")
    VertexConsumer paintedvoid$getDelegate();

    @Accessor("sprite")
    TextureAtlasSprite paintedvoid$getSprite();
    *///?}
}
