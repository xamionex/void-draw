package com.paintedvoid.client.compat;

import com.paintedvoid.client.mixin.SkullBlockRendererAccessor;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.blockentity.BellRenderer;
import net.minecraft.client.renderer.blockentity.ConduitRenderer;
//? if <26.1
/*import net.minecraft.client.resources.model.ModelBakery;*/
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
//? if >=1.21.9
import net.minecraft.world.entity.animal.golem.CopperGolemOxidationLevels;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** The blocks that the game draws with a model and a texture of their own instead of a block model, like chests and heads. */
public final class SpecialModels {
    private SpecialModels() {}

    /**
     * A model with a texture of its own.
     * @param child the only part of the layers that belongs to it, or null for all of them
     * @param position where it is in a block that faces north
     * @param file its normal texture
     */
    public record Piece(String name, List<ModelLayerLocation> layers, String child, Matrix4f position, int texW, int texH, Identifier file) {}

    public static boolean isSpecial(Block block) {
        return block instanceof ChestBlock || block instanceof EnderChestBlock || block instanceof ShulkerBoxBlock || block instanceof AbstractBannerBlock
                || block instanceof AbstractSkullBlock skull && skull.getType() instanceof SkullBlock.Types
                || block instanceof BellBlock || block instanceof DecoratedPotBlock || block instanceof ConduitBlock || isStatue(block) || isBed(block);
    }

    /** Beds are normal blocks since 26.2. Before that, they have a model whose texture is laid out like their painting. */
    private static boolean isBed(Block block) {
        //? if <26.2 {
        /*return block instanceof BedBlock;
        *///?} else
        return false;
    }

    /** Is it a copper golem? */
    public static boolean isStatue(Block block) {
        //? if >=1.21.9 {
        return block instanceof CopperGolemStatueBlock;
        //?} else {
        /*return false;
        *///?}
    }

    // the names that these have in their atlas
    public static final Identifier CONDUIT_SHELL = ConduitRenderer.SHELL_TEXTURE.texture(), CONDUIT_CAGE = ConduitRenderer.ACTIVE_SHELL_TEXTURE.texture();
    // the same names have another meaning before 26.1
    //? if >=26.1 {
    private static final SpriteId BANNER = Sheets.BANNER_BASE, DYED_BANNER = Sheets.BANNER_PATTERN_BASE;
    //?} else
    /*private static final SpriteId BANNER = ModelBakery.BANNER_BASE, DYED_BANNER = Sheets.BANNER_BASE;*/
    /** The wood and the cloth, and then the layer that gives the cloth its color. */
    public static final Identifier BANNER_BASE = BANNER.texture(), BANNER_COLOR = DYED_BANNER.texture();
    //? if >=26.1 {
    public static final SpriteId SHIELD = Sheets.SHIELD_BASE;
    //?} else
    /*public static final SpriteId SHIELD = ModelBakery.SHIELD_BASE;*/

    static Identifier file(SpriteId sprite) { return sprite.texture().withPath(path -> "textures/" + path + ".png"); }

