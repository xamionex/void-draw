package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Textures for things painted in 3D (worn armour, shields). The painting already is the texture, laid
 * out the way the game's model reads it, so it's used as-is: armour's top half is the outer layer
 * (helmet, chestplate, boots) and its bottom half the leggings.
 */
public final class ShapeTextures {
    private ShapeTextures() {}

    private static final int W = 64;
    private static final Map<Identifier, TextureResources> TEXTURES = new HashMap<>();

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

    private static int[] region(int[] px, int v0, int h) {
        return Arrays.copyOfRange(px, v0 * W, (v0 + h) * W);
    }

    private static synchronized Identifier texture(Identifier key, String part, UnaryOperator<int[]> pixels) {
        int[] px = ClientPaints.get(key);
        if (px == null || px.length != PaintKeys.MAX_PIXELS) return null;
        Identifier id = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "shape/" + key.getNamespace() + "/" + key.getPath() + "_" + part);
        TEXTURES.computeIfAbsent(id, k -> {
            int[] out = pixels.apply(px);
            try (NativeImage img = new NativeImage(W, out.length / W, false)) {
                for (int i = 0; i < out.length; i++) img.setPixel(i % W, i / W, out[i]);
                TextureResources texture = TextureResources.from2dImage(id::toString, img);
                Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
                return texture;
            }
        });
        return id;
    }

    public static synchronized void clear() {
        var tm = Minecraft.getInstance().getTextureManager();
        TEXTURES.forEach((id, texture) -> {
            tm.release(id);
            texture.close();
        });
        TEXTURES.clear();
    }
}
