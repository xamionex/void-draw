package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Client copy of every painting, plus the bits that push them onto the GPU. */
public final class ClientPaints {
    private static final Map<Identifier, int[]> PAINTS = new ConcurrentHashMap<>();
    private static final Map<Identifier, String> PAINTERS = new ConcurrentHashMap<>();
    /** How wide the paintings of mobs are. */
    private static final Map<Identifier, Integer> WIDTHS = new ConcurrentHashMap<>();
    private static Map<Identifier, List<Object>> owners; // key -> blocks/items using it
    private static volatile boolean chunksDirty;
    private static boolean updatingChunks;

    private ClientPaints() {}

    private static Map<Identifier, List<Object>> owners() {
        if (owners == null) {
            Map<Identifier, List<Object>> m = new HashMap<>();
            for (Block b : BuiltInRegistries.BLOCK) m.computeIfAbsent(PaintKeys.of(b), k -> new ArrayList<>()).add(b);
            for (Item i : BuiltInRegistries.ITEM) {
                Identifier k = PaintKeys.of(i);
                if (k == null) continue;
                m.computeIfAbsent(k, x -> new ArrayList<>()).add(i);
                Identifier top = PaintKeys.topOf(k);
                if (top != null) m.computeIfAbsent(top, x -> new ArrayList<>()).add(i);
            }
            owners = m;
        }
        return owners;
    }

    public static int[] get(Identifier key) { return PAINTS.get(key); }

    /** The painting that an item has. Like in the normal game, tall plants look like their top. */
    public static Identifier keyOf(Item item) {
        Identifier key = PaintKeys.of(item), top = key == null ? null : PaintKeys.topOf(key);
        return top != null && PAINTS.containsKey(top) ? top : key;
    }

    /** The painting of a worn piece of armour. In worlds from before 2.4.0 that can be the one of the whole set. */
    public static Identifier armorKey(Identifier set, ItemStack stack) {
        Identifier piece = PaintKeys.armorOf(stack);
        return piece != null && PAINTS.containsKey(piece) && PaintKeys.armorSet(piece).equals(set) ? piece : set;
    }

    /** Servers with an older version only know one painting for both halves of doors and tall plants. */
    static boolean separateHalves() { return ClientPlayNetworking.canSend(Payloads.Halves.ID); }

    /** Servers with an older version can't save what mobs wear. */
    static boolean knowsMobLayers() { return ClientPlayNetworking.canSend(Payloads.SubmitLayer.ID); }

    public static String painter(Identifier key) { return PAINTERS.get(key); }
    public static int width(Identifier key) { return WIDTHS.getOrDefault(key, 0); }
    public static int count() { return PAINTS.size(); }

    /** Called on the render thread when the server tells us about a painting. */
    public static void accept(Identifier key, int width, int[] pixels, String painter) {
        if (!PaintKeys.isRightSize(key, pixels.length, width)) return;
        if (PaintKeys.isMobKey(key)) WIDTHS.put(key, width);
        PAINTS.put(key, pixels);
        if (!painter.isEmpty()) PAINTERS.put(key, painter);
        ShapeTextures.forget(key);
        PaintedItems.clearCache();
        PaintHistory.add(key, width, pixels);
        if (PaintKeys.isMobKey(key)) return;
        upload(key, pixels, 0);
        for (Object o : owners().getOrDefault(key, List.of())) ((PaintFlag) o).paintedvoid$setPainted(true);
        chunksDirty = true;
    }

    /** Joining a world: forget everything from the one before, the void returns. */
    public static void clear() {
        ShapeTextures.clear();
        PaintedItems.clearCache();
        PAINTS.clear();
        PaintHistory.clear();
        WIDTHS.clear();
        ClientOptions.reset();
        PAINTERS.clear();
        for (Block b : BuiltInRegistries.BLOCK) ((PaintFlag) b).paintedvoid$setPainted(false);
        for (Item i : BuiltInRegistries.ITEM) ((PaintFlag) i).paintedvoid$setPainted(false);
    }

