package com.paintedvoid.client.compat;

import com.paintedvoid.client.mixin.StyleTooltipAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=26.4
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
//? if >=1.21.6 <26.4
/*import net.minecraft.client.renderer.RenderPipelines;*/
//? if >=1.21.2 <1.21.6
/*import net.minecraft.client.renderer.RenderType;*/
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * What our screens draw with. The methods have the names of the newest Minecraft, where this only passes everything on.
 * In older versions it also knows where the mouse is, which the game gives to every method separately there.
 */
public final class Graphics {
    /** Above everything that can be in the layer below it, like items. Only used by versions where the GUI has a depth. */
    private static final int LAYER = 300;

    private final GuiGraphicsExtractor vanilla;
    //? if <26.4 {
    /*private final int mouseX, mouseY;
    final float delta;
    private boolean withoutMouse;
    *///?}

    //? if >=26.4 {
    public Graphics(GuiGraphicsExtractor vanilla) { this.vanilla = vanilla; }
    //?} else {
    /*public Graphics(GuiGraphicsExtractor vanilla, int mouseX, int mouseY, float delta) {
        this.vanilla = vanilla;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.delta = delta;
    }
    *///?}

    /** The game's own one. */
    public GuiGraphicsExtractor vanilla() {
        //? if <1.21.6
        /*Quads.drawWaiting();*/
        return vanilla;
    }

    // ------------------------------------------------------------------ the mouse

    public int mouseX() {
        //? if >=26.4 {
        return vanilla.mouseX();
        //?} else {
        /*return withoutMouse ? -1 : mouseX;
        *///?}
    }

    public int mouseY() {
        //? if >=26.4 {
        return vanilla.mouseY();
        //?} else {
        /*return withoutMouse ? -1 : mouseY;
        *///?}
    }

    /** For what's below something else, so that nothing there lights up. */
    public void extractWithoutMouse(Runnable drawing) {
        //? if >=26.4 {
        vanilla().extractWithoutMouse(drawing);
        //?} else {
        /*boolean before = withoutMouse;
        withoutMouse = true;
        try {
            drawing.run();
        } finally {
            withoutMouse = before;
        }
        *///?}
    }

    // ------------------------------------------------------------------ where it's drawn

    public int guiWidth() { return vanilla.guiWidth(); }

    public int guiHeight() { return vanilla.guiHeight(); }

    /** Everything after this is on top of everything before it. */
    public void nextStratum() {
        //? if >=1.21.6 {
        vanilla().nextStratum();
        //?} else {
        /*vanilla().pose().translate(0, 0, LAYER);
        *///?}
    }

    public void enableScissor(int x0, int y0, int x1, int y1) { vanilla().enableScissor(x0, y0, x1, y1); }

    public void disableScissor() { vanilla().disableScissor(); }

    public void push() {
        //? if >=1.21.6 {
        vanilla().pose().pushMatrix();
        //?} else {
        /*vanilla().pose().pushPose();
        *///?}
    }

    public void pop() {
        //? if >=1.21.6 {
        vanilla().pose().popMatrix();
        //?} else {
        /*vanilla().pose().popPose();
        *///?}
    }

    public void translate(float x, float y) {
        //? if >=1.21.6 {
        vanilla().pose().translate(x, y);
        //?} else {
        /*vanilla().pose().translate(x, y, 0);
        *///?}
    }

    public void scale(float x, float y) {
        //? if >=1.21.6 {
        vanilla().pose().scale(x, y);
        //?} else {
        /*vanilla().pose().scale(x, y, 1);
        *///?}
    }

    // ------------------------------------------------------------------ shapes and pictures

