package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.mixin.SpriteContentsAccessor;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The part of the block atlas that holds the paintings.
 * They share one big sprite, because the atlas surrounds every sprite with so much padding that a sprite for each painted face would make it several times larger.
 * Each face has a slot on that sheet, with a border that repeats its outermost pixels, so mipmaps and texture filtering don't mix in the painting next to it.
 * Liquids have sprites of their own, because liquid models look up their textures by name.
 */
public final class PaintSheet {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paint_sheet");
    private static final int N = PaintKeys.SIZE;
    /** Half a pixel of the smallest mipmap, which is as far as filtering reaches. */
    private static final int BORDER = 8;
    private static final int SLOT = N + 2 * BORDER;
    /** Textures with 16 pixels can't have any more than this. */
    private static final int MAX_MIP_LEVEL = 4;

    private PaintSheet() {}

    /** Where the first face of every key is, with its other faces following to the right. Nothing is ever painted on the blank slot. */
    private record Layout(Map<Identifier, Integer> slots, int blankSlot, int columns, int rows) {
        /** As wide as a 4096 pixel atlas allows. */
        private static final int MIN_COLUMNS = 120;
        private static final Layout INSTANCE = create(MIN_COLUMNS);

        private static Layout create(int columns) {
            Map<Identifier, Integer> slots = new HashMap<>();
            int next = 0;
            for (Identifier key : PaintKeys.blockAndItemKeys()) {
                if (PaintKeys.isLiquid(key) || PaintKeys.SHIELD.equals(key)) continue;
                int count = slotCount(key);
                int left = columns - next % columns;
                if (count > left) next += left; // all faces of a key have to be in one row
                slots.put(key, next);
                next += count;
            }
            int rows = Mth.positiveCeilDiv(next + 1, columns);
            return rows > columns ? create(columns * 2) : new Layout(slots, next, columns, rows);
        }
    }

    /** One slot for each face. Beds are painted on their 3D shape, so they need one for each side of that. */
    private static int slotCount(Identifier key) {
        return PaintKeys.isBedKey(key) ? BedShape.sides() : PaintKeys.faces(key);
    }

    /** Gives models the place of one face in the atlas, which only knows about the sheet as a whole. */
    private static final class Tile extends TextureAtlasSprite {
        private static final SpriteContents CONTENTS = blankTile(Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paint_tile"));

        private Tile(TextureAtlasSprite sheet, int atlasW, int atlasH, int slot) {
            super(sheet.atlasLocation(), CONTENTS, atlasW, atlasH,
                    Math.round(sheet.getU0() * atlasW) + slot % Layout.INSTANCE.columns * SLOT,
                    Math.round(sheet.getV0() * atlasH) + slot / Layout.INSTANCE.columns * SLOT, BORDER);
        }

        private static Material.Baked[] create(TextureAtlasSprite sheet, int firstSlot, int count) {
            int atlasW = Math.round(sheet.contents().width() / (sheet.getU1() - sheet.getU0()));
            int atlasH = Math.round(sheet.contents().height() / (sheet.getV1() - sheet.getV0()));
            Material.Baked[] tiles = new Material.Baked[count];
            for (int i = 0; i < count; i++) tiles[i] = new Material.Baked(new Tile(sheet, atlasW, atlasH, firstSlot + i), false);
            return tiles;
        }
    }

    static Identifier liquidSprite(Identifier key) {
        return Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "liquid/" + key.getNamespace() + "/" + key.getPath());
    }

    static SpriteContents blankTile(Identifier name) {
        return new SpriteContents(name, new FrameSize(N, N), new NativeImage(N, N, true));
    }

    /** The sheet without any paintings, those can only be uploaded once the atlas is in use. */
    static SpriteContents blankSheet() {
        int w = Layout.INSTANCE.columns * SLOT, h = Layout.INSTANCE.rows * SLOT;
        NativeImage[] levels = new NativeImage[MAX_MIP_LEVEL + 1];
        for (int i = 0; i < levels.length; i++) levels[i] = new NativeImage(w >> i, h >> i, true);
        SpriteContents sheet = new SpriteContents(ID, new FrameSize(w, h), levels[0]);
        // without these the game would spend a long time working out mipmaps for a huge blank image
        ((SpriteContentsAccessor) sheet).paintedvoid$setMipmaps(levels);
        return sheet;
    }

