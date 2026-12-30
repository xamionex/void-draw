package com.paintedvoid.client.mixin;

import com.paintedvoid.client.style.Styles;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** All text on our screens gets colors that go with the style, and no shadow. */
@Mixin(GuiTextRenderState.class)
public abstract class StyleTextMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static FormattedCharSequence paintedvoid$colors(FormattedCharSequence text) { return Styles.text(text); }

    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static int paintedvoid$color(int color) { return Styles.text(color); }

    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static boolean paintedvoid$shadow(boolean shadow) { return shadow && !Styles.isActive(); }
}
