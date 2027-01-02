package com.paintedvoid.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.9
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Something that's only there to be seen. */
public abstract class PictureWidget extends AbstractWidget {
    protected PictureWidget(int width, int height, Component name) {
        super(0, 0, width, height, name);
        active = false; // there's nothing to click
    }

    protected abstract void draw(Graphics ctx);

    //? if >=26.4 {
    @Override
    protected final void extractWidgetRenderState(GuiGraphicsExtractor ctx) { draw(new Graphics(ctx)); }
    //?} elif >=26.1 {
    /*@Override
    protected final void extractWidgetRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) { draw(new Graphics(ctx, mouseX, mouseY, delta)); }
    *///?} else {
    /*@Override
    protected final void renderWidget(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        draw(new Graphics(ctx, mouseX, mouseY, delta));
        Quads.drawWaiting();
    }
    *///?}

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return false; }
    //?} else {
    /*@Override
    public boolean mouseClicked(double x, double y, int button) { return false; }
    *///?}

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}
}