    /** Frees the images behind the sheet. They take up a lot of memory, and nothing needs them once the atlas has copied them. */
    static void releaseImages(TextureAtlas atlas) {
        SpriteContents contents = atlas.getSprite(ID).contents();
        if (contents.name().equals(ID)) contents.close();
    }

    /** Is there anything in this game that has a painting with this key in the atlas? */
    static boolean contains(Identifier key) {
        return PaintKeys.isLiquid(key) || Layout.INSTANCE.slots.containsKey(key);
    }

    /** All painted faces of a key. The atlas is a function because models are loaded before the atlas is in use. */
    static Material.Baked[] faces(Identifier key, Function<Identifier, TextureAtlasSprite> atlas) {
        if (PaintKeys.isLiquid(key)) return new Material.Baked[]{new Material.Baked(atlas.apply(liquidSprite(key)), false)};
        return Tile.create(atlas.apply(ID), Layout.INSTANCE.slots.get(key), slotCount(key));
    }

    /** A texture that can never be seen, for things that need one before they're painted. */
    static Material.Baked blank(Function<Identifier, TextureAtlasSprite> atlas) {
        return Tile.create(atlas.apply(ID), Layout.INSTANCE.blankSlot, 1)[0];
    }

    /** Write a painting straight into the block atlas on the GPU, moved down by {@code shift} pixels (wrapping round), for liquids. */
    static void upload(TextureAtlas atlas, Identifier key, int[] px, int shift) {
        Identifier name = PaintKeys.isLiquid(key) ? liquidSprite(key) : ID;
        if (!atlas.getSprite(name).contents().name().equals(name)) return;
        TextureAtlasSprite first = faces(key, atlas::getSprite)[0].sprite();
        GpuTexture texture = atlas.getTexture().texture();
        int border = Math.round(first.getU0() * texture.getWidth(0)) - first.getX();
        int slot = N + 2 * border, count = slotCount(key);
        NativeImage[] strips = new NativeImage[texture.getMipLevels()];
        for (int i = 0; i < strips.length; i++) strips[i] = new NativeImage(count * slot >> i, slot >> i, false);
        for (int f = 0; f < count; f++) {
            NativeImage[] levels = mipmaps(PaintKeys.isBedKey(key) ? BedShape.side(px, f)
                    : Arrays.copyOfRange(px, f * PaintKeys.PIXELS, (f + 1) * PaintKeys.PIXELS), shift, strips.length);
            for (int i = 0; i < strips.length; i++) {
                copyWithBorder(levels[i], strips[i], f, i, border);
                levels[i].close();
            }
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        for (int i = 0; i < strips.length; i++) {
            strips[i].writeToGpuTexture(encoder, texture, i, 0, first.getX() >> i, first.getY() >> i);
            strips[i].close();
        }
    }

    private static NativeImage[] mipmaps(int[] face, int shift, int levels) {
        NativeImage img = new NativeImage(N, N, false);
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) img.setPixel(x, y, face[Math.floorMod(y - shift, N) * N + x]);
        return MipmapGenerator.generateMipLevels(ID, new NativeImage[]{img}, levels - 1, MipmapStrategy.AUTO, 0f, img.computeTransparency());
    }

    private static void copyWithBorder(NativeImage from, NativeImage strip, int face, int level, int border) {
        int size = strip.getHeight();
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++)
                strip.setPixel(face * size + x, y, from.getPixel(source(x, level, border), source(y, level, border)));
    }

    /** The pixel of the painting that is nearest to the middle of a pixel in its slot, both on the same mipmap. */
    private static int source(int slotPixel, int level, int border) {
        int middle = (slotPixel << level) + (1 << level) / 2;
        return Math.clamp((middle - border) >> level, 0, (N >> level) - 1);
    }
}
