package com.paintedvoid.client.style;

import com.paintedvoid.client.mixin.StyleTooltipAccessor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Explains a screen step by step, on top of it. First it asks whether it should.
 * The screen can still be used during the steps, so that everything can be tried right away.
 */
public final class Tutorial {
    private static final int WIDTH = 204, PADDING = 6, BUTTON = 16, GAP = 8, DARK = 0xA0000000;

    /** @param place what it's about, or null for nothing in particular. It can move, for example when the window gets another size. */
    private record Step(Component text, Supplier<ScreenRectangle> place) {}

    private final Screen screen;
    private final Font font;
    private final Runnable done;
    private final List<Step> steps = new ArrayList<>();
    private final Button next, skip;
    private int at;
    private boolean finished;
    /** Where the box with the text is. */
    private int x, y, height;

    /** @param done when it's over, also if it was skipped */
    public Tutorial(Screen screen, Font font, Runnable done) {
        this.screen = screen;
        this.font = font;
        this.done = done;
        int half = (WIDTH - 4) / 2;
        next = Button.builder(Component.empty(), b -> next()).size(half, BUTTON).build();
        skip = Button.builder(text("skip"), b -> finish()).size(half, BUTTON).build();
        add("question", () -> null);
    }

    private static Component text(String id, Object... values) { return Component.translatable(StyleHome.MOD + ".tutorial." + id, values); }

    public Tutorial add(String id, Supplier<ScreenRectangle> place) {
        steps.add(new Step(text(id), place));
        return this;
    }

    /** For the options. @param canReset is there something to show again? */
    public static Button againButton(int width, boolean canReset, Runnable reset) {
        Button button = Button.builder(text("again"), b -> {
            reset.run();
            b.active = false;
        }).width(width).tooltip(Tooltip.create(text("again.description"))).build();
        button.active = canReset;
        return button;
    }

    private boolean isQuestion() { return at == 0; }

    private void next() {
        if (++at == steps.size()) finish();
    }

    private void finish() {
        at = Math.min(at, steps.size() - 1);
        finished = true;
        done.run();
    }

    public boolean isFinished() { return finished; }

    // ------------------------------------------------------------------ input, before the screen gets it

    /** @return whether it was for this, and not for the screen */
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (finished) return false;
        boolean inside = isInside(event.x(), event.y());
        if (inside && !next.mouseClicked(event, doubleClick) && skip.isVisible()) skip.mouseClicked(event, doubleClick);
        return inside || isQuestion();
    }

    public boolean mouseScrolled(double mx, double my) { return !finished && (isQuestion() || isInside(mx, my)); }

    public boolean keyPressed(KeyEvent event) {
        if (finished || event.isEscape()) return false;
        if (event.isConfirmation()) {
            next();
            return true;
        }
        return isQuestion();
    }

    private boolean isInside(double mx, double my) { return mx >= x - PADDING && mx < x + WIDTH + PADDING && my >= y - PADDING && my < y + height + PADDING; }

    // ------------------------------------------------------------------ drawing, after the screen

    public void draw(GuiGraphicsExtractor ctx) {
        if (finished) return;
        Step step = steps.get(at);
        List<FormattedCharSequence> lines = font.split(step.text, WIDTH);
        height = lines.size() * 10 + 4 + BUTTON;
        ScreenRectangle place = step.place.get();
        choosePlace(place);
        // no tooltips of what's below the text or dark
        int mx = ctx.mouseX(), my = ctx.mouseY();
        if (isInside(mx, my) || place == null || mx < place.left() || mx >= place.right() || my < place.top() || my >= place.bottom()) ((StyleTooltipAccessor) ctx).paintedvoid$setTooltip(null);
        ctx.nextStratum();
        if (place == null) ctx.fill(0, 0, screen.width, screen.height, DARK);
        else drawFrame(ctx, place);
        TooltipRenderUtil.extractTooltipBackground(ctx, x - PADDING + 3, y - PADDING + 3, WIDTH + 2 * PADDING - 6, height + 2 * PADDING - 6, null);
        for (int i = 0; i < lines.size(); i++) ctx.text(font, lines.get(i), x, y + i * 10, 0xFFFFFFFF);
        next.setMessage(text(isQuestion() ? "yes" : "got_it", at + 1, steps.size()));
        next.setPosition(x, y + height - BUTTON);
        skip.setPosition(x + WIDTH - skip.getWidth(), y + height - BUTTON);
        skip.setVisible(at < steps.size() - 1);
        next.extractRenderState(ctx);
        if (skip.isVisible()) skip.extractRenderState(ctx);
    }

    /** Everything else gets darker. */
    private void drawFrame(GuiGraphicsExtractor ctx, ScreenRectangle place) {
        int left = place.left() - 3, top = place.top() - 3, right = place.right() + 3, bottom = place.bottom() + 3;
        ctx.fill(0, 0, screen.width, top, DARK);
        ctx.fill(0, bottom, screen.width, screen.height, DARK);
        ctx.fill(0, top, left, bottom, DARK);
        ctx.fill(right, top, screen.width, bottom, DARK);
        // fades in and out a bit, so that it's easy to find
        int alpha = 170 + (int) (85 * Math.sin(Util.getMillis() / 300.0));
        int color = Styles.accent(0xFFFFFF55) & 0xFFFFFF | alpha << 24;
        ctx.fill(left, top, right, top + 1, color);
        ctx.fill(left, bottom - 1, right, bottom, color);
        ctx.fill(left, top + 1, left + 1, bottom - 1, color);
        ctx.fill(right - 1, top + 1, right, bottom - 1, color);
    }

    /** Next to what it's about, or wherever it covers the least of that. */
    private void choosePlace(ScreenRectangle place) {
        int most = PADDING + 2, lastX = Math.max(most, screen.width - WIDTH - most), lastY = Math.max(most, screen.height - height - most);
        if (place == null) {
            x = Math.clamp((screen.width - WIDTH) / 2, most, lastX);
            y = Math.clamp((screen.height - height) / 2, most, lastY);
            return;
        }
        int away = PADDING + GAP, middleX = (place.left() + place.right() - WIDTH) / 2, middleY = (place.top() + place.bottom() - height) / 2;
        int[][] all = {{place.right() + away, middleY}, {place.left() - away - WIDTH, middleY}, {middleX, place.bottom() + away}, {middleX, place.top() - away - height}};
        long least = Long.MAX_VALUE;
        for (int[] p : all) {
            int px = Math.clamp(p[0], most, lastX), py = Math.clamp(p[1], most, lastY);
            long w = Math.min(px + WIDTH + PADDING, place.right()) - Math.max(px - PADDING, place.left()), h = Math.min(py + height + PADDING, place.bottom()) - Math.max(py - PADDING, place.top());
            long covered = w > 0 && h > 0 ? w * h : 0;
            if (covered >= least) continue;
            least = covered;
            x = px;
            y = py;
        }
    }
}
