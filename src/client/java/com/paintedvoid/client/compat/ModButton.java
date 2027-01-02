package com.paintedvoid.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
//? if <1.21.11
/*import net.minecraft.resources.Identifier;*/

/** A button that can look different from the normal ones. */
public abstract class ModButton extends Button/*? if >=1.21.11 {*/.Plain/*?}*/ {
    protected ModButton(int x, int y, int width, int height, Component message) { super(x, y, width, height, message, b -> ((ModButton) b).pressed(), DEFAULT_NARRATION); }

    protected abstract void pressed();

    /** Without an own version it's a normal button. */
    protected void draw(Graphics ctx) {
        //? if >=26.4 {
        super.extractContents(ctx.vanilla());
        //?} else if >=26.1 {
        /*super.extractContents(ctx.vanilla(), ctx.mouseX(), ctx.mouseY(), ctx.delta);
        *///?} else if >=1.21.11 {
        /*super.renderContents(ctx.vanilla(), ctx.mouseX(), ctx.mouseY(), ctx.delta);
        *///?} else {
        /*super.renderWidget(ctx.vanilla(), ctx.mouseX(), ctx.mouseY(), ctx.delta);
        *///?}
    }

    /** The normal box of a button, without any text. */
    protected final void drawBox(Graphics ctx) {
        //? if >=26.1 {
        extractDefaultSprite(ctx.vanilla());
        //?} else if >=1.21.11 {
        /*renderDefaultSprite(ctx.vanilla());
        *///?} else {
        /*ctx.sprite(Identifier.withDefaultNamespace(!active ? "widget/button_disabled" : isHighlighted() ? "widget/button_highlighted" : "widget/button"), getX(), getY(), getWidth(), getHeight());
        *///?}
    }

    //? if >=26.4 {
    @Override
    protected final void extractContents(GuiGraphicsExtractor ctx) { draw(new Graphics(ctx)); }
    //?} else if >=26.1 {
    /*@Override
    protected final void extractContents(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) { draw(new Graphics(ctx, mouseX, mouseY, delta)); }
    *///?} else if >=1.21.11 {
    /*@Override
    protected final void renderContents(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        draw(new Graphics(ctx, mouseX, mouseY, delta));
        Quads.drawWaiting();
    }
    *///?} else {
    /*@Override
    protected final void renderWidget(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        draw(new Graphics(ctx, mouseX, mouseY, delta));
        Quads.drawWaiting();
    }
    *///?}

    //? if <26.4 {
    /*/^* Under the mouse, or chosen with the keys. ^/
    public boolean isHighlighted() { return isHoveredOrFocused(); }
    *///?}
}
