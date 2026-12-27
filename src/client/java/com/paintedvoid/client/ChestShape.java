package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.MultiblockChestResources;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.special.ChestSpecialRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.joml.Vector3fc;

import java.io.IOException;
import java.util.*;

/**
 * Puts paintings on chests. They have no block model, the game draws them with a model and a texture of their own.
 * They're painted on six faces like other blocks, and this makes the texture for the model out of those.
 * Everything here is for a chest that faces north, like the default state of the block.
 */
public final class ChestShape {
    private ChestShape() {}

    /** The block that the render state of a chest belongs to, if it doesn't have its normal look. */
    public static final RenderStateDataKey<Block> CHANGED = RenderStateDataKey.create(() -> "Void Draw chest");
    private static final int N = PaintKeys.SIZE, W = 64;
    private static final Map<ChestType, List<Side>> SIDES = new EnumMap<>(ChestType.class);
    private static ChestModel itemModel;

    /** One side of a box of the model. @param texture where it is in the texture, with corners from 0 to 16 across the block */
    private record Side(String part, ShapeModel.Face texture, float[][] corners, Direction direction) {
        /** The pixel of the painting for a pixel of the texture. */
        int pixel(int u, int v) {
            float[] at = onFace(texture.at(u + 0.5f, v + 0.5f), direction);
            int x = Math.clamp((int) Math.floor(at[0]), 0, N - 1), y = Math.clamp((int) Math.floor(at[1]), 0, N - 1);
            return direction.ordinal() * PaintKeys.PIXELS + y * N + x;
        }

        /** How far out it is. */
        float depth() {
            float at = corners[0][direction.getAxis().ordinal()];
            return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? at : -at;
        }

        /** Hidden while the chest is closed. */
        boolean isInside() {
            return part.endsWith("bottom") && direction == Direction.UP || part.endsWith("lid") && direction == Direction.DOWN
                    || part.endsWith("lock") && direction == Direction.SOUTH;
        }
    }

    public static boolean isChest(Block block) {
        return block instanceof ChestBlock || block instanceof EnderChestBlock;
    }

    /** Is it painted or hidden? */
    public static boolean isChanged(Block block) {
        return isChest(block) && (PaintFlag.painted(block) || !PaintFlag.visible(block));
    }

    static synchronized void clearCache() {
        SIDES.clear();
        itemModel = null;
    }

    static synchronized ChestModel itemModel() {
        if (itemModel == null) itemModel = new ChestModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.CHEST));
        return itemModel;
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

    private static synchronized List<Side> sides(ChestType type) {
        return SIDES.computeIfAbsent(type, t -> {
            List<Side> out = new ArrayList<>();
            Minecraft.getInstance().getEntityModels().bakeLayer(ChestRenderer.LAYERS.select(t)).visit(new PoseStack(), (pose, path, index, cube) -> {
                for (var polygon : cube.polygons) {
                    float[][] corners = new float[4][], uv = new float[4][];
                    for (int i = 0; i < 4; i++) {
                        var vertex = polygon.vertices()[i];
                        float[] p = ShapeModel.toPx(pose.pose(), vertex.x(), vertex.y(), vertex.z());
                        // the model faces south
                        corners[i] = new float[]{N - p[0], p[1], N - p[2]};
                        uv[i] = new float[]{ShapeModel.snap(vertex.u() * W), ShapeModel.snap(vertex.v() * W)};
                    }
                    ShapeModel.Face texture = ShapeModel.quad(corners, uv);
                    Vector3fc n = polygon.normal();
                    if (texture != null) out.add(new Side(path, texture, corners, Direction.getApproximateNearest(-n.x(), n.y(), -n.z())));
                }
            });
            return out;
        });
    }

    /** The texture for one kind of chest. */
    static int[] texture(int[] px, ChestType type) {
        int[] out = new int[W * W];
        for (Side s : sides(type))
            for (int v = s.texture.vMin(); v < s.texture.vMax(); v++)
                for (int u = s.texture.uMin(); u < s.texture.uMax(); u++) out[v * W + u] = px[s.pixel(u, v)];
        return out;
    }

    /** The pixels that show on a single chest or on either half of a large one. */
    static BitSet used() {
        BitSet out = new BitSet();
        for (ChestType type : ChestType.values())
            for (Side s : sides(type))
                for (int v = s.texture.vMin(); v < s.texture.vMax(); v++)
                    for (int u = s.texture.uMin(); u < s.texture.uMax(); u++) out.set(s.pixel(u, v));
        return out;
    }

    /** The outside of a single chest, for the painter. */
    static List<ShapeModel.Face> outside() {
        List<ShapeModel.Face> out = new ArrayList<>();
        for (Side s : sides(ChestType.SINGLE)) {
            if (s.isInside()) continue;
            float[][] corners = new float[4][], uv = new float[4][];
            int face = s.direction.ordinal();
            for (int i = 0; i < 4; i++) {
                float[] p = s.corners[i], at = onFace(p, s.direction);
                corners[i] = new float[]{p[0] - 8, p[1] - 8, p[2] - 8};
                uv[i] = new float[]{at[0] + PaintKeys.tileX(face), at[1] + PaintKeys.tileY(face)};
            }
            ShapeModel.Face f = ShapeModel.quad(corners, uv);
            if (f != null) out.add(f);
        }
        return out;
    }

    private static MultiblockChestResources<Identifier> normalTextures(Block block) {
        if (block instanceof CopperChestBlock copper) return ChestSpecialRenderer.COPPER.pick(copper.getState());
        if (block instanceof EnderChestBlock) return new MultiblockChestResources<>(ChestSpecialRenderer.ENDER_CHEST, ChestSpecialRenderer.ENDER_CHEST, ChestSpecialRenderer.ENDER_CHEST);
        return block instanceof TrappedChestBlock ? ChestSpecialRenderer.TRAPPED : ChestSpecialRenderer.REGULAR;
    }

    /** The file with the normal look of a chest. */
    public static Identifier normalTexture(Block block, ChestType type) {
        return Sheets.CHEST_MAPPER.apply(normalTextures(block).select(type)).texture().withPath(path -> "textures/" + path + ".png");
    }

    /** The normal look, laid out like a painting (for tracing). Large chests only fill in what a single one leaves empty. */
    static int[] reference(Block block) throws IOException {
        int[] out = new int[6 * PaintKeys.PIXELS];
        for (ChestType type : ChestType.values()) {
            int[] before = out.clone();
            List<Side> sides = new ArrayList<>(sides(type));
            sides.sort(Comparator.comparingDouble(Side::depth)); // the outermost ones cover the others
            Identifier file = normalTexture(block, type);
            try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).open(); NativeImage img = NativeImage.read(in)) {
                for (Side s : sides) {
                    if (type != ChestType.SINGLE && s.part.endsWith("lock")) continue; // it would be at the edge
                    for (int v = s.texture.vMin(); v < s.texture.vMax(); v++)
                        for (int u = s.texture.uMin(); u < s.texture.uMax(); u++) {
                            int pixel = s.pixel(u, v);
                            if (before[pixel] == 0) out[pixel] = img.getPixel(u * img.getWidth() / W, v * img.getHeight() / W);
                        }
                }
            }
        }
        return out;
    }
}
