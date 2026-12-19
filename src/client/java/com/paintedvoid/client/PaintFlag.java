package com.paintedvoid.client;

/** Mixed into Block and Item so render code can check "is this painted yet?" with a field read. */
public interface PaintFlag {
    boolean paintedvoid$isPainted();
    void paintedvoid$setPainted(boolean painted);

    static boolean painted(Object blockOrItem) {
        return ((PaintFlag) blockOrItem).paintedvoid$isPainted();
    }
}
