package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.mixin.SkullBlockRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiblockChestResources;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.special.ChestSpecialRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.animal.golem.CopperGolemOxidationLevels;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.io.IOException;
import java.util.*;

/**
 * Puts paintings on blocks that the game draws with a model and a texture of their own instead of a block model, like chests and heads.
 * They're painted on six faces like other blocks, and this makes the textures for their models out of those (see ModelPaint for how they get there).
 * Everything here is for a block that faces north.
 */
public final class ModelShape {
    private static final int N = PaintKeys.SIZE;
    /** Models can stick out of their block by this much without being squeezed into it. */
    private static final float TOLERANCE = 0.5f;
    private static final Map<Identifier, ModelShape> CACHE = new HashMap<>();

    /**
     * A model with a texture of its own.
     * @param child the only part of the layers that belongs to it, or null for all of them
     * @param file its normal texture
     */
    record Piece(String name, List<ModelLayerLocation> layers, String child, Transformation position, int texW, int texH, Identifier file) {}

    /** One side of a box. @param texture where it is in the texture, with corners from 0 to 16 across a face of the painting */
    private record Side(Piece piece, String part, ShapeModel.Face texture, float[][] corners, float[][] onFace, Direction direction) {
        /** The pixel of the painting for a pixel of the texture. */
        int pixel(int u, int v) {
            float[] at = texture.at(u + 0.5f, v + 0.5f);
            int x = Math.clamp((int) Math.floor(at[0]), 0, N - 1), y = Math.clamp((int) Math.floor(at[1]), 0, N - 1);
            return direction.ordinal() * PaintKeys.PIXELS + y * N + x;
        }

        /** How far out it is. */
        float depth() {
            float at = 0;
            for (float[] c : corners) at += c[direction.getAxis().ordinal()] / 4;
            return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? at : -at;
        }

        /** Can't be seen from the outside while the block is closed. */
        boolean isInside() {
            return part.endsWith("bottom") && direction == Direction.UP || (part.endsWith("lid") || part.endsWith("top")) && direction == Direction.DOWN
                    || part.endsWith("lock") && direction == Direction.SOUTH;
        }

        /** Heads have a second layer around them. It only gets in the way of a painting, so it stays clear. */
        boolean isHat() { return part.endsWith("/hat"); }
    }

    private interface PixelAction { void accept(int u, int v, int pixel); }

    private final Block block;
    private final List<Piece> pieces;
    private final List<Side> sides = new ArrayList<>();
    /** Where the parts of a decorated pot are, because their textures don't tell which side they're for. */
    private final Map<PartPose, Piece> poses = new HashMap<>();

    private ModelShape(Block block) {
        this.block = block;
        this.pieces = pieces(block);
        for (Piece piece : pieces) addSides(piece);
        projectSides();
    }

    /** Is this a block that needs all this? */
    public static boolean isSpecial(Block block) {
        return block instanceof ChestBlock || block instanceof EnderChestBlock || block instanceof ShulkerBoxBlock || block instanceof AbstractBannerBlock
                || block instanceof AbstractSkullBlock skull && skull.getType() instanceof SkullBlock.Types
                || block instanceof BellBlock || block instanceof DecoratedPotBlock || block instanceof ConduitBlock || block instanceof CopperGolemStatueBlock;
    }

    /** Is it painted or hidden? */
    public static boolean isChanged(Block block) {
        return isSpecial(block) && (PaintFlag.painted(block) || !PaintFlag.visible(block));
    }

    /** @return null for blocks with a normal model */
    static synchronized ModelShape of(Block block) {
        return isSpecial(block) ? CACHE.computeIfAbsent(PaintKeys.of(block), k -> new ModelShape(block)) : null;
    }

    static synchronized void clearCache() { CACHE.clear(); }

    // ---------------------------------------------------------------- the models

    private static Identifier file(SpriteId sprite) { return sprite.texture().withPath(path -> "textures/" + path + ".png"); }

