package com.paintedvoid.client.compat;

//? if <26.2 {
/*import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.renderer.Sheets;
//? if >=1.21.5 {
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
//?} else
/^import net.minecraft.client.renderer.block.model.ItemTransforms;^/
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
//? if <1.21.5
/^import net.minecraft.client.resources.model.BakedModel;^/
//? if >=1.21.5
import net.minecraft.client.resources.model.SimpleModelWrapper;
//? if <1.21.5
/^import net.minecraft.client.resources.model.SimpleBakedModel;^/
import net.minecraft.client.resources.model.geometry.BakedQuad;
//? if >=1.21.5
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
*///?}
import net.minecraft.world.level.block.Block;
//? if <26.2 {
/*import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.util.ArrayList;
//? if <1.21.5
/^import java.util.EnumMap;^/
import java.util.List;
//? if <1.21.5
/^import java.util.Map;^/
import java.util.function.Function;
*///?}

/**
 * Signs are normal blocks since 26.2. Before that, the game draws them in its own way and with a texture that's laid out differently.
 * Painted ones get the newer model there too, so every version shows the same painting, and it stays the same when a world is updated.
 */
public final class SignModels {
    private SignModels() {}

    /** Does the game draw this sign separately, although its painting is on a normal model? */
    public static boolean isDrawnByGame(Block block) {
        //? if <26.2 {
        /*return block instanceof SignBlock;
        *///?} else
        return false;
    }

