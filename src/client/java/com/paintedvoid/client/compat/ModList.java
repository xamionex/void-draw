package com.paintedvoid.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;

import java.util.Collection;

/** A list whose rows can have different heights, which the game can't do itself before 1.21.9. Sizes and places are always the ones of the newest Minecraft. */
public abstract class ModList<E extends ModRow<E>> extends ContainerObjectSelectionList<E> {
    /** What's free around the content of a row. */
    private static final int PADDING = 2;

    protected ModList(int width, int height, int y, int rowHeight) {
        super(Minecraft.getInstance(), width, height, y, rowHeight);
        centerListVertically = false;
    }

    private int heightOf(E row) {
        //? if >=1.21.9 {
        return row.height() > 0 ? row.height() : defaultEntryHeight;
        //?} else {
        /*return row.height() > 0 ? row.height() : itemHeight;
        *///?}
    }

    /** Replaces all rows. */
    public void setRows(Collection<E> rows) {
        clearEntries();
        //? if >=1.21.9 {
        for (E row : rows) addEntry(row, heightOf(row));
        //?} else {
        /*for (E row : rows) addEntry(row);
        *///?}
    }

    // ------------------------------------------------------------------ drawing

    /** Without an own version it's the normal list. */
    protected void draw(Graphics ctx) {
        //? if >=26.4 {
        super.extractWidgetRenderState(ctx.vanilla());
        //?} else if >=26.1 {
        /*super.extractWidgetRenderState(ctx.vanilla(), ctx.mouseX(), ctx.mouseY(), ctx.delta);
        *///?} else {
        /*super.renderWidget(ctx.vanilla(), ctx.mouseX(), ctx.mouseY(), ctx.delta);
        *///?}
    }

    /** @return false for the normal background and lines, or true if it's drawn here and there are no lines */
    protected boolean drawBackground(GuiGraphicsExtractor ctx) { return false; }

    //? if >=26.4 {
    @Override
    public final void extractWidgetRenderState(GuiGraphicsExtractor ctx) { draw(new Graphics(ctx)); }
    //?} else if >=26.1 {
    /*@Override
    public final void extractWidgetRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) { draw(new Graphics(ctx, mouseX, mouseY, delta)); }
    *///?} else {
    /*@Override
    public final void renderWidget(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        draw(new Graphics(ctx, mouseX, mouseY, delta));
        Quads.drawWaiting();
    }
    *///?}

    private boolean ownBackground;

    //? if >=26.1 {
    @Override
    protected final void extractListBackground(GuiGraphicsExtractor ctx) {
        ownBackground = drawBackground(ctx);
        if (!ownBackground) super.extractListBackground(ctx);
    }

    @Override
    protected final void extractListSeparators(GuiGraphicsExtractor ctx) { if (!ownBackground) super.extractListSeparators(ctx); }
    //?} else {
    /*@Override
    protected final void renderListBackground(GuiGraphicsExtractor ctx) {
        ownBackground = drawBackground(ctx);
        if (!ownBackground) super.renderListBackground(ctx);
    }

    @Override
    protected final void renderListSeparators(GuiGraphicsExtractor ctx) { if (!ownBackground) super.renderListSeparators(ctx); }
    *///?}

    // ------------------------------------------------------------------ places

    //? if <1.21.4 {
    /*public double scrollAmount() { return getScrollAmount(); }

    public int maxScrollAmount() { return getMaxScroll(); }

    protected int scrollBarX() { return super.getScrollbarPosition(); }

    @Override
    protected final int getScrollbarPosition() { return scrollBarX(); }
    *///?}

    //? if <1.21.9 {
    /*@Override
    public int getRowLeft() { return getX() + getWidth() / 2 - getRowWidth() / 2; }

    @Override
    public final int getRowTop(int index) {
        int y = getY() + PADDING - (int) scrollAmount();
        for (int i = 0; i < index; i++) y += heightOf(children().get(i));
        return y;
    }

    @Override
    public final int getRowBottom(int index) { return getRowTop(index) + heightOf(children().get(index)); }

    /^* Without the free space around all of them, which the game adds. ^/
    private int heightOfAll() { return children().stream().mapToInt(this::heightOf).sum(); }

    //? if >=1.21.4 {
    @Override
    protected final int contentHeight() { return heightOfAll() + 2 * PADDING; }
    //?} else {
    /^@Override
    protected final int getMaxPosition() { return heightOfAll(); }
    ^///?}

    /^* Asked by ModListMixin. ^/
    public final E rowAt(double x, double y) {
        if (x < getRowLeft() || x > getRowLeft() + getRowWidth()) return null;
        for (int i = 0; i < children().size(); i++) if (y >= getRowTop(i) && y < getRowBottom(i)) return children().get(i);
        return null;
    }

    @Override
    protected final void ensureVisible(E row) {
        int index = children().indexOf(row), above = getY() + PADDING - getRowTop(index), below = getRowBottom(index) - getBottom() + PADDING;
        if (above > 0) setScrollAmount(scrollAmount() - above);
        else if (below > 0) setScrollAmount(scrollAmount() + below);
    }

    @Override
    protected final void renderListItems(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        E hovered = isMouseOver(mouseX, mouseY) ? rowAt(mouseX, mouseY) : null;
        for (int i = 0; i < children().size(); i++) {
            E row = children().get(i);
            row.place(getRowLeft(), getRowTop(i), getRowWidth(), heightOf(row));
            if (getRowBottom(i) >= getY() && getRowTop(i) <= getBottom()) row.draw(new Graphics(ctx, mouseX, mouseY, delta), row == hovered);
            Quads.drawWaiting();
        }
    }
    *///?}
}