    private static List<Piece> pieces(Block block) {
        if (block instanceof ChestBlock || block instanceof EnderChestBlock) {
            List<Piece> out = new ArrayList<>();
            for (ChestType type : ChestType.values())
                out.add(new Piece(type.getSerializedName(), List.of(ChestRenderer.LAYERS.select(type)), null, ChestRenderer.modelTransformation(Direction.NORTH), 64, 64,
                        file(Sheets.CHEST_MAPPER.apply(chestTextures(block).select(type)))));
            return out;
        }
        if (block instanceof ShulkerBoxBlock box)
            return List.of(new Piece("body", List.of(ModelLayers.SHULKER_BOX), null, ShulkerBoxRenderer.modelTransform(Direction.UP), 64, 64,
                    file(box.getColor() == null ? Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION : Sheets.getShulkerBoxSprite(box.getColor()))));
        if (block instanceof AbstractBannerBlock)
            return List.of(new Piece("body", List.of(ModelLayers.STANDING_BANNER, ModelLayers.STANDING_BANNER_FLAG), null,
                    BannerRenderer.TRANSFORMATIONS.freeTransformations(8), 64, 64, file(Sheets.BANNER_BASE)));
        if (block instanceof BellBlock)
            return List.of(new Piece("body", List.of(ModelLayers.BELL), null, Transformation.IDENTITY, 32, 32, file(BellRenderer.BELL_TEXTURE)));
        if (block instanceof ConduitBlock)
            return List.of(new Piece("shell", List.of(ModelLayers.CONDUIT_SHELL), null, ConduitRenderer.DEFAULT_TRANSFORMATION, 32, 16, file(ConduitRenderer.SHELL_TEXTURE)),
                    new Piece("cage", List.of(ModelLayers.CONDUIT_CAGE), null, ConduitRenderer.DEFAULT_TRANSFORMATION, 32, 16, file(ConduitRenderer.ACTIVE_SHELL_TEXTURE)));
        if (block instanceof DecoratedPotBlock) {
            List<Piece> out = new ArrayList<>();
            Transformation position = DecoratedPotRenderer.modelTransformation(Direction.NORTH);
            for (String part : new String[]{"neck", "top", "bottom"})
                out.add(new Piece(part, List.of(ModelLayers.DECORATED_POT_BASE), part, position, 32, 32, file(Sheets.DECORATED_POT_BASE)));
            for (String part : new String[]{"front", "back", "left", "right"})
                out.add(new Piece(part, List.of(ModelLayers.DECORATED_POT_SIDES), part, position, 16, 16, file(Sheets.DECORATED_POT_SIDE)));
            return out;
        }
        if (block instanceof CopperGolemStatueBlock statue)
            return List.of(new Piece("body", List.of(ModelLayers.COPPER_GOLEM), null, CopperGolemStatueBlockRenderer.modelTransformation(Direction.NORTH), 64, 64,
                    CopperGolemOxidationLevels.getOxidationLevel(statue.getWeatheringState()).texture()));
        SkullBlock.Types type = (SkullBlock.Types) ((AbstractSkullBlock) block).getType();
        ModelLayerLocation layer = switch (type) {
            case SKELETON -> ModelLayers.SKELETON_SKULL;
            case WITHER_SKELETON -> ModelLayers.WITHER_SKELETON_SKULL;
            case PLAYER -> ModelLayers.PLAYER_HEAD;
            case ZOMBIE -> ModelLayers.ZOMBIE_HEAD;
            case CREEPER -> ModelLayers.CREEPER_HEAD;
            case DRAGON -> ModelLayers.DRAGON_SKULL;
            case PIGLIN -> ModelLayers.PIGLIN_HEAD;
        };
        int height = switch (type) {
            case SKELETON, WITHER_SKELETON, CREEPER -> 32;
            case PLAYER, ZOMBIE, PIGLIN -> 64;
            case DRAGON -> 256;
        };
        return List.of(new Piece("body", List.of(layer), null, SkullBlockRenderer.TRANSFORMATIONS.freeTransformations(0), Math.max(64, height), height,
                SkullBlockRendererAccessor.paintedvoid$getTextures().get(type)));
    }

