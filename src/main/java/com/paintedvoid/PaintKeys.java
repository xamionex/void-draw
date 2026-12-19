package com.paintedvoid;

import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.*;

/**
 * Every paintable "thing" has a key. Blocks use their own id (wall variants share the id of
 * their item's block, e.g. wall_torch -> torch). Block items share the key of their block, so the
 * texture you paint for a block is also what the item looks like. Other items use "ns:item/path".
 */
public final class PaintKeys {
    public static final int SIZE = 16;
    public static final int PIXELS = SIZE * SIZE;

    private PaintKeys() {}

    public static Identifier of(Block block) {
        Item item = block.asItem();
        if (item instanceof BlockItem bi && bi.getBlock() != block && item != Items.AIR) {
            block = bi.getBlock();
        }
        return Registries.BLOCK.getId(block);
    }

    /** @return the key, or null for air */
    public static Identifier of(Item item) {
        if (item == Items.AIR) return null;
        if (item instanceof BlockItem bi) return of(bi.getBlock());
        Identifier id = Registries.ITEM.getId(item);
        return Identifier.of(id.getNamespace(), "item/" + id.getPath());
    }

    /** Face order matches Direction: down, up, north, south, west, east. */
    public static final String[] FACE_NAMES = {"Bottom", "Top", "North", "South", "West", "East"};

    /** Blocks get one painting per face; items and fluids get a single painting. */
    public static int faces(Identifier key) {
        if (isItemKey(key)) return 1;
        if (isLiquid(key)) return 1;
        return 6;
    }

    /** Water, lava and any modded liquid block. */
    public static boolean isLiquid(Identifier key) {
        return !isItemKey(key) && Registries.BLOCK.get(key) instanceof net.minecraft.block.FluidBlock;
    }

    public static int pixels(Identifier key) {
        return faces(key) * PIXELS;
    }

    /** Six faces are stored as a 3x2 grid of 16x16 tiles (in the atlas and in saved PNGs). */
    public static int imageWidth(Identifier key) { return faces(key) == 1 ? SIZE : SIZE * 3; }
    public static int imageHeight(Identifier key) { return faces(key) == 1 ? SIZE : SIZE * 2; }

    public static int tileX(int face) { return (face % 3) * SIZE; }
    public static int tileY(int face) { return (face / 3) * SIZE; }

    /** Face-major pixel array (face * 256 + y * 16 + x) -> row-major image of imageWidth x imageHeight. */
    public static int[] toImage(Identifier key, int[] px) {
        int w = imageWidth(key), h = imageHeight(key);
        int[] img = new int[w * h];
        for (int f = 0; f < faces(key); f++)
            for (int y = 0; y < SIZE; y++)
                for (int x = 0; x < SIZE; x++)
                    img[(tileY(f) + y) * w + tileX(f) + x] = px[f * PIXELS + y * SIZE + x];
        return img;
    }

    public static int[] fromImage(Identifier key, int[] img) {
        int w = imageWidth(key);
        int[] px = new int[pixels(key)];
        for (int f = 0; f < faces(key); f++)
            for (int y = 0; y < SIZE; y++)
                for (int x = 0; x < SIZE; x++)
                    px[f * PIXELS + y * SIZE + x] = img[(tileY(f) + y) * w + tileX(f) + x];
        return px;
    }

    public static boolean isItemKey(Identifier key) {
        return key.getPath().startsWith("item/");
    }

    /** Sprite id inside the block atlas that holds the painting for this key. */
    public static Identifier spriteId(Identifier key) {
        return Identifier.of(PaintedVoid.MOD_ID, "paint/" + key.getNamespace() + "/" + key.getPath());
    }

    /** All keys that can ever be painted, in a stable order. */
    public static Set<Identifier> allKeys() {
        Set<Identifier> keys = new LinkedHashSet<>();
        for (Block b : Registries.BLOCK) {
            if (!b.getDefaultState().isAir()) keys.add(of(b));
        }
        for (Item i : Registries.ITEM) {
            Identifier k = of(i);
            if (k != null) keys.add(k);
        }
        return keys;
    }

    /** Human readable name for the paint screen. */
    public static net.minecraft.text.Text displayName(Identifier key) {
        if (isItemKey(key)) {
            Identifier itemId = Identifier.of(key.getNamespace(), key.getPath().substring(5));
            return Registries.ITEM.get(itemId).getName();
        }
        return Registries.BLOCK.get(key).getName();
    }
}
