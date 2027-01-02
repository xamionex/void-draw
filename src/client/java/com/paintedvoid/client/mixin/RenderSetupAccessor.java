package com.paintedvoid.client.mixin;

//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderSetup;
//?} else {
/*import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >=1.21.11
import java.util.Map;

//? if >=1.21.11 {
@Mixin(RenderSetup.class)
//?} else
/*@Mixin(RenderType.CompositeState.class)*/
public interface RenderSetupAccessor {
    //? if >=1.21.11 {
    /** The values aren't public, see TextureBindingAccessor. */
    @Accessor("textures")
    Map<String, ?> paintedvoid$textures();
    //?} else {
    /*/^* See TextureBindingAccessor. ^/
    @Accessor("textureState")
    RenderStateShard.EmptyTextureStateShard paintedvoid$texture();
    *///?}
}
