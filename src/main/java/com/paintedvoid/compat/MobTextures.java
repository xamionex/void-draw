package com.paintedvoid.compat;

import com.paintedvoid.PaintKeys;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Set;

/**
 * The textures of some mobs are laid out differently in newer versions, and worlds can be opened in newer versions.
 * Their old paintings are changed if that's possible. The others would only be a mess, so they're left out, and these mobs can be painted again.
 */
public final class MobTextures {
    private MobTextures() {}

    private static final String BABY = "mob_baby", SMALL = "mob_small";

    /** In 26.1, most babies got textures of their own. Before that they look like small adults, and their paintings have another name in files. */
    //? if >=26.1 {
    private static final String BABY_FILE = BABY, OTHER_BABY_FILE = SMALL;
    //?} else
    /*private static final String BABY_FILE = SMALL, OTHER_BABY_FILE = BABY;*/

    /** These are the same in all versions. */
    private static final Set<String> SAME_BABIES = Set.of("happy_ghast", "nautilus", "wandering_trader");

    private static boolean isVanilla(String namespace) { return namespace.equals(Identifier.DEFAULT_NAMESPACE); }

    /** @return the path of any key as it's called in files */
    public static String toFile(Identifier key) {
        String path = key.getPath();
        return isVanilla(key.getNamespace()) && path.startsWith(BABY) ? BABY_FILE + path.substring(BABY.length()) : path;
    }

    /** @return the path of a key in files of other versions whose painting still fits, or null if it isn't different */
    public static @Nullable String toOtherFile(Identifier key) {
        String path = key.getPath();
        return isVanilla(key.getNamespace()) && path.startsWith(BABY) && SAME_BABIES.contains(path.substring(path.indexOf('/') + 1)) ? OTHER_BABY_FILE + path.substring(BABY.length()) : null;
    }

    /** @return the path of a key, or null if the painting doesn't fit in this version */
    public static @Nullable String fromFile(String namespace, String path) {
        if (!isVanilla(namespace)) return path;
        if (path.startsWith(BABY_FILE)) return BABY + path.substring(BABY_FILE.length());
        if (!path.startsWith(OTHER_BABY_FILE)) return path;
        return SAME_BABIES.contains(path.substring(path.indexOf('/') + 1)) ? BABY + path.substring(OTHER_BABY_FILE.length()) : null;
    }

    /** @param pixels a painting of a mob @return the same if it fits, or null if it can't be used any more */
    public static int @Nullable [] update(Identifier key, int[] pixels, int width) {
        if (!isVanilla(key.getNamespace()) || PaintKeys.isMobLayer(key) || width != 64 || pixels.length != 64 * 32) return pixels;
        return switch (key.getPath().substring(key.getPath().indexOf('/') + 1)) {
            //? if >=1.21.5 {
            case "pig" -> Arrays.copyOf(pixels, 64 * 64);
            case "cow", "mooshroom" -> withMouth(pixels);
            //?}
            //? if >=1.21.4
            case "magma_cube" -> null;
            //? if >=26.1
            case "rabbit" -> null;
            default -> pixels;
        };
    }

    //? if >=1.21.5 {
    /** The mouth of cows is a box in front of their face now. It gets the 6x3 pixels that were there before. */
    private static int[] withMouth(int[] old) {
        int[] out = Arrays.copyOf(old, 64 * 64);
        for (int y = 0; y < 3; y++) {
            System.arraycopy(old, (11 + y) * 64 + 7, out, (34 + y) * 64 + 2, 6);
            out[(34 + y) * 64 + 1] = old[(11 + y) * 64 + 7];
            out[(34 + y) * 64 + 8] = old[(11 + y) * 64 + 12];
        }
        System.arraycopy(old, 11 * 64 + 7, out, 33 * 64 + 2, 6); // its top
        System.arraycopy(old, 13 * 64 + 7, out, 33 * 64 + 8, 6); // and its bottom
        return out;
    }
    //?}
}
