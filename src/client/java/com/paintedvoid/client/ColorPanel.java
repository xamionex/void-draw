package com.paintedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.style.Styles;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** The saved colors in the painter, with a menu for each of them. They can be dragged onto each other to swap them. */
final class ColorPanel {
    static final int CELL = 13, COLUMNS = 6, WIDTH = COLUMNS * CELL - 1, USUAL_ROWS = 3;
    private static final int MENU_ROW = 12;

    private final IntSupplier color;
    private final IntConsumer pick;
    private boolean shown;
    private int x, y, rows;
    private double scroll;
    /** The one that the mouse was pressed on, or -1. It's only dragged after some movement. */
    private int pressed = -1;
    private boolean dragging;
    private double pressX, pressY;
    /** The one that changes together with the current color, and what it was before, or -1. */
    private int editing = -1, before;
    /** The one with an open menu, or -1. */
    private int menu = -1;
    private int menuX, menuY, menuWidth;

    /**
     * @param color the current one
     * @param pick makes another one the current one
     */
    ColorPanel(IntSupplier color, IntConsumer pick) {
        this.color = color;
        this.pick = pick;
    }

    void hide() {
        shown = dragging = false;
        pressed = menu = -1;
    }

    /** @param maxRows how many there's room for */
    void show(int x, int y, int maxRows) {
        shown = true;
        this.x = x;
        this.y = y;
        rows = Math.clamp(neededRows(), Math.min(USUAL_ROWS, maxRows), maxRows);
        scrollTo(scroll);
    }

    /** There's always room for one more. */
    private static int neededRows() { return Math.max(USUAL_ROWS, SavedColors.ALL.size() / COLUMNS + 1); }

    ScreenRectangle area() { return new ScreenRectangle(x, y, WIDTH, rows * CELL - 1); }

    boolean isEditing() { return editing >= 0; }

    /** Keeps the color that's being edited the way it is now. */
    void finishEditing() {
        if (editing < 0) return;
        follow();
        editing = -1;
        PersonalOptions.save();
    }

    private void follow() {
        if (editing >= 0) SavedColors.ALL.set(editing, new SavedColors.Saved(color.getAsInt() & 0xFFFFFF, SavedColors.ALL.get(editing).favorite()));
    }

    private void cancelEditing() {
        SavedColors.ALL.set(editing, new SavedColors.Saved(before, SavedColors.ALL.get(editing).favorite()));
        editing = -1;
        pick.accept(before);
    }

    // ------------------------------------------------------------------ input

    private boolean contains(double mx, double my) { return shown && mx >= x && mx < x + WIDTH + 4 && my >= y && my < y + rows * CELL; }

    /** The number of the place under the mouse, which can be an empty one, or -1. */
    private int at(double mx, double my) {
        if (!contains(mx, my)) return -1;
        int column = (int) (mx - x) / CELL, row = (int) (my - y) / CELL;
        if (column >= COLUMNS || (int) (mx - x) % CELL == CELL - 1 || (int) (my - y) % CELL == CELL - 1) return -1;
        return (row + (int) scroll) * COLUMNS + column;
    }

    private List<String> menuItems() { return List.of("Edit", SavedColors.ALL.get(menu).favorite() ? "Unfavorite" : "Favorite", "Delete"); }

    /** The menu is on top of everything, so it comes before the buttons. @return whether nothing else should get the click */
    boolean clickMenu(double mx, double my) {
        if (menu < 0) return false;
        int index = menu, item = my < menuY ? -1 : (int) (my - menuY) / MENU_ROW;
        boolean inside = mx >= menuX && mx < menuX + menuWidth;
        menu = -1;
        if (!inside) return true;
        switch (item) {
            case 0 -> {
                before = SavedColors.ALL.get(index).rgb();
                pick.accept(before);
                editing = index;
            }
            case 1 -> SavedColors.toggleFavorite(index);
            case 2 -> delete(index);
            default -> {}
        }
        return true;
    }

