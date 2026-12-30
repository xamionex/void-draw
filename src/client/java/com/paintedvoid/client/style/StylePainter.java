package com.paintedvoid.client.style;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** What the styles draw instead of the textures of the game. */
final class StylePainter {
    /** Where the last slider is, because its handle is drawn separately. */
    private static int sliderX, sliderY;

    private StylePainter() {}

    static boolean sprite(GuiGraphicsExtractor ctx, Style style, Style.Palette p, String sprite, int x, int y, int w, int h, int alpha) {
        StyleShape shape;
        switch (sprite) {
            case "widget/button" -> button(StyleShape.start(ctx, x, y, w, h, alpha), style, p.button(), p.edge(), false);
            case "widget/button_disabled" -> button(StyleShape.start(ctx, x, y, w, h, alpha), style, p.buttonOff(), p.edgeOff(), false);
            case "widget/button_highlighted" -> button(StyleShape.start(ctx, x, y, w, h, alpha), style, p.buttonHover(), p.edgeHover(), true);
            case "widget/text_field" -> field(StyleShape.start(ctx, x, y, w, h, alpha), style, p, p.edge());
            case "widget/text_field_highlighted" -> field(StyleShape.start(ctx, x, y, w, h, alpha), style, p, p.edgeHover());
            case "widget/slider", "widget/slider_highlighted" -> {
                sliderX = x;
                sliderY = y;
                field(StyleShape.start(ctx, x, y, w, h, alpha), style, p, sprite.endsWith("d") ? p.edgeHover() : p.edge());
            }
            case "widget/slider_handle", "widget/slider_handle_highlighted" -> {
                boolean hover = sprite.endsWith("d");
                if (sliderY == y && sliderX < x) {
                    shape = StyleShape.start(ctx, sliderX, y, x - sliderX + w / 2, h, alpha);
                    // the text is on top of it
                    int filled = Styles.mix(p.accent(), p.accent() & 0xFFFFFF, 0.72f);
                    shape.round(1, 1, 1, 1, style.radius, 0, filled, filled, 0);
                }
                shape = StyleShape.start(ctx, x, y, w, h, alpha);
                if (style == Style.RETRO) button(shape, style, hover ? p.buttonHover() : p.button(), p.edge(), hover);
                else {
                    int color = hover ? Styles.mix(p.accent(), p.text(), 0.35f) : p.accent();
                    shape.round(2, 1, 2, 1, Math.min(style.radius, 2), 0, color, color, 0);
                }
            }
            case "widget/scroller" -> {
                int color = Styles.mix(p.solid(), p.text(), 0.55f);
                StyleShape.start(ctx, x, y, w, h, alpha).round(1, 0, 1, 0, Math.min(style.radius, 2), 0, color, color, 0);
            }
            case "widget/scroller_background" -> StyleShape.start(ctx, x, y, w, h, alpha).round(1, 0, 1, 0, Math.min(style.radius, 2), 0, p.field(), p.field(), 0);
            case "tooltip/background" -> {
                // the texture has a wide margin around the text
                shape = StyleShape.start(ctx, x + 8, y + 8, w - 16, h - 16, alpha);
                if (style == Style.RETRO) bevel(shape, 0xFF000000 | p.panel(), p.edge(), p.edgeOff());
                else shape.round(0, 0, 0, 0, Math.min(style.radius, 4), style.thickness, p.solid(), p.solid(), p.line());
            }
            case "tooltip/frame" -> {}
            default -> { return false; }
        }
        return true;
    }

    private static void button(StyleShape shape, Style style, int fill, int edge, boolean hover) {
        switch (style) {
            case RETRO -> bevel(shape, fill, hover ? edge : Styles.mix(fill, 0xFFFFFFFF, 0.75f), Styles.mix(fill, 0xFF000000, 0.6f));
            case CONTRAST -> shape.round(0, 0, 0, 0, 0, hover ? 2 : 1, fill, fill, edge);
            // brighter at the top, like light on an edge
            case GLASS -> shape.round(0, 0, 0, 0, style.radius, style.thickness, Styles.mix(fill, 0xFFFFFFFF, 0.14f), fill, edge);
            case NEON -> {
                shape.round(-2, -2, -2, -2, style.radius + 2, 1, 0, 0, edge & 0xFFFFFF | (hover ? 0x38000000 : 0x18000000));
                shape.round(-1, -1, -1, -1, style.radius + 1, 1, 0, 0, edge & 0xFFFFFF | (hover ? 0x70000000 : 0x34000000));
                shape.round(0, 0, 0, 0, style.radius, style.thickness, fill, fill, edge);
            }
            default -> shape.round(0, 0, 0, 0, style.radius, style.thickness, fill, fill, edge);
        }
    }

    private static void field(StyleShape shape, Style style, Style.Palette p, int edge) {
        if (style == Style.RETRO) bevel(shape, p.field(), Styles.mix(p.button(), 0xFF000000, 0.6f), Styles.mix(p.button(), 0xFFFFFFFF, 0.75f));
        else shape.round(0, 0, 0, 0, style.radius, style.thickness, p.field(), p.field(), edge);
    }

    private static void bevel(StyleShape shape, int fill, int topLeft, int bottomRight) {
        int w = shape.width, h = shape.height;
        shape.fill(0, 0, w, h, fill, fill);
        shape.fill(0, 0, w - 1, 1, topLeft, topLeft);
        shape.fill(0, 1, 1, h - 1, topLeft, topLeft);
        shape.fill(0, h - 1, w, h, bottomRight, bottomRight);
        shape.fill(w - 1, 0, w, h - 1, bottomRight, bottomRight);
    }

    static boolean texture(GuiGraphicsExtractor ctx, Style.Palette p, String texture, int x0, int x1, int y0, int y1) {
        switch (texture.replace("inworld_", "")) {
            case "textures/gui/menu_background.png" -> StyleShape.start(ctx, x0, y0, x1 - x0, y1 - y0, 255).fill(0, 0, x1 - x0, y1 - y0, p.back(), p.backBottom());
            case "textures/gui/menu_list_background.png" -> {}
            case "textures/gui/header_separator.png" -> StyleShape.start(ctx, x0, y0, x1 - x0, y1 - y0, 255).fill(0, y1 - y0 - 1, x1 - x0, y1 - y0, p.line(), p.line());
            case "textures/gui/footer_separator.png" -> StyleShape.start(ctx, x0, y0, x1 - x0, y1 - y0, 255).fill(0, 0, x1 - x0, 1, p.line(), p.line());
            default -> { return false; }
        }
        return true;
    }
}
