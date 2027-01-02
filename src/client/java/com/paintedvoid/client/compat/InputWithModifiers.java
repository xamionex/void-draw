package com.paintedvoid.client.compat;

//? if <1.21.9 {
/*import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/^* The game has this itself from 1.21.9 on, and there that one is used. ^/
public interface InputWithModifiers {
    /^* Command on a Mac. ^/
    int CONTROL = Minecraft.ON_OSX ? 8 : 2;

    int input();

    int modifiers();

    default boolean isSelection() { return isConfirmation() || input() == InputConstants.KEY_SPACE; }

    default boolean isConfirmation() { return input() == InputConstants.KEY_RETURN || input() == InputConstants.KEY_NUMPADENTER; }

    default boolean isEscape() { return input() == InputConstants.KEY_ESCAPE; }

    default boolean isLeft() { return input() == InputConstants.KEY_LEFT; }

    default boolean isRight() { return input() == InputConstants.KEY_RIGHT; }

    default boolean isUp() { return input() == InputConstants.KEY_UP; }

    default boolean isDown() { return input() == InputConstants.KEY_DOWN; }

    default boolean hasShiftDown() { return (modifiers() & 1) != 0; }

    default boolean hasAltDown() { return (modifiers() & 4) != 0; }

    default boolean hasControlDown() { return (modifiers() & CONTROL) != 0; }

    private boolean only(int key) { return input() == key && hasControlDown() && !hasShiftDown() && !hasAltDown(); }

    default boolean isSelectAll() { return only(InputConstants.KEY_A); }

    default boolean isCopy() { return only(InputConstants.KEY_C); }

    default boolean isPaste() { return only(InputConstants.KEY_V); }

    default boolean isCut() { return only(InputConstants.KEY_X); }
}
*///?}