    private void delete(int index) {
        SavedColors.ALL.remove(index);
        PersonalOptions.save();
        resize();
    }

    boolean mouseClicked(double mx, double my, int button) {
        if (!contains(mx, my)) return false;
        int i = at(mx, my), count = SavedColors.ALL.size();
        boolean left = button == InputConstants.MOUSE_BUTTON_LEFT;
        boolean wasEditing = isEditing();
        finishEditing();
        if (i >= 0 && i < count && left) {
            pressed = i;
            pressX = mx;
            pressY = my;
        } else if (i >= 0 && i < count && button == InputConstants.MOUSE_BUTTON_RIGHT) {
            menu = i;
            menuX = (int) mx + 6;
            menuY = (int) my + 4;
        } else if (i >= 0 && i < count && button == InputConstants.MOUSE_BUTTON_MIDDLE) {
            // favorites can only be deleted in the menu, so that it doesn't happen by accident
            if (!SavedColors.ALL.get(i).favorite()) delete(i);
        } else if (i == count && left && !wasEditing) {
            SavedColors.ALL.add(new SavedColors.Saved(color.getAsInt() & 0xFFFFFF, false));
            PersonalOptions.save();
            resize();
            scrollTo(neededRows());
        }
        return true;
    }

    /** Set by the painter, because how many rows there's room for depends on the window. */
    private Runnable resized = () -> {};

    void onResize(Runnable resized) { this.resized = resized; }

    private void resize() {
        resized.run();
        scrollTo(scroll);
    }

    boolean mouseDragged(double mx, double my) {
        if (pressed >= 0 && Math.abs(mx - pressX) + Math.abs(my - pressY) > 3) dragging = true;
        return pressed >= 0;
    }

    void mouseReleased(double mx, double my) {
        int from = pressed, to = at(mx, my), count = SavedColors.ALL.size();
        boolean dragged = dragging;
        pressed = -1;
        dragging = false;
        if (from < 0 || from >= count) return;
        if (!dragged) {
            pick.accept(SavedColors.ALL.get(from).rgb());
            return;
        }
        if (to < 0 || to == from) return;
        // an empty place is the end
        if (to < count) Collections.swap(SavedColors.ALL, from, to);
        else SavedColors.ALL.add(SavedColors.ALL.remove(from));
        PersonalOptions.save();
    }

    boolean mouseScrolled(double mx, double my, double dy) {
        if (menu >= 0) menu = -1;
        if (!contains(mx, my)) return false;
        scrollTo(scroll - dy);
        return true;
    }

    private void scrollTo(double to) { scroll = Math.clamp(to, 0, Math.max(0, neededRows() - rows)); }

    /** @return whether the key was for this */
    boolean keyPressed(KeyEvent event) {
        if (menu >= 0) {
            menu = -1;
            if (event.isEscape()) return true;
        }
        if (editing < 0 || !event.isEscape() && !event.isConfirmation()) return false;
        if (event.isEscape()) cancelEditing();
        else finishEditing();
        return true;
    }

    // ------------------------------------------------------------------ drawing

