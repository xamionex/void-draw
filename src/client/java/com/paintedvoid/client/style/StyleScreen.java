package com.paintedvoid.client.style;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The second page of the setup, with a small picture of every style. This screen already has the one that's chosen. */
public class StyleScreen extends Screen {
    private static final int GAP = 8;

    private final Screen back;
    private final Runnable done;

    public StyleScreen(Component title, Screen back, Runnable done) {
        super(title);
        this.back = back;
        this.done = done;
        Styles.suggest();
    }

    @Override
    protected void init() {
        StringWidget heading = addRenderableWidget(new StringWidget(title, font));
        heading.setPosition((width - heading.getWidth()) / 2, 10);
        MultiLineTextWidget text = addRenderableWidget(new MultiLineTextWidget(Styles.text("style.setup"), font).setMaxWidth(width - 20).setCentered(true));
        text.setPosition((width - text.getWidth()) / 2, 24);

        Style[] all = Style.values();
        int top = text.getY() + text.getHeight() + 8, bottom = height - 34 - 28;
        int columns = Math.min(4, (width - 20 + GAP) / (90 + GAP)), rows = (all.length + columns - 1) / columns;
        int w = Math.min(130, (width - 20 + GAP) / columns - GAP), h = Math.clamp((bottom - top + GAP) / rows - GAP, 30, 72);
        int y = top + Math.max(0, bottom - top - rows * (h + GAP) + GAP) / 2;
        for (int i = 0; i < all.length; i++) {
            int row = i / columns, inRow = Math.min(columns, all.length - row * columns);
            addRenderableWidget(new Card(all[i], (width - inRow * (w + GAP) + GAP) / 2 + i % columns * (w + GAP), y + row * (h + GAP), w, h));
        }
        addRenderableWidget(themeButton(200)).setPosition(width / 2 - 100, height - 34 - 22);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> minecraft.gui.setScreen(back)).bounds(width / 2 - 100, height - 27, 98, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 + 2, height - 27, 98, 20).build());
    }

    @Override
    public void onClose() {
        Styles.set(Styles.style(), Styles.isDark()); // also if it's still the one from the start
        done.run();
    }

    // ------------------------------------------------------------------ for the options too

    public static CycleButton<Style> styleButton(int width) {
        CycleButton<Style> button = CycleButton.builder(Style::label, Styles.style()).withValues(Style.values()).create(0, 0, width, 20, Styles.text("style"), (b, value) -> Styles.set(value, Styles.isDark()));
        button.setTooltip(Tooltip.create(Styles.text("style.description")));
        return button;
    }

    /** With the style of the game, the colors are up to the resource packs. */
    public static Button themeButton(int width) { return new ThemeButton(width); }

    private static final class ThemeButton extends Button.Plain {
        ThemeButton(int width) {
            super(0, 0, width, 20, Component.empty(), b -> Styles.set(Styles.style(), !Styles.isDark()), DEFAULT_NARRATION);
            setTooltip(Tooltip.create(Styles.text("theme.description")));
            refresh();
        }

        private void refresh() {
            active = Styles.style().hasThemes();
            setMessage(CommonComponents.optionNameValue(Styles.text("theme"), Styles.text(!active ? "theme.pack" : Styles.isDark() ? "theme.dark" : "theme.light")));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor ctx) {
            refresh(); // the style can be another one now
            super.extractContents(ctx);
        }
    }

    /** A button and a slider that look the way they would. */
    private final class Card extends AbstractButton {
        private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button"), HOVERED = Identifier.withDefaultNamespace("widget/button_highlighted"),
                SLIDER = Identifier.withDefaultNamespace("widget/slider"), HANDLE = Identifier.withDefaultNamespace("widget/slider_handle");
        private final Style style;

        Card(Style style, int x, int y, int width, int height) {
            super(x, y, width, height, style.label());
            this.style = style;
            setTooltip(Tooltip.create(style.description()));
        }

        @Override
        public void onPress(InputWithModifiers input) { Styles.set(style, Styles.isDark()); }

        @Override
        protected void extractContents(GuiGraphicsExtractor ctx) {
            boolean chosen = Styles.style() == style;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int edge = chosen ? Styles.accent(0xFFFFFF55) : isHighlighted() ? Styles.text(0xFFFFFFFF) : Styles.line(0xFF000000);
            ctx.fill(x - 2, y - 2, x + w + 2, y + h + 2, edge);
            Styles.draw(style, Styles.isDark(), () -> {
                Style.Palette p = style.palette(Styles.isDark());
                ctx.fillGradient(x, y, x + w, y + h, p == null ? 0xFF3C4048 : 0xFF000000 | p.solid(), p == null ? 0xFF2A2D33 : style == Style.GLASS || style == Style.NEON ? 0xFF000000 | Styles.mix(p.solid(), p.accent(), 0.25f) : 0xFF000000 | p.solid());
                int bh = Math.min(20, (h - 12) / 2), gap = (h - 2 * bh) / 3;
                ctx.blitSprite(GuiPipeline.TEXTURED, isHighlighted() ? HOVERED : BUTTON, x + 8, y + gap, w - 16, bh);
                if (bh >= 9) ctx.centeredText(font, getMessage(), x + w / 2, y + gap + (bh - 8) / 2, 0xFFFFFFFF);
                ctx.blitSprite(GuiPipeline.TEXTURED, SLIDER, x + 8, y + 2 * gap + bh, w - 16, bh);
                ctx.blitSprite(GuiPipeline.TEXTURED, HANDLE, x + 8 + (w - 24) * 3 / 5, y + 2 * gap + bh, 8, bh);
            });
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
}