    /** The host chose to hide unpainted blocks, or to show them. */
    static void onHidingChanged() {
        PaintedItems.clearCache();
        uploadNormalLiquids();
        chunksDirty = true;
    }

    /** Liquids always use the texture of their painting, so without one they need their normal look there. */
    private static void uploadNormalLiquids() {
        if (ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS)) return;
        uploadNormalLiquid(Blocks.WATER, "water_still", OriginalTexture.WATER);
        uploadNormalLiquid(Blocks.LAVA, "lava_still", -1);
    }

    private static void uploadNormalLiquid(Block liquid, String texture, int tint) {
        Identifier key = PaintKeys.of(liquid);
        if (PAINTS.containsKey(key)) return;
        Identifier file = Identifier.withDefaultNamespace("textures/block/" + texture + ".png");
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).open(); NativeImage img = NativeImage.read(in)) {
            int[] px = new int[PaintKeys.PIXELS];
            int scale = Math.max(1, img.getWidth() / PaintKeys.SIZE); // the animation continues below the first frame
            for (int i = 0; i < px.length; i++)
                px[i] = ARGB.multiply(img.getPixel(i % PaintKeys.SIZE * scale, i / PaintKeys.SIZE * scale), tint);
            upload(key, px, 0);
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", file, e);
        }
    }

    private static int ticks;

    public static void tick(Minecraft client) {
        ticks++;
        animateLiquids(client);
        if (chunksDirty) {
            chunksDirty = false;
            if (client.level != null) updateChunks(client);
        }
    }

    /** Updates all chunks where they are. Reloading them instead would make the whole world fade in again after every painting. */
    private static void updateChunks(Minecraft client) {
        SectionPos center = SectionPos.of(client.gameRenderer.mainCamera().position());
        int distance = client.options.getEffectiveRenderDistance();
        updatingChunks = true;
        client.levelExtractor.setSectionRangeDirty(
                center.x() - distance, client.level.getMinSectionY(), center.z() - distance,
                center.x() + distance, client.level.getMaxSectionY(), center.z() + distance);
        updatingChunks = false;
    }

    /** Are chunks being marked for an update because of a painting right now? */
    public static boolean isUpdatingChunks() { return updatingChunks; }

    /** Ticks per pixel of movement: water drifts gently, lava oozes slower. */
    private static final int WATER_SPEED = 5, LAVA_SPEED = 12;

    /** Painted water and lava slowly slide along, a pixel at a time, looping every 16 pixels. */
    private static void animateLiquids(Minecraft client) {
        if (client.level == null || client.isPaused()) return;
        PAINTS.forEach((key, pixels) -> {
            if (!PaintKeys.isLiquid(key)) return;
            int speed = key.getPath().contains("lava") ? LAVA_SPEED : WATER_SPEED;
            if (ticks % speed == 0) upload(key, pixels, ticks / speed);
        });
    }

    /** Called when the atlas was (re)built, which starts out without any paintings. */
    public static void onAtlasUploaded(TextureAtlas atlas) {
        PaintedItems.clearCache();
        PaintSheet.releaseImages(atlas);
        LookUniforms.updateSheet(); // the resource packs may have changed
        PAINTS.forEach((key, pixels) -> {
            if (PaintSheet.contains(key)) PaintSheet.upload(atlas, key, pixels, 0);
        });
        BlockShape.clearCache();
        Minecraft.getInstance().schedule(ClientPaints::uploadNormalLiquids); // needs the new atlas to be in use
    }

    /** Armour and shields have textures of their own (see ShapeTextures), and things from mods that are gone have none at all. */
    private static void upload(Identifier key, int[] pixels, int shift) {
        if (!PaintSheet.contains(key)) return;
        PaintSheet.upload(Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS), key, pixels, shift);
    }
}
