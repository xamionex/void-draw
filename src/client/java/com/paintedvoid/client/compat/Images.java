package com.paintedvoid.client.compat;

import com.mojang.blaze3d.platform.NativeImage;
//? if >=1.21.2 {
import net.minecraft.util.ARGB;
//?} else
/*import net.minecraft.util.FastColor;*/

/** The pixels of pictures. Their colors are always 0xAARRGGBB here, which the game does the other way round in old versions. */
public final class Images {
    private Images() {}

    public static int get(NativeImage img, int x, int y) {
        //? if >=1.21.2 {
        return img.getPixel(x, y);
        //?} else {
        /*return swap(img.getPixelRGBA(x, y));
        *///?}
    }

    public static void set(NativeImage img, int x, int y, int color) {
        //? if >=1.21.2 {
        img.setPixel(x, y, color);
        //?} else {
        /*img.setPixelRGBA(x, y, swap(color));
        *///?}
    }

    //? if <1.21.2
    /*private static int swap(int color) { return color & 0xFF00FF00 | (color & 0xFF) << 16 | color >> 16 & 0xFF; }*/

    //? if >=1.21.2 {
    public static int multiply(int color, int tint) { return ARGB.multiply(color, tint); }
    //?} else
    /*public static int multiply(int color, int tint) { return FastColor.ARGB32.multiply(color, tint); }*/
}