    private static MultiblockChestResources<Identifier> chestTextures(Block block) {
        if (block instanceof CopperChestBlock copper) return ChestSpecialRenderer.COPPER.pick(copper.getState());
        if (block instanceof EnderChestBlock) return new MultiblockChestResources<>(ChestSpecialRenderer.ENDER_CHEST, ChestSpecialRenderer.ENDER_CHEST, ChestSpecialRenderer.ENDER_CHEST);
        return block instanceof TrappedChestBlock ? ChestSpecialRenderer.TRAPPED : ChestSpecialRenderer.REGULAR;
    }

    /** What the game is about to draw. @return null for something extra, like the patterns of a banner */
    Piece piece(ModelPart model, UvMapping texture) {
        Identifier sprite = texture instanceof TextureAtlasSprite s ? s.contents().name() : null;
        if (block instanceof ConduitBlock)
            return ConduitRenderer.SHELL_TEXTURE.texture().equals(sprite) ? pieces.get(0) : ConduitRenderer.ACTIVE_SHELL_TEXTURE.texture().equals(sprite) ? pieces.get(1) : null;
        if (block instanceof AbstractBannerBlock) return Sheets.BANNER_BASE.texture().equals(sprite) ? pieces.getFirst() : null;
        if (block instanceof DecoratedPotBlock) return poses.get(model.getInitialPose());
        if (pieces.size() == 1 || sprite == null) return pieces.getFirst();
        for (Piece piece : pieces) if (sprite.getPath().endsWith("_" + piece.name)) return piece;
        return pieces.getFirst();
    }

    private void addSides(Piece piece) {
        for (ModelLayerLocation layer : piece.layers) {
            ModelPart root = Minecraft.getInstance().getEntityModels().bakeLayer(layer);
            if (piece.child != null) {
                root = root.getChild(piece.child);
                poses.put(root.getInitialPose(), piece);
            }
            if (block instanceof CopperGolemStatueBlock) {
                // see CopperGolemStatueModel
                root.y = 0;
                root.zRot = (float) Math.PI;
            }
            PoseStack position = new PoseStack();
            position.mulPose(piece.position);
            root.visit(position, (pose, path, index, cube) -> {
                for (var polygon : cube.polygons) {
                    float[][] corners = new float[4][], uv = new float[4][];
                    for (int i = 0; i < 4; i++) {
                        var vertex = polygon.vertices()[i];
                        corners[i] = ShapeModel.toPx(pose.pose(), vertex.x(), vertex.y(), vertex.z());
                        uv[i] = new float[]{ShapeModel.snap(vertex.u() * piece.texW), ShapeModel.snap(vertex.v() * piece.texH)};
                    }
                    float[] out = ShapeModel.normal(corners);
                    ShapeModel.Face texture = ShapeModel.quad(corners, uv);
                    if (texture == null) continue;
                    String part = piece.child == null ? path : "/" + piece.child;
                    sides.add(new Side(piece, part, texture, corners, uv, Direction.getApproximateNearest(out[0], out[1], out[2])));
                }
            });
        }
    }

    // ---------------------------------------------------------------- the painting

