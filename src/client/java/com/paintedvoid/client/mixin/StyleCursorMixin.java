package com.paintedvoid.client.mixin;

//? if <1.21.6
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;*/
import com.paintedvoid.client.style.Styles;
//? if <26.1 {
/*import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
*///?} else
import net.minecraft.client.gui.components.TextCursorUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if >=1.21.6 <26.1
/*import org.spongepowered.asm.mixin.injection.ModifyArg;*/
//? if >=26.1
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The line in text fields is drawn as a box, so it needs the color of the text as well. */
//? if >=26.1 {
@Mixin(TextCursorUtils.class)
//?} else
/*@Mixin({EditBox.class, MultiLineEditBox.class})*/
public abstract class StyleCursorMixin {
    //? if >=26.1 {
    @ModifyVariable(method = "extractInsertCursor", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static int paintedvoid$color(int color) { return Styles.text(color); }
    //?} else if >=1.21.6 {
    /*@ModifyArg(method = {"renderWidget", "renderContents"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"), index = 4)
    private int paintedvoid$color(int color) { return Styles.text(color); }
    *///?} else {
    /*// several mods can have this, but only one of them could change a constant directly
    @ModifyExpressionValue(method = {"renderWidget", "renderContents"}, at = @At(value = "CONSTANT", args = "intValue=-3092272"))
    private int paintedvoid$color(int color) { return Styles.text(color); }
    *///?}
}
