package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.mixin.SpriteContentsAccessor;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.MipmapHelper;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Client copy of every painting, plus the bits that push them onto the GPU. */
public final class ClientPaints {
    private static final Map<Identifier, int[]> PAINTS = new ConcurrentHashMap<>();
    private static final Map<Identifier, String> PAINTERS = new ConcurrentHashMap<>();
    private static Map<Identifier, List<Object>> owners; // key -> blocks/items using it
    private static volatile boolean chunksDirty;
    public static volatile int atlasMipLevel = 4;

    private ClientPaints() {}

    private static Map<Identifier, List<Object>> owners() {
        if (owners == null) {
            Map<Identifier, List<Object>> m = new HashMap<>();
            for (Block b : Registries.BLOCK) m.computeIfAbsent(PaintKeys.of(b), k -> new ArrayList<>()).add(b);
            for (Item i : Registries.ITEM) {
                Identifier k = PaintKeys.of(i);
                if (k != null) m.computeIfAbsent(k, x -> new ArrayList<>()).add(i);
            }
            owners = m;
        }
        return owners;
    }

    public static int[] get(Identifier key) { return PAINTS.get(key); }
    public static String painter(Identifier key) { return PAINTERS.get(key); }
    public static int count() { return PAINTS.size(); }

    /** Called on the render thread when the server tells us about a painting. */
    public static void accept(Identifier key, int[] pixels, String painter) {
        if (pixels.length != PaintKeys.pixels(key)) return;
        PAINTS.put(key, pixels);
        if (!painter.isEmpty()) PAINTERS.put(key, painter);
        upload(key, pixels);
        for (Object o : owners().getOrDefault(key, List.of())) ((PaintFlag) o).paintedvoid$setPainted(true);
        chunksDirty = true;
    }

    /** Leaving a world: forget everything, the void returns. */
    public static void clear() {
        ShapeTextures.clear();
        PAINTS.clear();
        PAINTERS.clear();
        for (Block b : Registries.BLOCK) ((PaintFlag) b).paintedvoid$setPainted(false);
        for (Item i : Registries.ITEM) ((PaintFlag) i).paintedvoid$setPainted(false);
        chunksDirty = true;
    }

    private static int ticks;

    public static void tick(MinecraftClient client) {
        ticks++;
        animateLiquids(client);
        if (chunksDirty && client.worldRenderer != null) {
            chunksDirty = false;
            if (client.world != null) client.worldRenderer.reload();
        }
    }

    /** Ticks per pixel of movement: water drifts gently, lava oozes slower. */
    private static final int WATER_SPEED = 5, LAVA_SPEED = 12;

    /** Painted water and lava slowly slide along, a pixel at a time, looping every 16 pixels. */
    private static void animateLiquids(MinecraftClient client) {
        if (client.world == null || client.isPaused()) return;
        for (Identifier key : PAINTS.keySet()) {
            if (!PaintKeys.isLiquid(key)) continue;
            int speed = key.getPath().contains("lava") ? LAVA_SPEED : WATER_SPEED;
            if (ticks % speed != 0) continue;
            int shift = (ticks / speed) % PaintKeys.imageHeight(key);
            upload(key, shift);
        }
    }

    /** Fill a freshly created atlas image for this key (used when the atlas is (re)built). */
    public static void fillImage(Identifier key, NativeImage img) {
        fillImage(key, img, 0);
    }

    /** Same, with the picture moved down by {@code shift} pixels (wrapping round), for liquids. */
    private static void fillImage(Identifier key, NativeImage img, int shift) {
        int[] px = PAINTS.get(key);
        int w = PaintKeys.imageWidth(key), h = PaintKeys.imageHeight(key);
        int[] image = px == null ? null : PaintKeys.toImage(key, px);
        for (int y = 0; y < h; y++) {
            int sy = Math.floorMod(y - shift, h);
            for (int x = 0; x < w; x++)
                img.setColorArgb(x, y, image == null ? 0 : image[sy * w + x]);
        }
    }

    /** Write new pixels straight into the block atlas on the GPU. */
    private static void upload(Identifier key, int[] pixels) {
        upload(key, 0);
    }

    private static void upload(Identifier key, int shift) {
        MinecraftClient mc = MinecraftClient.getInstance();
        SpriteAtlasTexture atlas = (SpriteAtlasTexture) mc.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        Sprite sprite = atlas.getSprite(PaintKeys.spriteId(key));
        if (sprite == null || !sprite.getContents().getId().equals(PaintKeys.spriteId(key))) return;
        SpriteContentsAccessor acc = (SpriteContentsAccessor) sprite.getContents();
        NativeImage base = acc.paintedvoid$getImage();
        fillImage(key, base, shift);
        NativeImage[] old = acc.paintedvoid$getMipmaps();
        NativeImage[] levels = MipmapHelper.getMipmapLevelsImages(new NativeImage[]{base}, atlasMipLevel);
        for (int i = 1; i < old.length; i++) if (old[i] != base) old[i].close();
        acc.paintedvoid$setMipmaps(levels);
        sprite.upload(atlas.getGlTexture());
    }
}