    void draw(GuiGraphicsExtractor ctx, QuadBatch batch, Font font, int mx, int my) {
        follow();
        if (!shown) return;
        int count = SavedColors.ALL.size(), hover = menu >= 0 || pressed >= 0 && !dragging ? -1 : at(mx, my), first = (int) scroll * COLUMNS;
        for (int i = first; i < first + rows * COLUMNS; i++) {
            int cx = x + i % COLUMNS * CELL, cy = y + (i - first) / COLUMNS * CELL, size = CELL - 1;
            if (i < count) {
                SavedColors.Saved saved = SavedColors.ALL.get(i);
                boolean moving = dragging && i == pressed;
                batch.fill(cx, cy, cx + size, cy + size, moving ? Styles.panel(0x40000000) : 0xFF000000 | saved.rgb());
                if (saved.favorite() && !moving) drawFavorite(batch, cx + size, cy);
            } else batch.border(cx, cy, size, size, Styles.line(0x50FFFFFF));
            if (i == count) drawSign(batch, cx, cy);
            if (i == editing || i == menu) batch.border(cx - 1, cy - 1, size + 2, size + 2, Styles.mark(0xFFFFFF00));
            else if (i == hover && i <= count) batch.border(cx - 1, cy - 1, size + 2, size + 2, Styles.text(0xFFFFFFFF));
        }
        int needed = neededRows();
        if (needed > rows) {
            int all = rows * CELL - 1, bar = Math.max(6, all * rows / needed), top = y + (int) Math.round((all - bar) * scroll / (needed - rows));
            batch.fill(x + WIDTH + 2, y, x + WIDTH + 4, y + all, Styles.panel(0x60000000));
            batch.fill(x + WIDTH + 2, top, x + WIDTH + 4, top + bar, Styles.text(0xFFAAAAAA));
        }
        if (dragging) {
            ctx.nextStratum();
            ctx.fill(mx - 7, my - 7, mx + 7, my + 7, Styles.text(0xFFFFFFFF));
            ctx.fill(mx - 6, my - 6, mx + 6, my + 6, 0xFF000000 | SavedColors.ALL.get(pressed).rgb());
        } else if (hover >= 0 && hover <= count) {
            String help = hover < count ? String.format("#%06X", SavedColors.ALL.get(hover).rgb()) + "\nRight-click for more\n" + (SavedColors.ALL.get(hover).favorite() ? "" : "Middle-click to delete it\n") + "Drag onto another one to swap them"
                    : isEditing() ? "Keep the changed color" : "Save the current color";
            ctx.setTooltipForNextFrame(font, font.split(Component.literal(help), 200), mx, my);
        }
    }

    /** A plus, or a tick while a color is being edited. */
    private void drawSign(QuadBatch batch, int cx, int cy) {
        int color = Styles.text(0xFFFFFFFF);
        if (isEditing()) {
            batch.line(new float[]{cx + 2.5f, cy + 6}, new float[]{cx + 5, cy + 8.5f}, 1.5f, color);
            batch.line(new float[]{cx + 5, cy + 8.5f}, new float[]{cx + 9.5f, cy + 3.5f}, 1.5f, color);
            return;
        }
        batch.fill(cx + 3, cy + 5, cx + 9, cy + 7, color);
        batch.fill(cx + 5, cy + 3, cx + 7, cy + 9, color);
    }

    /** A yellow corner. */
    private static void drawFavorite(QuadBatch batch, int right, int top) {
        for (int i = 0; i < 6; i++) batch.fill(right - 6 + i, top + i, right, top + i + 1, 0xFF000000);
        for (int i = 0; i < 5; i++) batch.fill(right - 5 + i, top + i, right, top + i + 1, 0xFFFFD83D);
    }

    /** On top of everything else. */
    void drawMenu(GuiGraphicsExtractor ctx, Font font, int mx, int my) {
        if (menu < 0) return;
        List<String> items = menuItems();
        menuWidth = items.stream().mapToInt(font::width).max().orElse(0) + 8;
        menuX = Math.min(menuX, ctx.guiWidth() - menuWidth - 5);
        menuY = Math.min(menuY, ctx.guiHeight() - items.size() * MENU_ROW - 5);
        ctx.nextStratum();
        TooltipRenderUtil.extractTooltipBackground(ctx, menuX, menuY, menuWidth, items.size() * MENU_ROW, null);
        for (int i = 0; i < items.size(); i++) {
            int top = menuY + i * MENU_ROW;
            boolean hover = mx >= menuX && mx < menuX + menuWidth && my >= top && my < top + MENU_ROW;
            if (hover) ctx.fill(menuX, top, menuX + menuWidth, top + MENU_ROW, 0x40FFFFFF);
            ctx.text(font, items.get(i), menuX + 4, top + 2, hover ? 0xFFFFFF55 : 0xFFFFFFFF);
        }
    }
}
