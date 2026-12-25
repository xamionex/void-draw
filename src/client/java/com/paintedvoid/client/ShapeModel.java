package com.paintedvoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.paintedvoid.PaintKeys;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The real 3D shape of things that aren't a plain cube (armour on a body, a shield), as the boxes
 * Minecraft builds them from, with each side mapped onto the texture exactly the way the game does.
 * The painter draws these boxes and lets you paint straight onto them.
 *
 * Positions are in "display" space: model units (1 = one pixel), y up, the front facing +z.
 */
public final class ShapeModel {
    /** One side of a box: corners p0..p3 carry texture coords (u2,v1) (u1,v1) (u1,v2) (u2,v2). */
    public static final class Face {
        public final float[][] p;
        public final float u1, v1, u2, v2;
        public final int piece;
        public final float shade;
        /** Middle of the box this side belongs to (to tell which way the side faces). */
        public final float[] boxCentre;

        Face(float[][] p, float u1, float v1, float u2, float v2, int piece, float shade, float[] boxCentre) {
            this.p = p; this.u1 = u1; this.v1 = v1; this.u2 = u2; this.v2 = v2; this.piece = piece; this.shade = shade;
            this.boxCentre = boxCentre;
        }

        public int uMin() { return (int) Math.min(u1, u2); }
        public int uMax() { return (int) Math.max(u1, u2); }
        public int vMin() { return (int) Math.min(v1, v2); }
        public int vMax() { return (int) Math.max(v1, v2); }

        /** The point on this side at texture position (u, v). */
        public float[] at(float u, float v) {
            float a = (u - u1) / (u2 - u1), b = (v - v1) / (v2 - v1);
            float[] o = new float[3];
            for (int i = 0; i < 3; i++) o[i] = p[1][i] + a * (p[0][i] - p[1][i]) + b * (p[2][i] - p[1][i]);
            return o;
        }
    }

    public final int texW, texH;
    /** Piece names for the tabs ("All" is added by the painter); a single piece means no tabs. */
    public final String[] pieces;
    public final List<Face> faces = new ArrayList<>();

    private ShapeModel(int texW, int texH, String... pieces) {
        this.texW = texW;
        this.texH = texH;
        this.pieces = pieces;
    }

    public static ShapeModel of(Identifier key) {
        if (PaintKeys.isArmorKey(key)) return armor();
        if (PaintKeys.SHIELD.equals(key)) return shield();
        if (PaintKeys.isBedKey(key)) return bed();
        return null;
    }

    public static final int HELMET = 0, CHEST = 1, LEGS = 2, BOOTS = 3;

    /**
     * Armour as worn: the top half of the texture is the outer layer (helmet, chestplate, boots),
     * the bottom half the leggings, same as the two vanilla armour sheets stacked.
     */
    private static ShapeModel armor() {
        ShapeModel m = new ShapeModel(64, 64, "Helmet", "Chest", "Legs", "Boots");
        float outer = 1f, inner = 0.5f;
        m.box(HELMET, 0, 0, -4, -8, -4, 8, 8, 8, outer, 0, 0, 0, false);
        m.box(CHEST, 16, 16, -4, 0, -2, 8, 12, 4, outer, 0, 0, 0, false);
        m.box(CHEST, 40, 16, -3, -2, -2, 4, 12, 4, outer, -5, 2, 0, false);
        m.box(CHEST, 40, 16, -1, -2, -2, 4, 12, 4, outer, 5, 2, 0, true);
        m.box(LEGS, 16, 48, -4, 0, -2, 8, 12, 4, inner, 0, 0, 0, false);
        m.box(LEGS, 0, 48, -2, 0, -2, 4, 12, 4, inner - 0.1f, -1.9f, 12, 0, false);
        m.box(LEGS, 0, 48, -2, 0, -2, 4, 12, 4, inner - 0.1f, 1.9f, 12, 0, true);
        m.box(BOOTS, 0, 16, -2, 0, -2, 4, 12, 4, outer - 0.1f, -1.9f, 12, 0, false);
        m.box(BOOTS, 0, 16, -2, 0, -2, 4, 12, 4, outer - 0.1f, 1.9f, 12, 0, true);
        return m;
    }

    private static ShapeModel shield() {
        ShapeModel m = new ShapeModel(64, 64, "Shield");
        m.box(0, 0, 0, -6, -11, -2, 12, 22, 1, 0, 0, 0, 0, false);
        m.box(0, 26, 0, -1, -3, -1, 2, 6, 6, 0, 0, 0, 0, false);
        return m;
    }

    public static final int BED_HEAD = 0, BED_FOOT = 1;

    /**
     * A bed lying as placed: both halves, with the boxes and the texture layout that the game used before beds became
     * normal block models. Their size is still the same, so every side lines up (see BedShape).
     */
    static ShapeModel bed() {
        ShapeModel m = new ShapeModel(64, 64, "Head", "Foot");
        m.addModel(BED_HEAD, bedHalf(0, 6, 18, 0, Mth.HALF_PI, Mth.PI), false);
        m.addModel(BED_FOOT, bedHalf(22, 0, 12, -16, 0, 3 * Mth.HALF_PI), true);
        return m;
    }

