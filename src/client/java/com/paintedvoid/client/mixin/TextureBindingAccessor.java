package com.paintedvoid.client.mixin;

//? if <1.21.11
/*import net.minecraft.client.renderer.RenderStateShard;*/
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.11 {
import org.spongepowered.asm.mixin.gen.Accessor;
//?} else
/*import org.spongepowered.asm.mixin.gen.Invoker;*/

//? if <1.21.11
/*import java.util.Optional;*/

//? if >=1.21.11 {
@Mixin(targets = "net.minecraft.client.renderer.rendertype.RenderSetup$TextureBinding")
//?} else
/*@Mixin(RenderStateShard.EmptyTextureStateShard.class)*/
public interface TextureBindingAccessor {
    //? if >=1.21.11 {
    @Accessor("location")
    Identifier paintedvoid$location();
    //?} else {
    /*@Invoker("cutoutTexture")
    Optional<Identifier> paintedvoid$location();
    *///?}
}
