package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import org.jspecify.annotations.Nullable;

import java.util.*;

/**
 * The 3D shape of a mob and its normal texture. Which model a mob has can depend on its kind, age and more,
 * so this lets the game draw the mob standing still, and takes over the model it was going to use.
 */
public final class MobShape {
    /** @param reference the normal texture, laid out like the painting */
    public record Result(ShapeModel model, int[] reference) {}

    private record Body(Model<?> model, PoseStack pose, Identifier texture, int tint) {}

    private record Cube(String[] path, PoseStack.Pose pose, ModelPart.Cube cube) {}

    private static final int MAX_PIECES = 6;
    private static boolean capturing;
    private static Body captured;

    private MobShape() {}

    public static boolean isCapturing() { return capturing; }

    /** Called instead of drawing the body of the mob. */
    public static <S> void capture(Model<? super S> model, S state, PoseStack pose, Identifier texture, int tint) {
        if (captured != null) return;
        model.setupAnim(state);
        PoseStack copy = new PoseStack();
        copy.last().set(pose.last());
        captured = new Body(model, copy, texture, tint);
    }

    /** @return null if the mob can't be painted, for example because another mod draws it in its own way */
    static @Nullable Result of(Identifier key, int entityId) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return null;
        try {
            Entity entity = client.level.getEntity(entityId);
            if (entity == null || !key.equals(PaintKeys.of(entity))) {
                // it's gone already, any other one will do
                entity = PaintKeys.mobType(key).create(client.level, EntitySpawnReason.LOAD);
                if (entity != null) entity.setId(-1); // it needs one to be drawn
                if (entity instanceof Mob mob) mob.setBaby(PaintKeys.isBabyKey(key));
            }
            Body body = entity == null ? null : body(client.getEntityRenderDispatcher().getRenderer(entity), entity);
            return body == null ? null : build(body);
        } catch (RuntimeException e) {
            PaintedVoid.LOGGER.warn("Can't show {} in the painter", key, e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Entity, S extends EntityRenderState> @Nullable Body body(EntityRenderer<T, S> renderer, Entity entity) {
        if (!(renderer instanceof LivingEntityRenderer<?, ?, ?>) && !(renderer instanceof AbstractBoatRenderer)) return null;
        S state = renderer.createRenderState((T) entity, 1f);
        if (state instanceof LivingEntityRenderState s) {
            s.bodyRot = s.yRot = s.xRot = 0;
            s.walkAnimationPos = s.walkAnimationSpeed = 0;
            s.deathTime = 0;
            s.scale = 1;
            s.pose = Pose.STANDING;
            s.isFullyFrozen = s.isUpsideDown = s.isAutoSpinAttack = false;
        } else if (state instanceof BoatRenderState s) {
            s.yRot = s.hurtTime = s.bubbleAngle = 0;
            s.rowingTimeLeft = s.rowingTimeRight = 0;
        } else return null;
        state.isInvisible = false;
        state.nameTag = null;
        state.leashStates = null;
        captured = null;
        capturing = true;
        try {
            renderer.submit(state, new PoseStack(), new SubmitNodeStorage(), new CameraRenderState());
            return captured;
        } finally {
            capturing = false;
            captured = null;
        }
    }

    private static @Nullable Result build(Body body) {
        List<Cube> cubes = new ArrayList<>();
        ModelPart root = body.model.root();
        body.pose.pushPose();
        root.visit(body.pose, (pose, path, index, cube) -> {
            String[] names = path.isEmpty() ? new String[0] : path.substring(1).split("/");
            if (isShown(root, names)) cubes.add(new Cube(names, pose.copy(), cube));
        });
        int texW = textureSize(cubes, true), texH = textureSize(cubes, false);
        if (texW <= 0 || texH <= 0 || texW > PaintKeys.MAX_MOB_SIDE || texH > PaintKeys.MAX_MOB_SIDE) return null;
        int[] reference = readTexture(body.texture, texW, texH, body.tint);

        List<String> pieces = pieces(cubes);
        int level = level(cubes);
        List<ShapeModel.Face> faces = new ArrayList<>();
        for (Cube c : cubes) {
            int piece = Math.max(0, pieces.indexOf(pieceName(c, level)));
            if (!pieces.contains(pieceName(c, level))) piece = pieces.size() - 1;
            for (ModelPart.Polygon polygon : c.cube.polygons) {
                float[][] corners = new float[4][], uv = new float[4][];
                for (int i = 0; i < 4; i++) {
                    ModelPart.Vertex v = polygon.vertices()[i];
                    corners[i] = ShapeModel.toPx(c.pose.pose(), v.x(), v.y(), v.z());
                    uv[i] = new float[]{ShapeModel.snap(v.u() * texW), ShapeModel.snap(v.v() * texH)};
                }
                ShapeModel.Face f = ShapeModel.quad(corners, uv);
                if (f == null || f.uMin() < 0 || f.vMin() < 0 || f.uMax() > texW || f.vMax() > texH) continue;
                // parts like the hat of a zombie are there, but nothing of them shows
                if (reference == null || hasPixels(f, reference, texW)) faces.add(f.inPiece(piece));
            }
        }
        return faces.isEmpty() ? null : new Result(ShapeModel.mob(texW, texH, pieces, faces), reference);
    }

    private static boolean isShown(ModelPart part, String[] path) {
        if (!part.visible) return false;
        for (String name : path) {
            part = part.getChild(name);
            if (!part.visible) return false;
        }
        return !part.skipDraw;
    }

    /** Models only know which fraction of the texture they use. Most sides have as many pixels as they're long, which gives its size away. */
    private static int textureSize(List<Cube> cubes, boolean width) {
        Map<Integer, Integer> votes = new HashMap<>();
        for (Cube c : cubes) {
            float w = c.cube.maxX - c.cube.minX, h = c.cube.maxY - c.cube.minY, d = c.cube.maxZ - c.cube.minZ;
            for (ModelPart.Polygon polygon : c.cube.polygons) {
                boolean x = Math.abs(polygon.normal().x()) > 0.5f, y = Math.abs(polygon.normal().y()) > 0.5f;
                float length = width ? (x ? d : w) : (y ? d : h), min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
                for (ModelPart.Vertex v : polygon.vertices()) {
                    min = Math.min(min, width ? v.u() : v.v());
                    max = Math.max(max, width ? v.u() : v.v());
                }
                if (length > 0.01f && max - min > 0.0001f) votes.merge(Math.round(length / (max - min)), 1, Integer::sum);
            }
        }
        return votes.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(0);
    }

    /** How far down the parts of the model start to differ. Many models have everything inside a single part. */
    private static int level(List<Cube> cubes) {
        for (int level = 0; ; level++) {
            Set<String> names = new HashSet<>();
            for (Cube c : cubes) {
                if (c.path.length <= level + 1) return level;
                names.add(c.path[level]);
            }
            if (names.size() != 1) return level;
        }
    }

    /** "right_front_leg" and "leg3" are both a "Leg". */
    private static String pieceName(Cube c, int level) {
        if (c.path.length == 0) return "Body";
        String[] words = c.path[Math.min(level, c.path.length - 1)].replaceAll("[0-9]", "").split("_");
        String last = words.length == 0 ? "" : words[words.length - 1];
        return last.isEmpty() ? "Part" : Character.toUpperCase(last.charAt(0)) + last.substring(1);
    }

    private static List<String> pieces(List<Cube> cubes) {
        Set<String> names = new LinkedHashSet<>();
        int level = level(cubes);
        for (Cube c : cubes) names.add(pieceName(c, level));
        List<String> out = new ArrayList<>(names);
        if (out.size() <= MAX_PIECES) return out;
        out = new ArrayList<>(out.subList(0, MAX_PIECES - 1));
        out.add("Other");
        return out;
    }

    private static int @Nullable [] readTexture(Identifier texture, int w, int h, int tint) {
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(texture).open(); NativeImage img = NativeImage.read(in)) {
            int[] out = new int[w * h];
            for (int i = 0; i < out.length; i++) out[i] = ARGB.multiply(img.getPixel(i % w * img.getWidth() / w, i / w * img.getHeight() / h), tint | 0xFF000000);
            return out;
        } catch (Exception e) {
            return null; // made by the game or another mod, so there's nothing to trace
        }
    }

    private static boolean hasPixels(ShapeModel.Face f, int[] px, int w) {
        for (int v = f.vMin(); v < f.vMax(); v++)
            for (int u = f.uMin(); u < f.uMax(); u++) if (px[v * w + u] >>> 24 != 0) return true;
        return false;
    }
}
