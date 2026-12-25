package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.mixin.SpriteContentsAccessor;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts paintings on beds. Minecraft draws beds as normal block models with a texture for every side,
 * but they're painted on the single texture that all those sides used to share (see ShapeModel).
 * So this finds the side of the painted shape that a part of the model lies on.
 */
final class BedShape {
    private BedShape() {}

    private static final ShapeModel SHAPE = ShapeModel.bed();
    private static final int N = PaintKeys.SIZE;

    static int sides() { return SHAPE.faces.size(); }

    /** The pixels of one side as a 16x16 face. Sides that are smaller than that repeat their outermost pixels. */
    static int[] side(int[] px, int side) {
        ShapeModel.Face f = SHAPE.faces.get(side);
        int[] out = new int[PaintKeys.PIXELS];
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                int u = Math.min(f.uMin() + x, f.uMax() - 1), v = Math.min(f.vMin() + y, f.vMax() - 1);
                out[y * N + x] = px[v * SHAPE.texW + u];
            }
        return out;
    }

    /** The top of the head half, for particles. */
    static int top() {
        for (int i = 0; i < SHAPE.faces.size(); i++) {
            ShapeModel.Face f = SHAPE.faces.get(i);
            if (f.shade == 1f && f.uMax() - f.uMin() == N && f.vMax() - f.vMin() == N) return i;
        }
        return 0;
    }

    /** Paints the model of one half of a bed. */
    static List<BakedQuad> quads(List<BakedQuad> in, int piece, Direction facing, Material.Baked[] paint) {
        List<BakedQuad> out = new ArrayList<>(in.size());
        for (BakedQuad q : in) {
            float[][] corners = corners(q, piece, facing);
            int side = sideAt(corners, piece);
            ShapeModel.Face f = SHAPE.faces.get(side);
            float[][] uv = new float[4][];
            for (int i = 0; i < 4; i++) {
                float[] ab = onFace(f, corners[i]);
                uv[i] = new float[]{(f.u1 + ab[0] * (f.u2 - f.u1) - f.uMin()) / N, (f.v1 + ab[1] * (f.v2 - f.v1) - f.vMin()) / N};
            }
            out.add(Retexture.quad(q, paint[side], uv));
        }
        return out;
    }

    static int pieceOf(BlockState state) {
        return state.getValue(BedBlock.PART) == BedPart.HEAD ? ShapeModel.BED_HEAD : ShapeModel.BED_FOOT;
    }

    /** Same for a part of the item, which is made of both halves, facing north. */
    static int pieceOf(List<BakedQuad> quads) {
        float head = 0, foot = 0;
        for (BakedQuad q : quads) {
            head += nearest(q, ShapeModel.BED_HEAD);
            foot += nearest(q, ShapeModel.BED_FOOT);
        }
        return foot < head ? ShapeModel.BED_FOOT : ShapeModel.BED_HEAD;
    }

    /** The normal look of a bed, laid out like a painting (for tracing). Sides that Minecraft doesn't draw stay clear. */
    static int[] reference(BlockState bed) {
        int[] out = new int[SHAPE.texW * SHAPE.texH];
        for (BedPart half : BedPart.values()) {
            BlockState state = bed.setValue(BedBlock.PART, half);
            for (BlockStateModelPart p : PaintedBlockModel.unpaintedParts(state))
                for (BakedQuad q : PaintedBlockModel.allQuads(p)) copyTexture(q, pieceOf(state), state.getValue(BedBlock.FACING), out);
        }
        return out;
    }

    private static void copyTexture(BakedQuad q, int piece, Direction facing, int[] out) {
        SpriteContents tex = q.materialInfo().sprite().contents();
        NativeImage img = ((SpriteContentsAccessor) tex).paintedvoid$getImage();
        float[][] c = corners(q, piece, facing), uv = Retexture.uv(q);
        ShapeModel.Face f = SHAPE.faces.get(sideAt(c, piece));
        for (int v = f.vMin(); v < f.vMax(); v++)
            for (int u = f.uMin(); u < f.uMax(); u++) {
                float[] middle = f.at(u + 0.5f, v + 0.5f);
                float a = along(c[0], c[1], middle), b = along(c[0], c[3], middle);
                float x = uv[0][0] + a * (uv[1][0] - uv[0][0]) + b * (uv[3][0] - uv[0][0]);
                float y = uv[0][1] + a * (uv[1][1] - uv[0][1]) + b * (uv[3][1] - uv[0][1]);
                out[v * SHAPE.texW + u] = img.getPixel(Math.clamp((int) (x * tex.width()), 0, tex.width() - 1),
                        Math.clamp((int) (y * tex.height()), 0, tex.height() - 1));
            }
    }

    private static float nearest(BakedQuad q, int piece) {
        float[][] corners = corners(q, piece, Direction.NORTH);
        return distance(SHAPE.faces.get(sideAt(corners, piece)), corners);
    }

    /** The corners of a quad in the space of the shape, where the bed faces south and the head half is at the origin. */
    private static float[][] corners(BakedQuad q, int piece, Direction facing) {
        float[][] out = new float[4][];
        for (int i = 0; i < 4; i++) {
            Vector3fc p = q.position(i);
            float x = p.x() * 16 - 8, z = p.z() * 16 - 8;
            float sx = x * facing.getStepZ() - z * facing.getStepX() + 8, sz = x * facing.getStepX() + z * facing.getStepZ() + 8;
            out[i] = new float[]{sx, p.y() * 16, piece == ShapeModel.BED_FOOT ? sz - 16 : sz};
        }
        return out;
    }

    /** The side that a quad lies on, or the nearest one if a resource pack changed the shape of beds. */
    private static int sideAt(float[][] corners, int piece) {
        int best = 0;
        float bestDistance = Float.MAX_VALUE;
        for (int i = 0; i < SHAPE.faces.size(); i++) {
            ShapeModel.Face f = SHAPE.faces.get(i);
            float d = f.piece == piece ? distance(f, corners) : Float.MAX_VALUE;
            if (d < bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        return best;
    }

    private static float distance(ShapeModel.Face f, float[][] corners) {
        float sum = 0;
        for (float[] c : corners) {
            float[] ab = onFace(f, c);
            float[] p = f.at(f.u1 + ab[0] * (f.u2 - f.u1), f.v1 + ab[1] * (f.v2 - f.v1));
            for (int i = 0; i < 3; i++) sum += (p[i] - c[i]) * (p[i] - c[i]);
        }
        return sum;
    }

    /** The place on a side that is nearest to a point, as fractions of the way from u1 to u2 and v1 to v2. */
    private static float[] onFace(ShapeModel.Face f, float[] point) {
        return new float[]{along(f.p[1], f.p[0], point), along(f.p[1], f.p[2], point)};
    }

    private static float along(float[] from, float[] to, float[] point) {
        float dot = 0, len = 0;
        for (int i = 0; i < 3; i++) {
            float d = to[i] - from[i];
            dot += (point[i] - from[i]) * d;
            len += d * d;
        }
        return Math.clamp(dot / len, 0f, 1f);
    }
}
