package com.paintedvoid.client.compat;

//? if <1.21.9 {
/*/^* The game has this itself from 1.21.9 on, and there that one is used. ^/
public record KeyEvent(int key, int scancode, int modifiers) implements InputWithModifiers {
    @Override public int input() { return key; }
}
*///?}
