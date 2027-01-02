package com.paintedvoid.client.mixin;

import com.paintedvoid.client.style.Styles;
//? if <1.21.6
/*import net.minecraft.client.gui.Font;*/
//? if >=1.21.6
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** All text on our screens gets colors that go with the style, and no shadow. */
//? if >=1.21.6 {
@Mixin(GuiTextRenderState.class)
//?} else
/*@Mixin(Font.class)*/
public abstract class StyleTextMixin {
    //? if >=1.21.6 {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static FormattedCharSequence paintedvoid$colors(FormattedCharSequence text) { return Styles.text(text); }

    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static int paintedvoid$color(int color) { return Styles.text(color); }

    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static boolean paintedvoid$shadow(boolean shadow) { return shadow && !Styles.isActive(); }
    //?} else {
    /*private static final String SEQUENCE = "drawInternal(Lnet/minecraft/util/FormattedCharSequence;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II" + /^? if >=1.21.2 {^/"Z"/^?} else {^//^""^//^?}^/ + ")I";

    @ModifyVariable(method = SEQUENCE, at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence paintedvoid$colors(FormattedCharSequence text) { return Styles.text(text); }

    @ModifyVariable(method = "drawInternal*", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int paintedvoid$color(int color) { return Styles.text(color); }

    @ModifyVariable(method = "drawInternal*", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean paintedvoid$shadow(boolean shadow) { return shadow && !Styles.isActive(); }
    *///?}
}