    public static List<Piece> pieces(Block block) {
        if (block instanceof ChestBlock || block instanceof EnderChestBlock) {
            List<Piece> out = new ArrayList<>();
            for (ChestType type : ChestType.values()) {
                ModelLayerLocation layer = switch (type) {
                    case SINGLE -> ModelLayers.CHEST;
                    case LEFT -> ModelLayers.DOUBLE_CHEST_LEFT;
                    case RIGHT -> ModelLayers.DOUBLE_CHEST_RIGHT;
                };
                String half = type == ChestType.SINGLE || block instanceof EnderChestBlock ? "" : "_" + type.getSerializedName();
                out.add(new Piece(type.getSerializedName(), List.of(layer), null, new Matrix4f().translation(0.5f, 0, 0.5f).rotateY((float) -Math.PI).translate(-0.5f, 0, -0.5f), 64, 64,
                        Identifier.withDefaultNamespace("textures/entity/chest/" + chestTexture(block) + half + ".png")));
            }
            return out;
        }
        //? if <26.2 {
        /*if (block instanceof BedBlock bed)
            return List.of(new Piece("full", List.of(), null, new Matrix4f(), 64, 64, Identifier.withDefaultNamespace("textures/entity/bed/" + bed.getColor().getName() + ".png")));
        *///?}
        if (block instanceof ShulkerBoxBlock box) {
            Matrix4f position = new Matrix4f().translation(0.5f, 0.5f, 0.5f).scale(0.9995f).scale(1, -1, -1).translate(0, -1, 0);
            //? if >=1.21.2 {
            ModelLayerLocation layer = ModelLayers.SHULKER_BOX;
            //?} else {
            /*ModelLayerLocation layer = ModelLayers.SHULKER;
            *///?}
            return List.of(new Piece("body", List.of(layer), null, position, 64, 64,
                    file(box.getColor() == null ? Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION : Sheets.SHULKER_TEXTURE_LOCATION.get(box.getColor().getId()))));
        }
        if (block instanceof AbstractBannerBlock) {
            //? if >=1.21.4 {
            List<ModelLayerLocation> layers = List.of(ModelLayers.STANDING_BANNER, ModelLayers.STANDING_BANNER_FLAG);
            //?} else {
            /*List<ModelLayerLocation> layers = List.of(ModelLayers.BANNER);
            *///?}
            return List.of(new Piece("body", layers, null, new Matrix4f().translation(0.5f, 0, 0.5f).rotateY((float) -Math.PI).scale(2 / 3f, -2 / 3f, -2 / 3f), 64, 64, file(BANNER)));
        }
        if (block instanceof BellBlock) {
            //? if >=1.21.11 {
            SpriteId texture = BellRenderer.BELL_TEXTURE;
            //?} else {
            /*SpriteId texture = BellRenderer.BELL_RESOURCE_LOCATION;
            *///?}
            return List.of(new Piece("body", List.of(ModelLayers.BELL), null, new Matrix4f(), 32, 32, file(texture)));
        }
        if (block instanceof ConduitBlock) {
            Matrix4f middle = new Matrix4f().translation(0.5f, 0.5f, 0.5f);
            return List.of(new Piece("shell", List.of(ModelLayers.CONDUIT_SHELL), null, middle, 32, 16, file(ConduitRenderer.SHELL_TEXTURE)),
                    new Piece("cage", List.of(ModelLayers.CONDUIT_CAGE), null, middle, 32, 16, file(ConduitRenderer.ACTIVE_SHELL_TEXTURE)));
        }
        if (block instanceof DecoratedPotBlock) {
            List<Piece> out = new ArrayList<>();
            for (String part : new String[]{"neck", "top", "bottom"})
                out.add(new Piece(part, List.of(ModelLayers.DECORATED_POT_BASE), part, new Matrix4f(), 32, 32, file(Sheets.DECORATED_POT_BASE)));
            for (String part : new String[]{"front", "back", "left", "right"})
                out.add(new Piece(part, List.of(ModelLayers.DECORATED_POT_SIDES), part, new Matrix4f(), 16, 16, file(Sheets.DECORATED_POT_SIDE)));
            return out;
        }
        //? if >=1.21.9 {
        if (block instanceof CopperGolemStatueBlock statue)
            return List.of(new Piece("body", List.of(ModelLayers.COPPER_GOLEM), null, new Matrix4f().translation(0.5f, 0, 0.5f), 64, 64,
                    CopperGolemOxidationLevels.getOxidationLevel(statue.getWeatheringState()).texture()));
        //?}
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
        return List.of(new Piece("body", List.of(layer), null, new Matrix4f().translation(0.5f, 0, 0.5f).scale(-1, -1, 1), Math.max(64, height), height,
                SkullBlockRendererAccessor.paintedvoid$getTextures().get(type)));
    }

    private static String chestTexture(Block block) {
        //? if >=1.21.9 {
        if (block instanceof CopperChestBlock copper) return switch (copper.getState()) {
            case UNAFFECTED -> "copper";
            case EXPOSED -> "copper_exposed";
            case WEATHERED -> "copper_weathered";
            case OXIDIZED -> "copper_oxidized";
        };
        //?}
        return block instanceof EnderChestBlock ? "ender" : block instanceof TrappedChestBlock ? "trapped" : "normal";
    }

    /** Some parts only get to their place while the game draws them. */
    public static void pose(ModelPart model, Piece piece, Block block) {
        if (isStatue(block)) {
            model.y = 0;
            model.zRot = (float) Math.PI;
        }
        //? if <1.21.4 {
        /*if (block instanceof AbstractBannerBlock) model.getChild("flag").y = -32;
        *///?}
        //? if <1.21.2 {
        /*if (block instanceof AbstractSkullBlock skull && skull.getType() == SkullBlock.Types.DRAGON) {
            model.y = -0.374375f * 16;
            model.xScale = model.yScale = model.zScale = 0.75f;
        }
        *///?}
    }

    /** Is it only there for the mob, not for the block? */
    public static boolean isUnused(String part, Block block) { return block instanceof ShulkerBoxBlock && part.startsWith("/head"); }

    /** The color of the cloth. */
    public static int bannerColor(DyeColor color) {
        //? if >=26.4 {
        return BannerRenderer.DYED_PATTERN_COLOR.pick(color);
        //?} else {
        /*return color.getTextureDiffuseColor();
        *///?}
    }
}
