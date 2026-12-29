package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintKeys.MobLayer;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HorseRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.entity.state.TropicalFishRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

import java.util.*;

/**
 * The 3D shape of a mob and its normal texture. Which model a mob has can depend on its kind, age and more,
 * so this lets the game draw the mob standing still, and takes over the model it was going to use.
 */
public final class MobShape {
    /** The body of a mob, or something that it wears. All of them are below each other in the painter, but each one is a painting of its own. */
    record Part(Identifier key, int top, int width, int height) {}

    /** @param reference the normal texture, laid out like the painting */
    public record Result(ShapeModel model, int[] reference, List<Part> parts) {
        /** What's painted already. */
        void load(int[] pixels) {
            for (Part part : parts) {
                int[] painted = ClientPaints.get(part.key);
                if (painted == null || painted.length != part.width * part.height || ClientPaints.width(part.key) != part.width) continue;
                for (int y = 0; y < part.height; y++) System.arraycopy(painted, y * part.width, pixels, (part.top + y) * model.texW, part.width);
            }
        }

        int[] cut(int[] pixels, Part part) {
            int[] out = new int[part.width * part.height];
            for (int y = 0; y < part.height; y++) System.arraycopy(pixels, (part.top + y) * model.texW, out, y * part.width, part.width);
            return out;
        }

        /** The pieces that aren't a part of the body. */
        boolean isWorn(int piece) { return piece >= model.pieces.length - (parts.size() - 1); }
    }

    private record Body(Model<?> model, PoseStack pose, Identifier texture, int tint) {}

    private record Cube(String[] path, PoseStack.Pose pose, ModelPart.Cube cube) {}

    private static final int MAX_PIECES = 6;
    private static boolean capturing;
    private static Body captured;
    /** The layer that should be captured, or null for the body. */
    private static MobLayer wanted;

    private MobShape() {}

    public static boolean isCapturing() { return capturing; }

    /** Called instead of drawing the body of the mob. */
    public static <S> void capture(Model<? super S> model, S state, PoseStack pose, Identifier texture, int tint) {
        if (wanted == null) take(model, state, pose, texture, tint);
    }

    public static boolean wants(MobLayer layer) { return layer != null && layer == wanted; }

    /** Called instead of drawing the layer. White wool can be painted in any color, so its dye isn't there. */
    static <S> void captureLayer(Model<? super S> model, S state, PoseStack pose, Identifier texture, int tint) {
        if (wanted != null && texture != null) take(model, state, pose, texture, wanted == MobLayer.WOOL ? -1 : tint);
    }

    private static <S> void take(Model<? super S> model, S state, PoseStack pose, Identifier texture, int tint) {
        if (captured != null) return;
        model.setupAnim(state);
        PoseStack copy = new PoseStack();
        copy.last().set(pose.last());
        captured = new Body(model, copy, texture, tint);
    }

    /** With everything that the mob wears, or only that if the key belongs to it. @return null if the mob can't be painted, for example because another mod draws it in its own way */
    static @Nullable Result of(Identifier key, int entityId) { return of(key, entityId, ClientPaints.knowsMobLayers()); }

