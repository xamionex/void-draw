package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.compat.BakedQuads;
import com.paintedvoid.client.compat.BlockModels;
import com.paintedvoid.client.compat.BlockPart;
import com.paintedvoid.client.compat.Images;
import com.paintedvoid.client.compat.SpecialModels;
import com.paintedvoid.client.compat.Textures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.ToIntFunction;

/** The normal look of what's painted, laid out like the painting. It includes colors that the game adds, for example to grass. */
final class OriginalTexture {
    private static final int N = PaintKeys.SIZE, P = PaintKeys.PIXELS;
    /** Where the biome doesn't matter, water has the color of most biomes. */
    static final int WATER = 0xFF3F76E4;

    private OriginalTexture() {}

    /** @param over only replace the pixels that aren't clear in the sprite */
    private static void copySprite(TextureAtlasSprite s, int[] out, int offset, int tint, boolean over) {
        NativeImage img = Textures.image(s);
        int w = s.contents().width(), h = s.contents().height();
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                int p = Images.get(img, x * w / N, y * h / N);
                if (!over || p >>> 24 != 0) out[offset + y * N + x] = Images.multiply(p, tint);
            }
    }

    private static int tint(BlockState state, BakedQuad quad) {
        int index = BakedQuads.tintIndex(quad);
        return index < 0 ? -1 : BlockModels.color(state, index);
    }

    /** Does this side cover a whole face of the block? */
    private static boolean isWhole(BakedQuad q) {
        for (int i = 0; i < 4; i++)
            for (Direction.Axis axis : Direction.Axis.values()) {
                float at = BakedQuads.corner(q, i).get(axis.ordinal());
                if (axis != BakedQuads.side(q).getAxis() && Math.min(Math.abs(at), Math.abs(at - 1)) > 0.001f) return false;
            }
        return true;
    }

    private static int[] item(Identifier key) {
        TextureAtlas atlas = Textures.items();
        TextureAtlasSprite s = atlas.getSprite(key);
        if (!s.contents().name().equals(key)) return null;
        int[] out = new int[P];
        TextureAtlasSprite overlay = atlas.getSprite(key.withSuffix("_overlay"));
        boolean leather = key.getPath().startsWith("item/leather_") && overlay.contents().name().equals(key.withSuffix("_overlay"));
        copySprite(s, out, 0, leather ? DyedItemColor.LEATHER_COLOR : -1, false);
        if (leather) copySprite(overlay, out, 0, -1, true);
        return out;
    }

    /** @return null if there is none */
    static int[] of(Identifier key, int faces) {
        try {
            if (PaintKeys.isItemKey(key)) return item(key);
            int[] out = new int[faces * P];
            Block block = PaintKeys.block(key);
            BlockState state = BlockShape.displayState(key);
            BlockPainting painted = BlockModels.painting(state);
            ToIntFunction<BakedQuad> face = q -> painted == null ? BakedQuads.side(q).ordinal() : painted.faceIndex(key, q);
            ModelShape special = ModelShape.of(block);
            List<BlockPart> parts = BlockModels.unpaintedParts(state);
            TextureAtlasSprite particle = null;
            BakedQuad[] perFace = new BakedQuad[6];
            for (BlockPart p : parts) {
                if (particle == null) particle = p.particle();
                for (BakedQuad q : p.quadsOutsideFirst()) {
                    int f = face.applyAsInt(q);
                    if (perFace[f] == null) perFace[f] = q;
                }
            }
            if (special != null && perFace[0] == null && parts.stream().allMatch(p -> p.quads().isEmpty())) return special.reference();
            if (particle == null) return null;
            for (int f = 0; f < faces; f++) {
                BakedQuad q = faces == 1 ? null : perFace[f];
                if (q == null) copySprite(particle, out, f * P, block == Blocks.WATER ? WATER : -1, false);
                else copySprite(BakedQuads.sprite(q), out, f * P, tint(state, q), false);
            }
            // a second layer on top, like the grass on the sides of grass blocks
            if (faces == 6) for (BlockPart p : parts)
                for (BakedQuad q : p.quadsOutsideFirst()) {
                    int f = face.applyAsInt(q);
                    if (q != perFace[f] && BakedQuads.sprite(q) != BakedQuads.sprite(perFace[f]) && isWhole(q) && isWhole(perFace[f]))
                        copySprite(BakedQuads.sprite(q), out, f * P, tint(state, q), true);
                }
            if (special != null) {
                int[] model = special.reference();
                for (int i = 0; i < out.length; i++) if (model[i] != 0) out[i] = model[i];
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** The normal armour / shield texture, in the same 64x64 layout as the painting. */
    static int[] ofShape(Identifier key) {
        boolean bed = PaintKeys.isBedKey(key);
        if (bed && !ModelShape.isSpecial(PaintKeys.block(key))) return BedShape.reference(PaintKeys.block(key).defaultBlockState());
        int[] out = new int[PaintKeys.MAX_PIXELS];
        boolean any;
        if (bed) {
            any = readInto(out, SpecialModels.pieces(PaintKeys.block(key)).getFirst().file(), 0, 64, -1);
        } else if (PaintKeys.isArmorKey(key)) {
            Identifier set = PaintKeys.armorSet(key).withPath(path -> path.substring("armor/".length()));
            any = armor(out, set, false) | armor(out, set, true);
        } else {
            any = readInto(out, Textures.SHIELD, 0, 64, -1);
        }
        return any ? out : null;
    }

    private static boolean armor(int[] out, Identifier set, boolean leggings) {
        Identifier texture = Textures.armor(set, leggings);
        boolean leather = set.equals(Identifier.withDefaultNamespace("leather"));
        int v0 = leggings ? 32 : 0;
        boolean any = readInto(out, texture, v0, 32, leather ? DyedItemColor.LEATHER_COLOR : -1);
        if (leather) readInto(out, texture.withPath(path -> path.replace(".png", "_overlay.png")), v0, 32, -1);
        return any;
    }

    private static boolean readInto(int[] out, Identifier tex, int v0, int h, int tint) {
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(tex).open();
             NativeImage img = NativeImage.read(in)) {
            for (int y = 0; y < h; y++)
                for (int x = 0; x < 64; x++) {
                    int p = Images.get(img, x * img.getWidth() / 64, y * img.getHeight() / h);
                    if (p >>> 24 != 0) out[(v0 + y) * 64 + x] = Images.multiply(p, tint);
                }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
