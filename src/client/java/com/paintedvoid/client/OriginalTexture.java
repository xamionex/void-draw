package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.mixin.SpriteContentsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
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
        NativeImage img = ((SpriteContentsAccessor) s.contents()).paintedvoid$getImage();
        int w = s.contents().width(), h = s.contents().height();
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                int p = img.getPixel(x * w / N, y * h / N);
                if (!over || p >>> 24 != 0) out[offset + y * N + x] = ARGB.multiply(p, tint);
            }
    }

    private static int tint(BlockState state, BakedQuad quad) {
        if (!quad.materialInfo().isTinted()) return -1;
        var source = Minecraft.getInstance().getBlockColors().getTintSource(state, quad.materialInfo().tintIndex());
        return source == null ? -1 : 0xFF000000 | source.color(state);
    }

    /** Does this side cover a whole face of the block? */
    private static boolean isWhole(BakedQuad q) {
        for (int i = 0; i < 4; i++)
            for (Direction.Axis axis : Direction.Axis.values()) {
                float at = q.position(i).get(axis.ordinal());
                if (axis != q.direction().getAxis() && Math.min(Math.abs(at), Math.abs(at - 1)) > 0.001f) return false;
            }
        return true;
    }

    private static int[] item(Identifier key) {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS);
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
            PaintedBlockModel painted = PaintedBlockModel.of(state);
            ToIntFunction<BakedQuad> face = q -> painted == null ? q.direction().ordinal() : painted.faceIndex(key, q);
            ModelShape special = ModelShape.of(block);
            List<BlockStateModelPart> parts = PaintedBlockModel.unpaintedParts(state);
            TextureAtlasSprite particle = null;
            BakedQuad[] perFace = new BakedQuad[6];
            for (BlockStateModelPart p : parts) {
                if (particle == null) particle = p.particleMaterial().sprite();
                for (BakedQuad q : PaintedBlockModel.quadsOutsideFirst(p)) {
                    int f = face.applyAsInt(q);
                    if (perFace[f] == null) perFace[f] = q;
                }
            }
            if (special != null && perFace[0] == null && parts.stream().allMatch(p -> PaintedBlockModel.allQuads(p).isEmpty())) return special.reference();
            if (particle == null) return null;
            for (int f = 0; f < faces; f++) {
                BakedQuad q = faces == 1 ? null : perFace[f];
                if (q == null) copySprite(particle, out, f * P, block == Blocks.WATER ? WATER : -1, false);
                else copySprite(q.materialInfo().sprite(), out, f * P, tint(state, q), false);
            }
            // a second layer on top, like the grass on the sides of grass blocks
            if (faces == 6) for (BlockStateModelPart p : parts)
                for (BakedQuad q : PaintedBlockModel.quadsOutsideFirst(p)) {
                    int f = face.applyAsInt(q);
                    if (q != perFace[f] && q.materialInfo().sprite() != perFace[f].materialInfo().sprite() && isWhole(q) && isWhole(perFace[f]))
                        copySprite(q.materialInfo().sprite(), out, f * P, tint(state, q), true);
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
        if (PaintKeys.isBedKey(key)) return BedShape.reference(BuiltInRegistries.BLOCK.getValue(key).defaultBlockState());
        int[] out = new int[PaintKeys.MAX_PIXELS];
        boolean any;
        if (PaintKeys.isArmorKey(key)) {
            Identifier set = PaintKeys.armorSet(key);
            String asset = set.getPath().substring("armor/".length());
            boolean leather = set.equals(Identifier.withDefaultNamespace("armor/leather"));
            any = armor(out, key, "humanoid/" + asset, 0, leather) | armor(out, key, "humanoid_leggings/" + asset, 32, leather);
        } else {
            any = readInto(out, Identifier.withDefaultNamespace("textures/entity/shield/shield_base_nopattern.png"), 0, 64, -1);
        }
        return any ? out : null;
    }

    private static boolean armor(int[] out, Identifier key, String file, int v0, boolean leather) {
        Identifier texture = Identifier.fromNamespaceAndPath(key.getNamespace(), "textures/entity/equipment/" + file + ".png");
        boolean any = readInto(out, texture, v0, 32, leather ? DyedItemColor.LEATHER_COLOR : -1);
        if (leather) readInto(out, texture.withPath(path -> path.replace(".png", "_overlay.png")), v0, 32, -1);
        return any;
    }

    private static boolean readInto(int[] out, Identifier tex, int v0, int h, int tint) {
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(tex).open();
             NativeImage img = NativeImage.read(in)) {
            for (int y = 0; y < h; y++)
                for (int x = 0; x < 64; x++) {
                    int p = img.getPixel(x * img.getWidth() / 64, y * img.getHeight() / h);
                    if (p >>> 24 != 0) out[(v0 + y) * 64 + x] = ARGB.multiply(p, tint);
                }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
