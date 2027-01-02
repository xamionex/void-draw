package com.paintedvoid.client.mixin;

//? if >=1.21.6 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;
//?} else
/*import net.minecraft.client.gui.screens.Screen;*/
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.6 {
import org.spongepowered.asm.mixin.gen.Accessor;
//?} else
/*import org.spongepowered.asm.mixin.gen.Invoker;*/

/** The tooltip that comes on top of everything at the end. */
//? if >=1.21.6 {
@Mixin(GuiGraphicsExtractor.class)
//?} else
/*@Mixin(Screen.class)*/
public interface StyleTooltipAccessor {
    //? if >=1.21.6 {
    @Accessor("deferredTooltip")
    void paintedvoid$setTooltip(@Nullable Runnable tooltip);
    //?} else {
    /*@Invoker("clearTooltipForNextRenderPass")
    void paintedvoid$clearTooltip();
    *///?}
}
