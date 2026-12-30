package com.paintedvoid.client.mixin;

import com.paintedvoid.client.style.Styles;
import net.minecraft.client.gui.components.TextCursorUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The line in text fields is drawn as a box, so it needs the color of the text as well. */
@Mixin(TextCursorUtils.class)
public abstract class StyleCursorMixin {
    @ModifyVariable(method = "extractInsertCursor", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static int paintedvoid$color(int color) { return Styles.text(color); }
}