    public void fill(int x0, int y0, int x1, int y1, int color) { vanilla().fill(x0, y0, x1, y1, color); }

    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) { vanilla().fillGradient(x0, y0, x1, y1, top, bottom); }

    public void outline(int x, int y, int width, int height, int color) {
        fill(x, y, x + width, y + 1, color);
        fill(x, y + height - 1, x + width, y + height, color);
        fill(x, y + 1, x + 1, y + height - 1, color);
        fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** One of the small pictures of the GUI. */
    public void sprite(Identifier sprite, int x, int y, int width, int height) {
        //? if >=26.4 {
        vanilla().blitSprite(GuiPipeline.TEXTURED, sprite, x, y, width, height);
        //?} else if >=1.21.6 {
        /*vanilla().blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
        *///?} else if >=1.21.2 {
        /*vanilla().blitSprite(RenderType::guiTextured, sprite, x, y, width, height);
        *///?} else {
        /*vanilla().blitSprite(sprite, x, y, width, height);
        *///?}
    }

    /** The box that the game has around tooltips, a bit larger than this on every side. */
    public void tooltipBackground(int x, int y, int width, int height) {
        //? if >=26.1 {
        TooltipRenderUtil.extractTooltipBackground(vanilla(), x, y, width, height, null);
        //?} else if >=1.21.6 {
        /*TooltipRenderUtil.renderTooltipBackground(vanilla(), x, y, width, height, null);
        *///?} else if >=1.21.2 {
        /*TooltipRenderUtil.renderTooltipBackground(vanilla(), x, y, width, height, 0, null);
        *///?} else {
        /*TooltipRenderUtil.renderTooltipBackground(vanilla(), x, y, width, height, 0);
        *///?}
    }

    /** A button, text field and so on that isn't drawn by the screen itself. */
    public void widget(Renderable widget) {
        //? if >=26.4 {
        widget.extractRenderState(vanilla());
        //?} else if >=26.1 {
        /*widget.extractRenderState(vanilla(), mouseX(), mouseY(), delta);
        *///?} else {
        /*widget.render(vanilla(), mouseX(), mouseY(), delta);
        *///?}
    }

    // ------------------------------------------------------------------ text

    public void text(Font font, Component text, int x, int y, int color) { text(font, text, x, y, color, true); }

    public void text(Font font, String text, int x, int y, int color) { text(font, text, x, y, color, true); }

    public void text(Font font, FormattedCharSequence text, int x, int y, int color) { text(font, text, x, y, color, true); }

    public void text(Font font, Component text, int x, int y, int color, boolean shadow) { text(font, text.getVisualOrderText(), x, y, color, shadow); }

    public void text(Font font, String text, int x, int y, int color, boolean shadow) {
        //? if >=26.1 {
        vanilla().text(font, text, x, y, color, shadow);
        //?} else {
        /*vanilla().drawString(font, text, x, y, color, shadow);
        *///?}
    }

    public void text(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        //? if >=26.1 {
        vanilla().text(font, text, x, y, color, shadow);
        //?} else {
        /*vanilla().drawString(font, text, x, y, color, shadow);
        *///?}
    }

    public void centeredText(Font font, String text, int x, int y, int color) { text(font, text, x - font.width(text) / 2, y, color); }

    public void centeredText(Font font, Component text, int x, int y, int color) { centeredText(font, text.getVisualOrderText(), x, y, color); }

    public void centeredText(Font font, FormattedCharSequence text, int x, int y, int color) { text(font, text, x - font.width(text) / 2, y, color); }

    // ------------------------------------------------------------------ tooltips, which come on top of everything at the end

    public void setTooltipForNextFrame(Font font, Component text, int x, int y) { setTooltipForNextFrame(font, List.of(text.getVisualOrderText()), x, y); }

    public void setComponentTooltipForNextFrame(Font font, List<Component> lines, int x, int y) { setTooltipForNextFrame(font, lines.stream().map(Component::getVisualOrderText).toList(), x, y); }

    /** Before 1.21.6 it's always at the mouse. */
    public void setTooltipForNextFrame(Font font, List<FormattedCharSequence> lines, int x, int y) {
        //? if >=1.21.6 {
        vanilla().setTooltipForNextFrame(font, lines, x, y);
        //?} else {
        /*if (Minecraft.getInstance().screen != null) Minecraft.getInstance().screen.setTooltipForNextRenderPass(lines);
        *///?}
    }

    public void clearTooltip() {
        //? if >=1.21.6 {
        ((StyleTooltipAccessor) vanilla()).paintedvoid$setTooltip(null);
        //?} else {
        /*if (Minecraft.getInstance().screen != null) ((StyleTooltipAccessor) Minecraft.getInstance().screen).paintedvoid$clearTooltip();
        *///?}
    }
}