    /** Finds out where each side is in the painting. Models that are larger than a block are squeezed into it, for example banners. */
    private void projectSides() {
        float[] move = new float[3], scale = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
            for (Side s : sides) {
                if (s.isHat()) continue;
                for (float[] c : s.corners) {
                    min = Math.min(min, c[axis]);
                    max = Math.max(max, c[axis]);
                }
            }
            boolean fits = min >= -TOLERANCE && max <= N + TOLERANCE;
            scale[axis] = fits ? 1 : Math.min(1, N / (max - min));
            move[axis] = fits ? 0 : scale[axis] < 1 || min < 0 ? -min : N - max;
        }
        sides.replaceAll(s -> {
            float[][] at = new float[4][];
            float x1 = N, y1 = N, x2 = 0, y2 = 0;
            for (int i = 0; i < 4; i++) {
                float[] p = new float[3];
                for (int axis = 0; axis < 3; axis++) p[axis] = Math.clamp((s.corners[i][axis] + move[axis]) * scale[axis], 0, N);
                at[i] = onFace(p, s.direction);
                x1 = Math.min(x1, at[i][0]);
                y1 = Math.min(y1, at[i][1]);
                x2 = Math.max(x2, at[i][0]);
                y2 = Math.max(y2, at[i][1]);
            }
            // turned parts get an upright rectangle too
            float[][] flat = new float[4][];
            for (int i = 0; i < 4; i++)
                flat[i] = new float[]{ShapeModel.snap(at[i][0] > (x1 + x2) / 2 ? x2 : x1), ShapeModel.snap(at[i][1] > (y1 + y2) / 2 ? y2 : y1), 0};
            return new Side(s.piece, s.part, ShapeModel.quad(flat, s.onFace), s.corners, flat, s.direction);
        });
    }

    /** Where a point is on a face, with the same directions as the textures of normal blocks. */
    private static float[] onFace(float[] p, Direction d) {
        return switch (d) {
            case UP -> new float[]{p[0], p[2]};
            case DOWN -> new float[]{p[0], N - p[2]};
            case NORTH -> new float[]{N - p[0], N - p[1]};
            case SOUTH -> new float[]{p[0], N - p[1]};
            case WEST -> new float[]{p[2], N - p[1]};
            case EAST -> new float[]{N - p[2], N - p[1]};
        };
    }

    private static void eachPixel(Side s, PixelAction action) {
        for (int v = Math.max(0, s.texture.vMin()); v < Math.min(s.piece.texH, s.texture.vMax()); v++)
            for (int u = Math.max(0, s.texture.uMin()); u < Math.min(s.piece.texW, s.texture.uMax()); u++) action.accept(u, v, s.pixel(u, v));
    }

    /** The texture for one of the models. */
    int[] texture(int[] px, Piece piece) {
        int[] out = new int[piece.texW * piece.texH];
        for (Side s : sides) if (s.piece == piece && !s.isHat()) eachPixel(s, (u, v, pixel) -> out[v * piece.texW + u] = px[pixel]);
        return out;
    }

    /** The pixels that show on any of the models. */
    BitSet used() {
        BitSet out = new BitSet();
        for (Side s : sides) if (!s.isHat()) eachPixel(s, (u, v, pixel) -> out.set(pixel));
        return out;
    }

    /** What the painter shows. Chests are single there, and conduits closed. */
    List<ShapeModel.Face> outside() {
        List<ShapeModel.Face> out = new ArrayList<>();
        for (Side s : sides) {
            if (s.isInside() || s.isHat() || !(block instanceof DecoratedPotBlock) && s.piece != pieces.getFirst()) continue;
            float[][] corners = new float[4][], uv = new float[4][];
            int face = s.direction.ordinal();
            for (int i = 0; i < 4; i++) {
                float[] p = s.corners[i];
                corners[i] = new float[]{p[0] - 8, p[1] - 8, p[2] - 8};
                uv[i] = new float[]{s.onFace[i][0] + PaintKeys.tileX(face), s.onFace[i][1] + PaintKeys.tileY(face)};
            }
            ShapeModel.Face f = ShapeModel.quad(corners, uv);
            if (f != null) out.add(f);
        }
        return out;
    }

    /** The normal look, laid out like a painting (for tracing). Later models only fill in what the ones before leave empty. */
    int[] reference() throws IOException {
        int[] out = new int[6 * PaintKeys.PIXELS];
        for (Piece piece : pieces) {
            int[] before = out.clone();
            List<Side> own = new ArrayList<>(sides);
            // the lock of a large chest would be at the edge
            own.removeIf(s -> s.piece != piece || piece != pieces.getFirst() && s.part.endsWith("lock"));
            own.sort(Comparator.comparingDouble(Side::depth)); // the outermost ones cover the others
            try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(piece.file).open(); NativeImage img = NativeImage.read(in)) {
                for (Side s : own) {
                    int tint = block instanceof AbstractBannerBlock banner && s.part.endsWith("flag") ? BannerRenderer.DYED_PATTERN_COLOR.pick(banner.getColor()) : -1;
                    eachPixel(s, (u, v, pixel) -> {
                        int color = img.getPixel(u * img.getWidth() / piece.texW, v * img.getHeight() / piece.texH);
                        if (before[pixel] == 0 && color >>> 24 != 0) out[pixel] = ARGB.multiply(color, tint);
                    });
                }
            }
        }
        return out;
    }
}
