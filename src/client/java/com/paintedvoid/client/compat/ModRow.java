package com.paintedvoid.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
//? if <1.21.9
/*import net.minecraft.client.input.MouseButtonEvent;*/

/** A row of a ModList. */
public abstract class ModRow<E extends ModRow<E>> extends ContainerObjectSelectionList.Entry<E> {
    /** With the free space around it. 0 for the one of the list. */
    protected int height() { return 0; }

    /** The widgets of a row aren't drawn by themselves. */
    protected abstract void draw(Graphics ctx, boolean hovered);

    //? if >=26.4 {
    @Override
    public final void extractContent(GuiGraphicsExtractor ctx, boolean hovered) { draw(new Graphics(ctx), hovered); }
    //?} else if >=26.1 {
    /*@Override
    public final void extractContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, boolean hovered, float delta) { draw(new Graphics(ctx, mouseX, mouseY, delta), hovered); }
    *///?} else if >=1.21.9 {
    /*@Override
    public final void renderContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, boolean hovered, float delta) {
        draw(new Graphics(ctx, mouseX, mouseY, delta), hovered);
        Quads.drawWaiting();
    }
    *///?} else {
    /*private static final int PADDING = 2;

    private int x, y, width, height;

    void place(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    @Override
    public final void render(GuiGraphicsExtractor ctx, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered, float delta) {
        draw(new Graphics(ctx, mouseX, mouseY, delta), hovered);
        Quads.drawWaiting();
    }

    @Override
    public final boolean mouseClicked(double x, double y, int button) { return mouseClicked(new MouseButtonEvent(x, y, button, Input.modifiers()), false); }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return super.mouseClicked(event.x(), event.y(), event.button()); }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getContentX() { return x + PADDING; }
    public int getContentY() { return y + PADDING; }
    public int getContentRight() { return x + width - PADDING; }
    public int getContentBottom() { return y + height - PADDING; }
    *///?}
}
