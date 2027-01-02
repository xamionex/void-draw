package com.paintedvoid.client.mixin;

//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else
/*import net.minecraft.client.renderer.RenderType;*/
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Before 1.21.11, only some types have this. */
//? if >=1.21.11 {
@Mixin(RenderType.class)
//?} else
/*@Mixin(RenderType.CompositeRenderType.class)*/
public interface RenderTypeAccessor {
    //? if >=1.21.11 {
    @Accessor("state")
    RenderSetup paintedvoid$state();
    //?} else {
    /*@Accessor("state")
    RenderType.CompositeState paintedvoid$state();
    *///?}
}
