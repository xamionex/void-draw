package com.paintedvoid.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
//? if >=1.21.9
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
//? if <1.21.9
/*import net.minecraft.client.gui.screens.Screen;*/
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//? if >=1.21.9
import net.minecraft.client.input.MouseButtonInfo;
//? if <26.3
/*import org.lwjgl.glfw.GLFW;*/

/** What the events of the mouse and keys can't tell themselves in every version. */
public final class Input {
    private Input() {}

    public static boolean isLeft(MouseButtonEvent event) { return event.button() == InputConstants.MOUSE_BUTTON_LEFT; }

    public static boolean isRight(MouseButtonEvent event) { return event.button() == InputConstants.MOUSE_BUTTON_RIGHT; }

    /** For tests. */
    public static MouseButtonEvent leftClick(double x, double y) {
        //? if >=1.21.9 {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        //?} else {
        /*return new MouseButtonEvent(x, y, InputConstants.MOUSE_BUTTON_LEFT, 0);
        *///?}
    }

    /** Or Command on a Mac. */
    public static boolean hasControl(InputWithModifiers event) {
        //? if >=1.21.11 {
        return event.hasControlDownWithQuirk();
        //?} else {
        /*return event.hasControlDown();
        *///?}
    }

    /** @param letter small, and as it's written on the keyboard, which isn't the same key everywhere */
    public static boolean isShortcut(KeyEvent event, char letter) {
        return hasControl(event) && letter(event) == letter;
    }

    /** Small, and as it's written on the keyboard. Something else if it isn't a letter. On a keyboard with another alphabet, it's the one that an English keyboard has there. */
    public static char letter(KeyEvent event) {
        //? if >=26.3 {
        int key = event.shortcutKey();
        return key >= 'a' && key <= 'z' ? (char) key : 0; // others can be too big for a char
        //?} else {
        /*String name = GLFW.glfwGetKeyName(event.key(), event.scancode());
        boolean isLatin = name != null && name.length() == 1 && name.charAt(0) < 128;
        return Character.toLowerCase(isLatin ? name.charAt(0) : (char) event.key());
        *///?}
    }

    public static InputConstants.Key key(KeyEvent event) {
        //? if >=1.21.9 {
        return InputConstants.getKey(event);
        //?} else {
        /*return InputConstants.getKey(event.key(), event.scancode());
        *///?}
    }

    // ------------------------------------------------------------------ what's held right now

    public static boolean isShiftHeld() {
        //? if >=1.21.9 {
        return Minecraft.getInstance().hasShiftDown();
        //?} else {
        /*return Screen.hasShiftDown();
        *///?}
    }

    /** Up to 1.21.10, the game takes Command instead on a Mac. */
    public static boolean isControlHeld() {
        //? if >=1.21.9 {
        return Minecraft.getInstance().hasControlDown();
        //?} else {
        /*return Screen.hasControlDown();
        *///?}
    }

    // ------------------------------------------------------------------ for widgets that the screen doesn't know

    public static boolean click(GuiEventListener widget, MouseButtonEvent event, boolean doubleClick) {
        //? if >=1.21.9 {
        return widget.mouseClicked(event, doubleClick);
        //?} else {
        /*return widget.mouseClicked(event.x(), event.y(), event.button());
        *///?}
    }

    public static boolean press(GuiEventListener widget, KeyEvent event) {
        //? if >=1.21.9 {
        return widget.keyPressed(event);
        //?} else {
        /*return widget.keyPressed(event.key(), event.scancode(), event.modifiers());
        *///?}
    }

    //? if <1.21.9 {
    /*/^* What's held right now, in the same way as the events of keys have it. ^/
    static int modifiers() { return (Screen.hasShiftDown() ? 1 : 0) | (Screen.hasControlDown() ? InputWithModifiers.CONTROL : 0) | (Screen.hasAltDown() ? 4 : 0); }
    *///?}
}
