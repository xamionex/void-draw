package com.paintedvoid.client;

import com.paintedvoid.PaintOption;

/** Mixed into Block and Item so render code can check "is this painted yet?" with a field read. */
public interface PaintFlag {
    boolean paintedvoid$isPainted();
    void paintedvoid$setPainted(boolean painted);

    static boolean painted(Object blockOrItem) {
        return ((PaintFlag) blockOrItem).paintedvoid$isPainted();
    }

    /** Does it look like anything? Unpainted things do if the host chose to show them with their normal look. */
    static boolean visible(Object blockOrItem) {
        return painted(blockOrItem) || !ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS);
    }
}
