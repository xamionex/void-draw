package com.paintedvoid.client.compat;

//? if <1.21.2 {
/*import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
*///?}

/** Before 1.21.2, the sides of torches are as wide as a whole block and mostly clear. This cuts off what newer versions don't have, so that only the torch itself can be painted. */
final class TorchModels {
    private TorchModels() {}

    //? if <1.21.2 {
    /*/^* The part of the texture with the torch. ^/
    private static final float LEFT = 7 / 16F, RIGHT = 9 / 16F, TOP = 6 / 16F, BOTTOM = 1;
    private static final int TEXTURE = 4;

    static boolean isTorch(Block block) { return block instanceof BaseTorchBlock; }

    static BakedModel create(BakedModel normal, BlockState state) {
        Map<Direction, List<BakedQuad>> outside = new EnumMap<>(Direction.class);
        for (Direction d : Direction.values()) outside.put(d, cut(normal, state, d));
        return new SimpleBakedModel(cut(normal, state, null), outside, normal.useAmbientOcclusion(), normal.usesBlockLight(), normal.isGui3d(), normal.getParticleIcon(), ItemTransforms.NO_TRANSFORMS, normal.getOverrides());
    }

    private static List<BakedQuad> cut(BakedModel normal, BlockState state, @Nullable Direction side) {
        List<BakedQuad> out = new ArrayList<>();
        for (BakedQuad q : normal.getQuads(state, side, RandomSource.create(42L))) out.add(cut(q));
        return out;
    }

    private static BakedQuad cut(BakedQuad q) {
        int[] old = q.getVertices(), v = old.clone();
        int size = v.length / 4;
        float u0 = q.getSprite().getU0(), width = q.getSprite().getU1() - u0, v0 = q.getSprite().getV0(), height = q.getSprite().getV1() - v0;
        for (int i = 0; i < 4; i++) {
            cut(old, v, size, i, TEXTURE, u0 + LEFT * width, u0 + RIGHT * width);
            cut(old, v, size, i, TEXTURE + 1, v0 + TOP * height, v0 + BOTTOM * height);
        }
        return new BakedQuad(v, q.getTintIndex(), q.getDirection(), q.getSprite(), q.isShade());
    }

    /^* Moves a corner along the edge where this coordinate of the texture changes. ^/
    private static void cut(int[] old, int[] out, int size, int corner, int coordinate, float min, float max) {
        float from = Float.intBitsToFloat(old[corner * size + coordinate]), to = Math.clamp(from, min, max);
        int next = (corner + 1) % 4 * size, last = (corner + 3) % 4 * size;
        float a = Float.intBitsToFloat(old[next + coordinate]), b = Float.intBitsToFloat(old[last + coordinate]);
        int other = Math.abs(a - from) > Math.abs(b - from) ? next : last;
        float change = other == next ? a - from : b - from;
        if (to == from || change == 0) return;
        out[corner * size + coordinate] = Float.floatToRawIntBits(to);
        for (int axis = 0; axis < 3; axis++) {
            int at = corner * size + axis;
            float here = Float.intBitsToFloat(old[at]), there = Float.intBitsToFloat(old[other + axis]);
            out[at] = Float.floatToRawIntBits(Float.intBitsToFloat(out[at]) + (there - here) * (to - from) / change);
        }
    }
    *///?}
}