    /** @param withWorn whether to add what the mob wears to its body */
    static @Nullable Result of(Identifier key, int entityId, boolean withWorn) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return null;
        try {
            Entity entity = client.level.getEntity(entityId);
            MobLayer only = PaintKeys.mobLayer(key);
            if (entity == null || !key.equals(PaintKeys.of(entity))) {
                // it's gone already, any other one will do
                entity = PaintKeys.mobType(key).create(client.level, EntitySpawnReason.LOAD);
                if (entity != null) entity.setId(-1); // it needs one to be drawn
                if (entity instanceof Mob mob) mob.setBaby(PaintKeys.isBabyKey(key));
            }
            if (entity == null) return null;
            Map<Identifier, Body> bodies = new LinkedHashMap<>();
            var renderer = client.getEntityRenderDispatcher().getRenderer(entity);
            bodies.put(key, body(renderer, entity, only));
            if (bodies.get(key) == null) return null;
            if (only == null && withWorn) for (MobLayer layer : PaintKeys.layersOf(entity)) {
                Body worn = body(renderer, entity, layer);
                if (worn != null) bodies.put(layer.of(key), worn);
            }
            return build(bodies);
        } catch (RuntimeException e) {
            PaintedVoid.LOGGER.warn("Can't show {} in the painter", key, e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Entity, S extends EntityRenderState> @Nullable Body body(EntityRenderer<T, S> renderer, Entity entity, @Nullable MobLayer layer) {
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
        if (layer != null) wear(state, layer);
        state.isInvisible = false;
        state.nameTag = null;
        state.leashStates = null;
        captured = null;
        capturing = true;
        wanted = layer;
        try {
            renderer.submit(state, new PoseStack(), new SubmitNodeStorage(), new CameraRenderState());
            return captured;
        } finally {
            capturing = false;
            captured = null;
            wanted = null;
        }
    }

    /** Not every mob of this kind has one, but it can be needed without one of those around. */
    private static void wear(EntityRenderState state, MobLayer layer) {
        switch (state) {
            case SheepRenderState s -> s.isSheared = false;
            case HorseRenderState s when s.markings == Markings.NONE -> s.markings = Markings.WHITE;
            case WolfRenderState s when s.collarColor == null -> s.collarColor = DyeColor.RED;
            case CatRenderState s when s.collarColor == null -> s.collarColor = DyeColor.RED;
            case TropicalFishRenderState s when (s.pattern.base() == TropicalFish.Base.SMALL) != (layer == MobLayer.SMALL_PATTERN) ->
                    s.pattern = layer == MobLayer.SMALL_PATTERN ? TropicalFish.Pattern.KOB : TropicalFish.Pattern.FLOPPER;
            default -> {}
        }
    }

    /** A single one of the parts, with its own texture. */
    private record Built(int texW, int texH, List<String> pieces, List<ShapeModel.Face> faces, int @Nullable [] reference) {}

    /** What a mob wears is a tiny bit further out, because some of it is exactly where its body is. */
    private static final float LIFT = 0.06f;

    private static @Nullable Result build(Map<Identifier, Body> bodies) {
        Map<Identifier, Built> built = new LinkedHashMap<>();
        for (var e : bodies.entrySet()) {
            Built one = build(e.getValue());
            if (one != null) built.put(e.getKey(), one);
            else if (built.isEmpty()) return null;
        }
        int texW = built.values().stream().mapToInt(Built::texW).max().orElse(0), texH = built.values().stream().mapToInt(Built::texH).sum();
        List<Part> parts = new ArrayList<>();
        List<String> pieces = new ArrayList<>();
        List<ShapeModel.Face> faces = new ArrayList<>();
        int[] reference = new int[texW * texH];
        int top = 0;
        boolean known = false;
        for (var e : built.entrySet()) {
            Built one = e.getValue();
            MobLayer layer = PaintKeys.mobLayer(e.getKey());
            int first = pieces.size();
            if (layer == null) pieces.addAll(one.pieces);
            else pieces.add(layer.label);
            for (ShapeModel.Face f : one.faces) faces.add(layer == null ? f : f.moved(first, top, LIFT));
            if (one.reference != null) for (int y = 0; y < one.texH; y++) System.arraycopy(one.reference, y * one.texW, reference, (top + y) * texW, one.texW);
            known |= one.reference != null;
            parts.add(new Part(e.getKey(), top, one.texW, one.texH));
            top += one.texH;
        }
        return new Result(ShapeModel.mob(texW, texH, pieces, faces), known ? reference : null, parts);
    }

    private static @Nullable Built build(Body body) {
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
        return faces.isEmpty() ? null : new Built(texW, texH, pieces, faces, reference);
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
