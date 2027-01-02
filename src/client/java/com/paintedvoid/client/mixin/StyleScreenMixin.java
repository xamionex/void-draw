package com.paintedvoid.client.mixin;

import com.paintedvoid.client.style.Styles;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;

/** Everything on a screen, also its background and tooltips. */
@Mixin(Screen.class)
public abstract class StyleScreenMixin {
    //? if >=26.4 {
    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    private void paintedvoid$styled(GuiGraphicsExtractor ctx, Operation<Void> original) { Styles.draw((Screen) (Object) this, () -> original.call(ctx)); }
    //?} else {
    /*@WrapMethod(method = /^? if >=26.1 {^/"extractRenderStateWithTooltipAndSubtitles"/^?} else if >=1.21.9 {^//^"renderWithTooltipAndSubtitles"^//^?} else {^//^"renderWithTooltip"^//^?}^/)
    private void paintedvoid$styled(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, Operation<Void> original) { Styles.draw((Screen) (Object) this, () -> original.call(ctx, mouseX, mouseY, delta)); }
    *///?}
}
