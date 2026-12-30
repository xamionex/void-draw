package com.paintedvoid.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The tooltip that comes on top of everything at the end. */
@Mixin(GuiGraphicsExtractor.class)
public interface StyleTooltipAccessor {
    @Accessor("deferredTooltip")
    void paintedvoid$setTooltip(@Nullable Runnable tooltip);
}
