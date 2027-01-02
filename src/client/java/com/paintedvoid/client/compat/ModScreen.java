package com.paintedvoid.client.compat;

//? if <1.21.11
/*import net.minecraft.client.Minecraft;*/
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
//? if <1.21.9 {
/*import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
*///?}
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** All of our screens. Drawing goes through draw(), and the mouse and keys come in like in the newest Minecraft. */
public abstract class ModScreen extends Screen {
    protected ModScreen(Component title) {
        super(title);
        //? if <1.21.11 {
        /*// these only come with the first init() there
        minecraft = Minecraft.getInstance();
        font = minecraft.font;
        *///?}
    }

    /** Without an own version it's only the background and the widgets, which have to come first. */
    protected void draw(Graphics ctx) {
        //? if >=26.4 {
        super.extractRenderState(ctx.vanilla());
        //?} else if >=26.1 {
        /*super.extractRenderState(ctx.vanilla(), ctx.mouseX(), ctx.mouseY(), ctx.delta);
        *///?} else {
        /*super.render(ctx.vanilla(), ctx.mouseX(), ctx.mouseY(), ctx.delta);
        *///?}
    }

    //? if >=26.4 {
    @Override
    public final void extractRenderState(GuiGraphicsExtractor ctx) { draw(new Graphics(ctx)); }
    //?} else if >=26.1 {
    /*@Override
    public final void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) { draw(new Graphics(ctx, mouseX, mouseY, delta)); }
    *///?} else {
    /*@Override
    public final void render(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        draw(new Graphics(ctx, mouseX, mouseY, delta));
        Quads.drawWaiting();
    }
    *///?}

    //? if <1.21.9 {
    /*private long lastClick;
    private int lastButton = -1;

    @Override
    public final boolean mouseClicked(double x, double y, int button) {
        long now = Util.getMillis();
        boolean handled = mouseClicked(new MouseButtonEvent(x, y, button, Input.modifiers()), lastButton == button && now - lastClick < 250);
        if (handled) {
            lastClick = now;
            lastButton = button;
        }
        return handled;
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return super.mouseClicked(event.x(), event.y(), event.button()); }

    @Override
    public final boolean mouseReleased(double x, double y, int button) { return mouseReleased(new MouseButtonEvent(x, y, button, Input.modifiers())); }

    public boolean mouseReleased(MouseButtonEvent event) { return super.mouseReleased(event.x(), event.y(), event.button()); }

    @Override
    public final boolean mouseDragged(double x, double y, int button, double dx, double dy) { return mouseDragged(new MouseButtonEvent(x, y, button, Input.modifiers()), dx, dy); }

    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return super.mouseDragged(event.x(), event.y(), event.button(), dx, dy); }

    @Override
    public final boolean keyPressed(int key, int scancode, int modifiers) { return keyPressed(new KeyEvent(key, scancode, modifiers)); }

    public boolean keyPressed(KeyEvent event) { return super.keyPressed(event.key(), event.scancode(), event.modifiers()); }
    *///?}
}