    private static ModelPart bedHalf(int mainV, int leftV, int rightV, int legZ, float leftTurn, float rightTurn) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(0, mainV).addBox(0, 0, 0, 16, 16, 6), PartPose.ZERO);
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(50, leftV).addBox(0, 6, legZ, 3, 3, 3),
                PartPose.rotation(Mth.HALF_PI, 0, leftTurn));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(50, rightV).addBox(-16, 6, legZ, 3, 3, 3),
                PartPose.rotation(Mth.HALF_PI, 0, rightTurn));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    /** Adds every side of a bed half, placed the way the game used to place it. */
    private void addModel(int piece, ModelPart part, boolean foot) {
        var ms = new PoseStack();
        ms.translate(0f, 0.5625f, foot ? -1f : 0f);
        ms.rotateDegrees(Axis.XP, 90f);
        ms.translate(0.5f, 0.5f, 0.5f);
        ms.rotateDegrees(Axis.ZP, 180f + Direction.SOUTH.toYRot());
        ms.translate(-0.5f, -0.5f, -0.5f);
        part.visit(ms, (pose, path, index, cube) -> {
            var mat = pose.pose();
            float[] mid = toPx(mat, (cube.minX + cube.maxX) / 2, (cube.minY + cube.maxY) / 2, (cube.minZ + cube.maxZ) / 2);
            for (var quad : cube.polygons) {
                var vs = quad.vertices();
                float[][] pts = new float[4][];
                for (int i = 0; i < 4; i++) pts[i] = toPx(mat, vs[i].x(), vs[i].y(), vs[i].z());
                float u1 = vs[1].u() * texW, v1 = vs[1].v() * texH, u2 = vs[0].u() * texW, v2 = vs[2].v() * texH;
                if (Math.abs(u2 - u1) < 0.01f || Math.abs(v2 - v1) < 0.01f) continue;
                // shade like the game does: tops brightest, bottoms darkest
                float[] n = normal(pts);
                float shade = n[1] > 0.5f ? 1f : n[1] < -0.5f ? 0.5f : Math.abs(n[2]) > 0.5f ? 0.8f : 0.6f;
                faces.add(new Face(pts, u1, v1, u2, v2, piece, shade, mid));
            }
        });
    }

    /** Model point (pixels) through the part's transform -> display space in pixels. */
    private static float[] toPx(Matrix4f mat, float x, float y, float z) {
        var v = mat.transformPosition(x / 16f, y / 16f, z / 16f, new Vector3f());
        return new float[]{v.x * 16f, v.y * 16f, v.z * 16f};
    }

    private static float[] normal(float[][] p) {
        float ax = p[1][0] - p[0][0], ay = p[1][1] - p[0][1], az = p[1][2] - p[0][2];
        float bx = p[2][0] - p[0][0], by = p[2][1] - p[0][1], bz = p[2][2] - p[0][2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        return l == 0 ? new float[3] : new float[]{nx / l, ny / l, nz / l};
    }

    /** Same corners and texture layout as Minecraft's ModelPart.Cube. */
    private void box(int piece, int u, int v, float x, float y, float z, float w, float h, float d,
                     float dil, float px, float py, float pz, boolean mirror) {
        float x1 = x - dil + px, y1 = y - dil + py, z1 = z - dil + pz;
        float x2 = x + w + dil + px, y2 = y + h + dil + py, z2 = z + d + dil + pz;
        if (mirror) { float t = x2; x2 = x1; x1 = t; }
        float[] a = disp(x1, y1, z1), b = disp(x2, y1, z1), c = disp(x2, y2, z1), e = disp(x1, y2, z1);
        float[] f = disp(x1, y1, z2), g = disp(x2, y1, z2), hh = disp(x2, y2, z2), i = disp(x1, y2, z2);
        float[] mid = disp((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2);
        float j = u, k = u + d, l = u + d + w, mm = u + d + w + w, n = u + d + w + d, o = u + d + w + d + w;
        float p = v, q = v + d, r = v + d + h;
        // model y points down, so the model's "down" side is the top in the world
        faces.add(new Face(new float[][]{g, f, a, b}, k, p, l, q, piece, 1f, mid));      // top
        faces.add(new Face(new float[][]{c, e, i, hh}, l, q, mm, p, piece, 0.5f, mid));  // bottom
        faces.add(new Face(new float[][]{a, f, i, e}, j, q, k, r, piece, 0.6f, mid));    // right side
        faces.add(new Face(new float[][]{b, a, e, c}, k, q, l, r, piece, 0.8f, mid));    // front
        faces.add(new Face(new float[][]{g, b, c, hh}, l, q, n, r, piece, 0.6f, mid));   // left side
        faces.add(new Face(new float[][]{f, g, hh, i}, n, q, o, r, piece, 0.8f, mid));   // back
    }

    /** Model space (y down, front at -z) -> display space (y up, front at +z). */
    private static float[] disp(float x, float y, float z) {
        return new float[]{x, -y, -z};
    }

    /** Texture pixels used by the given piece (or every piece for -1). */
    public boolean[] used(int piece) {
        boolean[] out = new boolean[texW * texH];
        for (Face f : faces) {
            if (piece >= 0 && f.piece != piece) continue;
            for (int v = f.vMin(); v < f.vMax(); v++)
                for (int u = f.uMin(); u < f.uMax(); u++) out[v * texW + u] = true;
        }
        return out;
    }
}
