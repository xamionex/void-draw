package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.compat.Images;
import com.paintedvoid.client.compat.SpecialModels.Piece;
import com.paintedvoid.client.compat.Textures;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Textures for things painted in 3D (worn armour, shields). The painting already is the texture, laid
 * out the way the game's model reads it, so it's used as-is: armour's top half is the outer layer
 * (helmet, chestplate, boots) and its bottom half the leggings.
 */
public final class ShapeTextures {
    private ShapeTextures() {}

    private static final int W = 64;
    /** What has been made already. */
    private static final Set<Identifier> TEXTURES = new HashSet<>();

    /** Worn-armour texture for this key, or null if it isn't painted. */
    public static Identifier armor(Identifier key, boolean leggings) {
        return leggings ? texture(key, "leggings", px -> region(px, 32, 32)) : texture(key, "outer", px -> region(px, 0, 32));
    }

    /** Same for babies, whose armour has a texture layout of its own. */
    public static Identifier babyArmor(Identifier key) {
        return texture(key, "baby", BabyArmor::texture);
    }

    /** The whole 64x64 painting as a texture, or null if it isn't painted. */
    public static Identifier full(Identifier key) {
        return texture(key, "full", px -> px);
    }

    /** The painting of a mob, or null if it isn't painted. */
    public static Identifier mob(Identifier key) {
        return ClientPaints.get(key) == null ? null : texture(key, "mob", ClientPaints.width(key), px -> px);
    }

    /** The painting of a chest, head and so on, laid out for its model, or null if it isn't painted. */
    static Identifier model(Block block, Piece piece) {
        Identifier key = PaintKeys.of(block);
        if (PaintKeys.isBedKey(key)) return full(key);
        return ClientPaints.get(key) == null ? null : texture(key, piece.name(), piece.texW(), px -> ModelShape.of(block).texture(px, piece));
    }

    private static int[] region(int[] px, int v0, int h) {
        return Arrays.copyOfRange(px, v0 * W, (v0 + h) * W);
    }

    private static Identifier texture(Identifier key, String part, UnaryOperator<int[]> pixels) {
        int[] px = ClientPaints.get(key);
        return px == null || px.length != PaintKeys.MAX_PIXELS ? null : texture(key, part, W, pixels);
    }

    private static synchronized Identifier texture(Identifier key, String part, int width, UnaryOperator<int[]> pixels) {
        int[] px = ClientPaints.get(key);
        Identifier id = id(key, part);
        if (TEXTURES.add(id)) {
            int[] out = pixels.apply(px);
            NativeImage img = new NativeImage(width, out.length / width, false);
            for (int i = 0; i < out.length; i++) Images.set(img, i % width, i / width, out[i]);
            Textures.add(id, img);
        }
        return id;
    }

    private static Identifier id(Identifier key, String part) {
        return Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "shape/" + key.getNamespace() + "/" + key.getPath() + "/" + part);
    }

    /** The painting changed, so its textures have to be made again. */
    static synchronized void forget(Identifier key) {
        Identifier all = id(key, "");
        TEXTURES.removeIf(id -> {
            if (!id.getPath().startsWith(all.getPath())) return false;
            Textures.remove(id);
            return true;
        });
    }

    public static synchronized void clear() {
        TEXTURES.forEach(Textures::remove);
        TEXTURES.clear();
    }
}
