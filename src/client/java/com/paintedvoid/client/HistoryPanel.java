package com.paintedvoid.client;

import com.paintedvoid.client.compat.Graphics;
import com.paintedvoid.client.style.Styles;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The list of earlier faces on the left of the painter, with a search, and buttons to copy and delete them. */
final class HistoryPanel {
    static final int WIDTH = 74;
    /** What the painter has to leave free on its left side. */
    static final int SPACE = 8 + WIDTH + 8;
    private static final int THUMB = 48, ROW = THUMB + 6, BAR = 5;

    /** The ones that match the search. */
    private List<PaintHistory.Entry> entries = PaintHistory.entries();
    private String query = "";
    private EditBox searchBox;
    private final Consumer<PaintHistory.Entry> copy;
    private PaintHistory.Entry selected;
    private Button copyBtn, deleteBtn;
    private boolean shown, dragging;
    private int x, y, listY, bottom;
    private double scroll;

    HistoryPanel(Consumer<PaintHistory.Entry> copy) {
        this.copy = copy;
    }

    void hide() {
        shown = dragging = false;
    }

    void show(Font font, int x, int y, int buttonHeight, int bottom, Consumer<AbstractWidget> add) {
        shown = true;
        this.x = x;
        this.y = y;
        this.bottom = bottom;
        searchBox = new EditBox(font, x, y, WIDTH, buttonHeight, Component.literal("Search"));
        searchBox.setHint(Component.literal("Search").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        searchBox.setValue(query);
        searchBox.setResponder(this::search);
        add.accept(searchBox);
        int buttonY = y + buttonHeight + 2;
        listY = buttonY + buttonHeight + 4;
        int w = (WIDTH - 2) / 2;
        copyBtn = Button.builder(Component.literal("Copy"), b -> copy.accept(selected)).bounds(x, buttonY, w, buttonHeight)
                .tooltip(Tooltip.create(Component.literal("Paste it with Ctrl+V"))).build();
        deleteBtn = Button.builder(Component.literal("Delete"), b -> delete()).bounds(x + w + 2, buttonY, w, buttonHeight)
                .tooltip(Tooltip.create(Component.literal("Only removes it from this list"))).build();
        add.accept(copyBtn);
        add.accept(deleteBtn);
        select(selected);
        scrollTo(scroll);
    }

    private void select(PaintHistory.Entry entry) {
        selected = entry;
        copyBtn.active = deleteBtn.active = entry != null;
    }

    private void search(String text) {
        query = text;
        filter();
        // Copy and Delete are only for something that's in sight
        if (!entries.contains(selected)) select(null);
        scrollTo(0);
    }

    /** Every word has to be somewhere in the name, in any order. */
    private void filter() {
        String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        entries = PaintHistory.entries().stream().filter(e -> {
            String name = e.name().getString().toLowerCase(Locale.ROOT);
            for (String word : words) if (!name.contains(word)) return false;
            return true;
        }).toList();
    }

    private void delete() {
        PaintHistory.delete(selected);
        filter();
        select(null);
        scrollTo(scroll);
    }

    // ------------------------------------------------------------------ input

    private boolean contains(double mx, double my) {
        return shown && mx < x + WIDTH && my >= y;
    }

    /** Escape empties the search before it closes the painter. @return whether it did */
    boolean cancelSearch() {
        if (!shown || !searchBox.isFocused()) return false;
        searchBox.setValue("");
        return true;
    }

    /** The entry under the mouse, or null. */
    private PaintHistory.Entry at(double mx, double my) {
        if (!contains(mx, my) || mx < x || mx >= barX() || my < listY || my >= bottom) return null;
        int i = (int) ((my - listY + scroll) / ROW);
        return i < entries.size() ? entries.get(i) : null;
    }

    /** @return whether the click was on the panel, so that nothing else gets it */
    boolean mouseClicked(double mx, double my, boolean left) {
        if (!contains(mx, my)) return false;
        if (left && mx >= barX() && my >= listY && maxScroll() > 0) {
            dragging = true;
            mouseDragged(my);
        } else if (left && at(mx, my) != null) select(at(mx, my));
        return true;
    }

    boolean mouseDragged(double my) {
        if (dragging) scrollTo((my - listY - barHeight() / 2.0) / (bottom - listY - barHeight()) * maxScroll());
        return dragging;
    }

    void mouseReleased() {
        dragging = false;
    }

    boolean mouseScrolled(double mx, double my, double dy) {
        if (!contains(mx, my)) return false;
        scrollTo(scroll - dy * ROW / 2);
        return true;
    }

    private void scrollTo(double to) {
        scroll = Math.clamp(to, 0, maxScroll());
    }

    private double maxScroll() {
        return Math.max(0, entries.size() * ROW - (bottom - listY));
    }

    private int barX() {
        return x + WIDTH - BAR;
    }

    private int barHeight() {
        int h = bottom - listY;
        return Math.max(12, h * h / Math.max(h, entries.size() * ROW));
    }

    // ------------------------------------------------------------------ drawing

    void draw(Graphics ctx, Font font, int mouseX, int mouseY) {
        if (!shown) return;
        QuadBatch batch = QuadBatch.start(ctx, new ScreenRectangle(x, listY, WIDTH, bottom - listY));
        batch.fill(x, listY, x + WIDTH, bottom, Styles.panel(0x40000000));
        if (entries.isEmpty()) {
            int ty = listY + 6;
            for (var line : font.split(Component.literal(query.isBlank() ? "Finished paintings appear here." : "Nothing found."), WIDTH - 8)) {
                ctx.text(font, line, x + 4, ty, 0xFFAAAAAA, false);
                ty += 9;
            }
            return;
        }
        PaintHistory.Entry hover = dragging ? null : at(mouseX, mouseY);
        int tx = x + (WIDTH - BAR - THUMB) / 2;
        for (int i = (int) (scroll / ROW); i < entries.size(); i++) {
            int ty = listY + i * ROW - (int) scroll + (ROW - THUMB) / 2;
            if (ty >= bottom) break;
            PaintHistory.Entry e = entries.get(i);
            if (e == selected) batch.fill(tx - 2, ty - 2, tx + THUMB + 2, ty + THUMB + 2, Styles.mark(0xFFFFFF00));
            else if (e == hover) batch.border(tx - 1, ty - 1, THUMB + 2, THUMB + 2, Styles.text(0xFFFFFFFF));
            batch.fill(tx, ty, tx + THUMB, ty + THUMB, 0xFF2A2F3A);
            drawFace(batch, e, tx, ty);
        }
        if (maxScroll() > 0) {
            int barY = listY + (int) Math.round(scroll / maxScroll() * (bottom - listY - barHeight()));
            batch.fill(barX(), listY, x + WIDTH, bottom, Styles.panel(0x60000000));
            batch.fill(barX(), barY, x + WIDTH, barY + barHeight(), Styles.text(dragging ? 0xFFFFFFFF : 0xFFAAAAAA));
        }
        if (hover != null) ctx.setTooltipForNextFrame(font, hover.name(), mouseX, mouseY);
    }

    /** As large as it fits, on a checkerboard. Sides of large mobs have more pixels than there is room for, so some of those are left out. */
    private static void drawFace(QuadBatch batch, PaintHistory.Entry e, int x, int y) {
        int longest = Math.max(e.w(), e.h());
        int w = Math.max(1, e.w() * THUMB / longest), h = Math.max(1, e.h() * THUMB / longest);
        x += (THUMB - w) / 2;
        y += (THUMB - h) / 2;
        batch.fill(x, y, x + w, y + h, 0xFF9A9A9A);
        for (int cy = 0; cy < h; cy += 6)
            for (int cx = cy / 6 % 2 * 6; cx < w; cx += 12) batch.fill(x + cx, y + cy, x + Math.min(cx + 6, w), y + Math.min(cy + 6, h), 0xFF6E6E6E);
        int cols = Math.min(e.w(), w), rows = Math.min(e.h(), h);
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++) {
                int p = e.px()[r * e.h() / rows * e.w() + c * e.w() / cols];
                if (p >>> 24 != 0) batch.fill(x + c * w / cols, y + r * h / rows, x + (c + 1) * w / cols, y + (r + 1) * h / rows, p);
            }
    }
}
