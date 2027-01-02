package com.paintedvoid.test.compat;

/** Tests don't have to wait 50 ms for every tick. With this, every frame is a tick, and the server of the same game keeps up with it. */
public final class Speed {
    private Speed() {}

    /** Turned off by tests where a second has to stay a second, because they have sound or play together with another process. */
    public static volatile boolean fast = true;
}
