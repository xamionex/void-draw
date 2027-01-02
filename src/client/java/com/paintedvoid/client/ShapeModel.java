package com.paintedvoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.compat.Cubes;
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
import java.util.function.Predicate;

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

        /** Which way the side faces, or null to tell by the middle of its box. */
        public final float[] out;

        Face(float[][] p, float u1, float v1, float u2, float v2, int piece, float shade, float[] boxCentre) {
            this(p, u1, v1, u2, v2, piece, shade, boxCentre, null);
        }

        Face(float[][] p, float u1, float v1, float u2, float v2, int piece, float shade, float[] boxCentre, float[] out) {
            this.p = p; this.u1 = u1; this.v1 = v1; this.u2 = u2; this.v2 = v2; this.piece = piece; this.shade = shade;
            this.boxCentre = boxCentre;
            this.out = out;
        }

        public int uMin() { return (int) Math.floor(Math.min(u1, u2)); }
        public int uMax() { return (int) Math.ceil(Math.max(u1, u2)); }
        public int vMin() { return (int) Math.floor(Math.min(v1, v2)); }
        public int vMax() { return (int) Math.ceil(Math.max(v1, v2)); }

        /** The point on this side at texture position (u, v). */
        public float[] at(float u, float v) {
            // sides can start or end in the middle of a pixel
            float a = Math.clamp((u - u1) / (u2 - u1), 0f, 1f), b = Math.clamp((v - v1) / (v2 - v1), 0f, 1f);
            float[] o = new float[3];
            for (int i = 0; i < 3; i++) o[i] = p[1][i] + a * (p[0][i] - p[1][i]) + b * (p[2][i] - p[1][i]);
            return o;
        }

        /** Looks at this side from the front. @return how near it is at (x, y), or NaN if it isn't there. Also gives the texture pixel. */
        float hit(float x, float y, int[] uv) {
            float e1x = p[0][0] - p[1][0], e1y = p[0][1] - p[1][1], e2x = p[2][0] - p[1][0], e2y = p[2][1] - p[1][1];
            float det = e1x * e2y - e1y * e2x;
            if (Math.abs(det) < 1e-4f) return Float.NaN;
            float dx = x - p[1][0], dy = y - p[1][1];
            float a = (dx * e2y - dy * e2x) / det, b = (e1x * dy - e1y * dx) / det;
            if (a < 0 || a > 1 || b < 0 || b > 1) return Float.NaN;
            uv[0] = Math.clamp((int) Math.floor(u1 + a * (u2 - u1)), uMin(), uMax() - 1);
            uv[1] = Math.clamp((int) Math.floor(v1 + b * (v2 - v1)), vMin(), vMax() - 1);
            return p[1][2] + a * (p[0][2] - p[1][2]) + b * (p[2][2] - p[1][2]);
        }

        Face inPiece(int piece) { return with(piece, 0); }

        /** Further down in the texture, and a bit further out. */
        Face moved(int piece, int down, float lift) {
            float[][] moved = new float[4][];
            for (int i = 0; i < 4; i++) moved[i] = new float[]{p[i][0] + out[0] * lift, p[i][1] + out[1] * lift, p[i][2] + out[2] * lift};
            return new Face(moved, u1, v1 + down, u2, v2 + down, piece, shade, null, out);
        }

        private Face with(int piece, float dx) {
            float[][] moved = new float[4][];
            for (int i = 0; i < 4; i++) moved[i] = new float[]{p[i][0] + dx, p[i][1], p[i][2]};
            return new Face(moved, u1, v1, u2, v2, piece, shade, null, out);
        }
    }

    public final int texW, texH;
    /** Piece names for the tabs ("All" is added by the painter); a single piece means no tabs. */
    public final String[] pieces;
    public final List<Face> faces = new ArrayList<>();
    /** Are the pieces parts of one block, instead of several of its states next to each other? */
    private boolean blockParts;

    private ShapeModel(int texW, int texH, String... pieces) {
        this.texW = texW;
        this.texH = texH;
        this.pieces = pieces;
    }

    public static ShapeModel of(Identifier key) {
        if (PaintKeys.isArmorKey(key)) return armor(PaintKeys.armorPiece(key));
        if (PaintKeys.SHIELD.equals(key)) return shield();
        if (PaintKeys.isBedKey(key)) return bed();
        return null;
    }

    /** Texture positions that should be whole numbers often aren't quite. */
    static float snap(float f) {
        return Math.abs(f - Math.round(f)) < 0.02f ? Math.round(f) : f;
    }

    /** A side from its corners, which go round counterclockwise as seen from the outside. @return null if its texture isn't a straight rectangle */
    static Face quad(float[][] p, float[][] uv) {
        float u1 = Float.MAX_VALUE, v1 = Float.MAX_VALUE, u2 = -Float.MAX_VALUE, v2 = -Float.MAX_VALUE;
        for (float[] c : uv) {
            u1 = Math.min(u1, c[0]);
            v1 = Math.min(v1, c[1]);
            u2 = Math.max(u2, c[0]);
            v2 = Math.max(v2, c[1]);
        }
        if (u2 - u1 < 0.01f || v2 - v1 < 0.01f) return null;
        float[][] wanted = {{u2, v1}, {u1, v1}, {u1, v2}, {u2, v2}}, corners = new float[4][];
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++)
                if (Math.abs(uv[j][0] - wanted[i][0]) < 0.01f && Math.abs(uv[j][1] - wanted[i][1]) < 0.01f) corners[i] = p[j];
        for (float[] c : corners) if (c == null) return null;
        float[] out = normal(p);
        return new Face(corners, u1, v1, u2, v2, 0, shadeOf(out), null, out);
    }

    /** Shaded like the game does: tops brightest, bottoms darkest. */
    private static float shadeOf(float[] n) {
        return n[1] > 0.5f ? 1f : n[1] < -0.5f ? 0.5f : Math.abs(n[2]) > 0.5f ? 0.8f : 0.6f;
    }

    /** One or more states of a block next to each other, painted on its six faces. */
    static ShapeModel block(List<List<Face>> states) {
        String[] names = new String[states.size()];
        for (int i = 0; i < names.length; i++) names[i] = "Shape " + (i + 1);
        ShapeModel m = new ShapeModel(3 * PaintKeys.SIZE, 2 * PaintKeys.SIZE, names);
        for (int i = 0; i < names.length; i++)
            for (Face f : states.get(i)) m.faces.add(f.with(i, 20f * i));
        return m;
    }

    /** A single state of a block that consists of several parts. */
    static ShapeModel blockParts(List<String> names, List<List<Face>> parts) {
        ShapeModel m = new ShapeModel(3 * PaintKeys.SIZE, 2 * PaintKeys.SIZE, names.toArray(String[]::new));
        m.blockParts = true;
        for (int i = 0; i < parts.size(); i++) for (Face f : parts.get(i)) m.faces.add(f.inPiece(i));
        return m;
    }

    /** A block that's painted in 3D, but with its six faces below each other like in the painting. @param model null for a full cube */
    static ShapeModel sixFaces(ShapeModel model) {
        int n = PaintKeys.SIZE;
        ShapeModel m = new ShapeModel(n, 6 * n, "Block");
        for (int f = 0; model == null && f < 6; f++) {
            float[][] p = {PaintScreen.facePoint(f, 1, 0), PaintScreen.facePoint(f, 0, 0), PaintScreen.facePoint(f, 0, 1), PaintScreen.facePoint(f, 1, 1)};
            for (float[] c : p) for (int i = 0; i < 3; i++) c[i] *= n;
            float[] out = PaintScreen.NORMALS[f];
            m.faces.add(new Face(p, 0, f * n, n, (f + 1) * n, 0, shadeOf(out), null, out));
        }
        if (model != null) for (Face f : model.faces) {
            int face = f.vMin() / n * 3 + f.uMin() / n, x = PaintKeys.tileX(face), y = PaintKeys.tileY(face) - face * n;
            m.faces.add(new Face(f.p, f.u1 - x, f.v1 - y, f.u2 - x, f.v2 - y, 0, f.shade, f.boxCentre, f.out));
        }
        return m;
    }

    boolean hasBlockParts() { return blockParts; }

    /** A mob, see MobShape. */
    static ShapeModel mob(int texW, int texH, List<String> pieces, List<Face> faces) {
        ShapeModel m = new ShapeModel(texW, texH, pieces.toArray(String[]::new));
        m.faces.addAll(faces);
        return m;
    }

    /**
     * Armour as worn: the top half of the texture is the outer layer (helmet, chestplate, boots),
     * the bottom half the leggings, same as the two vanilla armour sheets stacked.
     * @param only a single piece, or null for the whole set
     */
    private static ShapeModel armor(PaintKeys.ArmorPiece only) {
        ShapeModel m = new ShapeModel(64, 64, switch (only) {
            case null -> new String[]{"Helmet", "Chest", "Legs", "Boots"};
            case HELMET -> new String[]{"Helmet"};
            case CHESTPLATE -> new String[]{"Body", "Arms"};
            case LEGGINGS -> new String[]{"Belt", "Legs"};
            case BOOTS -> new String[]{"Boots"};
        });
        float outer = 1f, inner = 0.5f;
        boolean all = only == null;
        if (all || only == PaintKeys.ArmorPiece.HELMET) m.box(0, 0, 0, -4, -8, -4, 8, 8, 8, outer, 0, 0, 0, false);
        if (all || only == PaintKeys.ArmorPiece.CHESTPLATE) {
            int body = all ? 1 : 0, arms = 1;
            m.box(body, 16, 16, -4, 0, -2, 8, 12, 4, outer, 0, 0, 0, false);
            m.box(arms, 40, 16, -3, -2, -2, 4, 12, 4, outer, -5, 2, 0, false);
            m.box(arms, 40, 16, -1, -2, -2, 4, 12, 4, outer, 5, 2, 0, true);
        }
        if (all || only == PaintKeys.ArmorPiece.LEGGINGS) {
            int belt = all ? 2 : 0, legs = all ? 2 : 1;
            m.box(belt, 16, 48, -4, 0, -2, 8, 12, 4, inner, 0, 0, 0, false);
            m.box(legs, 0, 48, -2, 0, -2, 4, 12, 4, inner - 0.1f, -1.9f, 12, 0, false);
            m.box(legs, 0, 48, -2, 0, -2, 4, 12, 4, inner - 0.1f, 1.9f, 12, 0, true);
        }
        if (all || only == PaintKeys.ArmorPiece.BOOTS) {
            int boots = all ? 3 : 0;
            m.box(boots, 0, 16, -2, 0, -2, 4, 12, 4, outer - 0.1f, -1.9f, 12, 0, false);
            m.box(boots, 0, 16, -2, 0, -2, 4, 12, 4, outer - 0.1f, 1.9f, 12, 0, true);
        }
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
        ms.rotate(Axis.XP.rotationDegrees(90f));
        ms.translate(0.5f, 0.5f, 0.5f);
        ms.rotate(Axis.ZP.rotationDegrees(180f + Direction.SOUTH.toYRot()));
        ms.translate(-0.5f, -0.5f, -0.5f);
        part.visit(ms, (pose, path, index, cube) -> {
            var mat = pose.pose();
            float[] mid = toPx(mat, (cube.minX + cube.maxX) / 2, (cube.minY + cube.maxY) / 2, (cube.minZ + cube.maxZ) / 2);
            for (Cubes.Side side : Cubes.sides(cube)) {
                float[][] pts = new float[4][], uv = side.uv();
                for (int i = 0; i < 4; i++) pts[i] = toPx(mat, side.corners()[i]);
                float u1 = uv[1][0] * texW, v1 = uv[1][1] * texH, u2 = uv[0][0] * texW, v2 = uv[2][1] * texH;
                if (Math.abs(u2 - u1) < 0.01f || Math.abs(v2 - v1) < 0.01f) continue;
                faces.add(new Face(pts, u1, v1, u2, v2, piece, shadeOf(normal(pts)), mid));
            }
        });
    }

    /** Model point (pixels) through the part's transform -> display space in pixels. */
    static float[] toPx(Matrix4f mat, float x, float y, float z) {
        var v = mat.transformPosition(x / 16f, y / 16f, z / 16f, new Vector3f());
        return new float[]{v.x * 16f, v.y * 16f, v.z * 16f};
    }

    static float[] toPx(Matrix4f mat, float[] point) { return toPx(mat, point[0], point[1], point[2]); }

    static float[] normal(float[][] p) {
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
    public boolean[] used(int piece) { return used(f -> piece < 0 || f.piece == piece); }

    boolean[] used(Predicate<Face> which) {
        boolean[] out = new boolean[texW * texH];
        for (Face f : faces) {
            if (!which.test(f)) continue;
            for (int v = f.vMin(); v < f.vMax(); v++)
                for (int u = f.uMin(); u < f.uMax(); u++) out[v * texW + u] = true;
        }
        return out;
    }
}