    //? if <26.2 {
    /*/^* The textures of their sides in the order of Direction, as corners on a face of the painting. ^/
    private static final float[][] STICK = {{14, 15, 15, 16}, null, {14, 8, 15, 15}, {14, 0, 15, 7}, {15, 8, 16, 15}, {15, 0, 16, 7}},
            BOARD = {{0, 14, 12, 15}, {0, 0, 12, 1}, {0, 8, 12, 14}, {0, 1, 12, 7}, {12, 8, 13, 14}, {12, 1, 13, 7}},
            HANGING_BOARD = {{1, 13, 8, 14}, {1, 7, 8, 8}, {9, 8, 16, 13}, {1, 8, 8, 13}, {0, 8, 1, 13}, {8, 8, 9, 13}},
            BEAM = {{8, 4.5f, 0, 6.5f}, {0, 0, 8, 2}, {0, 3.5f, 8, 4.5f}, {0, 2, 8, 3}, {8, 3.5f, 10, 4.5f}, {8, 2, 10, 3}},
            LONG_CHAIN = chain(11, 3.5f, 12.5f, 6.5f), SHORT_CHAIN = chain(14, 4, 15.5f, 6), WIDE_CHAIN = chain(10, 0, 16, 3);

    /^* They're flat, and look the same from behind. ^/
    private static float[][] chain(float u1, float v1, float u2, float v2) { return new float[][]{null, null, {u2, v1, u1, v2}, {u1, v1, u2, v2}, null, null}; }

    /^* A box of a model that faces south. @param turn how far it's turned around the middle of the block, or around its own one for signs on walls ^/
    private record Box(float[] from, float[] to, float turn, float[][] sides) {}

    private static List<Box> boxes(BlockState state) {
        if (state.getBlock() instanceof WallSignBlock) return List.of(box(0, 4.33333f, 0.33333f, 16, 12.33333f, 1.66667f, 0, BOARD));
        if (state.getBlock() instanceof WallHangingSignBlock) return List.of(box(1, 0, 7, 15, 10, 9, 0, HANGING_BOARD), box(0, 14, 6, 16, 16, 10, 0, BEAM),
                box(1.5f, 10, 8, 4.5f, 12, 8, 45, chain(11, 5.5f, 12.5f, 6.5f)), box(1.5f, 11, 8, 4.5f, 14, 8, -45, chain(14, 4.5f, 15.5f, 6)),
                box(11.5f, 10, 8, 14.5f, 12, 8, 45, chain(11, 5.5f, 12.5f, 6.5f)), box(11.5f, 11, 8, 14.5f, 14, 8, -45, chain(14, 4.5f, 15.5f, 6)));
        float turn = state.getValue(BlockStateProperties.ROTATION_16) % 4 * -22.5f;
        if (!(state.getBlock() instanceof CeilingHangingSignBlock)) return List.of(box(7.33333f, 0, 7.33333f, 8.66667f, 9.33333f, 8.66667f, turn, STICK),
                box(0, 9.33333f, 7.33333f, 16, 17.33333f, 8.66667f, turn, BOARD));
        Box board = box(1, 0, 7, 15, 10, 9, turn, HANGING_BOARD);
        if (state.getValue(BlockStateProperties.ATTACHED)) return List.of(board, box(2, 10, 8, 14, 16, 8, turn, WIDE_CHAIN));
        return List.of(board, box(2.96447f, 10, 4.46447f, 5.96447f, 16, 4.46447f, turn + 45, LONG_CHAIN), box(2.96447f, 11, 11.53553f, 5.96447f, 15, 11.53553f, turn - 45, SHORT_CHAIN),
                box(10.03553f, 10, 11.53553f, 13.03553f, 16, 11.53553f, turn + 45, LONG_CHAIN), box(10.03553f, 11, 4.46447f, 13.03553f, 15, 4.46447f, turn - 45, SHORT_CHAIN));
    }

    private static Box box(float x1, float y1, float z1, float x2, float y2, float z2, float turn, float[][] sides) {
        return new Box(new float[]{x1, y1, z1}, new float[]{x2, y2, z2}, turn, sides);
    }

    /^* For each side, whether its corners are at the end of the box in each direction. ^/
    private static final int[][][] CORNERS = {
            {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}}, {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
            {{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}}, {{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}},
            {{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}}, {{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}}};

    /^*
     * Halfway between two directions, only rounding decides which face of the painting a side gets.
     * So this has to calculate in the same way as newer versions, with the same steps.
     ^/
    private static List<BakedQuad> quads(BlockState state, TextureAtlasSprite sprite) {
        boolean wall = state.getBlock() instanceof WallSignBlock || state.getBlock() instanceof WallHangingSignBlock;
        int quarters = wall ? state.getValue(HorizontalDirectionalBlock.FACING).get2DDataValue() : state.getValue(BlockStateProperties.ROTATION_16) / 4;
        List<BakedQuad> out = new ArrayList<>();
        for (Box box : boxes(state)) {
            float middle = wall ? (box.from[0] + box.to[0]) / 2 / 16 : 0.5f;
            Matrix4f turn = new Matrix4f().rotation(box.turn * (float) (Math.PI / 180), new Vector3f(0, 1, 0));
            for (Direction side : Direction.values()) {
                float[] tex = box.sides[side.ordinal()];
                if (tex == null) continue;
                Vector3f[] corners = new Vector3f[4];
                float[][] uv = new float[4][];
                for (int i = 0; i < 4; i++) {
                    int[] end = CORNERS[side.ordinal()][i];
                    Vector3f p = new Vector3f((end[0] == 0 ? box.from : box.to)[0], (end[1] == 0 ? box.from : box.to)[1], (end[2] == 0 ? box.from : box.to)[2]).div(16);
                    if (box.turn != 0) turn.transformPosition(p.sub(middle, 0, 0.5f)).add(middle, 0, 0.5f);
                    if (quarters != 0) p.sub(0.5f, 0.5f, 0.5f);
                    for (int q = 0; q < quarters; q++) p.set(-p.z, p.y, p.x);
                    corners[i] = quarters == 0 ? p : p.add(0.5f, 0.5f, 0.5f);
                    uv[i] = new float[]{sprite.getU(tex[i < 2 ? 0 : 2] / 16), sprite.getV(tex[i == 0 || i == 3 ? 1 : 3] / 16)};
                }
                out.add(BakedQuads.retexture(BakedQuads.create(corners, uv[0][0], uv[0][1], nearest(corners), sprite), sprite, uv));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ their textures

    private static Identifier sprite(WoodType wood, boolean hanging) {
        return Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, (hanging ? "hanging_sign/" : "sign/") + wood.name().replace(':', '/'));
    }

    /^* Adds the textures of all signs to the blocks, laid out for the newer model. ^/
    static void addSprites(ResourceManager rm, SpriteSource.Output output) {
        WoodType.values().forEach(wood -> {
            for (boolean hanging : new boolean[]{false, true}) output.add(sprite(wood, hanging), opener -> texture(rm, wood, hanging));
        });
    }

    private static SpriteContents texture(ResourceManager rm, WoodType wood, boolean hanging) {
        //? if >=26.1 {
        Identifier file = SpecialModels.file(hanging ? Sheets.getHangingSignSprite(wood) : Sheets.getSignSprite(wood));
        //?} else
        /^Identifier file = SpecialModels.file(hanging ? Sheets.getHangingSignMaterial(wood) : Sheets.getSignMaterial(wood));^/
        try (var in = rm.open(file); NativeImage old = NativeImage.read(in)) {
            int scale = Math.max(1, (old.getWidth() + 63) / 64);
            NativeImage img = new NativeImage(32 * scale, 32 * scale, true);
            if (hanging) {
                copyBox(old, img, scale, 0, 12, 14, 2, HANGING_BOARD);
                copyBox(old, img, scale, 0, 0, 16, 4, BEAM);
                copy(old, img, scale, 0, 6, false, LONG_CHAIN[3]);
                copy(old, img, scale, 6, 7, false, SHORT_CHAIN[3]);
                copy(old, img, scale, 14, 6, false, WIDE_CHAIN[3]);
            } else {
                copyBox(old, img, scale, 0, 0, 24, 2, BOARD);
                copyBox(old, img, scale, 0, 14, 2, 2, STICK);
            }
            return Textures.sprite(sprite(wood, hanging), img.getWidth(), img.getHeight(), img);
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Can't read the texture of a sign: {}", file, e);
            return null; // the atlas leaves it out
        }
    }

    /^* The sides of a box are around its corner at (u, v) in the old texture, which depends on its width and depth. ^/
    private static void copyBox(NativeImage old, NativeImage img, int scale, int u, int v, int w, int d, float[][] sides) {
        int[][] from = {{u + d + w, v}, {u + d, v}, {u + 2 * d + w, v + d}, {u + d, v + d}, {u, v + d}, {u + d + w, v + d}};
        for (int i = 0; i < 6; i++) if (sides[i] != null) copy(old, img, scale, from[i][0], from[i][1], i == Direction.DOWN.ordinal(), sides[i]);
    }

    /^* @param scale of the new image. The old one can have any size, because the game stretches it. ^/
    private static void copy(NativeImage old, NativeImage img, int scale, int u, int v, boolean upsideDown, float[] to) {
        int x1 = (int) (to[0] * 2) * scale, y1 = (int) (to[1] * 2) * scale, x2 = (int) (to[2] * 2) * scale, y2 = (int) (to[3] * 2) * scale;
        int w = Math.abs(x2 - x1), h = Math.abs(y2 - y1);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                Images.set(img, x2 > x1 ? x1 + x : x1 - 1 - x, y2 > y1 ? y1 + y : y1 - 1 - y, Images.get(old, (u * scale + x) * old.getWidth() / (64 * scale), (v * scale + (upsideDown ? h - 1 - y : y)) * old.getHeight() / (32 * scale)));
    }

    // ------------------------------------------------------------------ their models

    private static boolean isHanging(Block block) { return block instanceof CeilingHangingSignBlock || block instanceof WallHangingSignBlock; }

    /^* Only chains have holes. ^/
    static boolean hasClearPixels(Block sign) { return isHanging(sign); }

    /^* The newer model of a sign. @param normal the one in this version, which has no sides ^/
    //? if >=1.21.5 {
    static BlockStateModel create(BlockStateModel normal, BlockState state, Function<Identifier, TextureAtlasSprite> atlas) {
    //?} else
    /^static BakedModel create(BakedModel normal, BlockState state, Function<Identifier, TextureAtlasSprite> atlas) {^/
        List<BakedQuad> quads = quads(state, atlas.apply(sprite(((SignBlock) state.getBlock()).type(), isHanging(state.getBlock()))));
        boolean smoothLight = isHanging(state.getBlock()) && !state.getOptionalValue(BlockStateProperties.ATTACHED).orElse(false);
        //? if >=1.21.5 {
        QuadCollection.Builder all = new QuadCollection.Builder();
        for (BakedQuad q : quads) {
            if (BakedQuads.isOutside(q)) all.addCulledFace(BakedQuads.side(q), q);
            else all.addUnculledFace(q);
        }
        return new SingleVariant(new SimpleModelWrapper(all.build(), smoothLight, normal./^? if >=26.1 {^/particleMaterial()/^?} else {^//^¹particleIcon()¹^//^?}^/));
        //?} else {
        /^Map<Direction, List<BakedQuad>> outside = new EnumMap<>(Direction.class);
        for (Direction d : Direction.values()) outside.put(d, quads.stream().filter(q -> BakedQuads.side(q) == d && BakedQuads.isOutside(q)).toList());
        quads.removeIf(BakedQuads::isOutside);
        //? if >=1.21.2 {
        return new SimpleBakedModel(quads, outside, smoothLight, true, true, normal.getParticleIcon(), ItemTransforms.NO_TRANSFORMS);
        //?} else
        /^¹return new SimpleBakedModel(quads, outside, smoothLight, true, true, normal.getParticleIcon(), ItemTransforms.NO_TRANSFORMS, normal.getOverrides());¹^/
        ^///?}
    }

    private static Direction nearest(Vector3f[] corners) {
        Vector3f out = new Vector3f(corners[1]).sub(corners[0]).cross(new Vector3f(corners[2]).sub(corners[0])).normalize();
        Direction best = Direction.UP;
        float most = 0;
        for (Direction d : Direction.values()) {
            float along = out.dot(new Vector3f(d.getStepX(), d.getStepY(), d.getStepZ()));
            if (along > most) {
                most = along;
                best = d;
            }
        }
        return best;
    }
    *///?}
}
