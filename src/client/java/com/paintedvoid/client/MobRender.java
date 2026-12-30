package com.paintedvoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys.MobLayer;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.mixin.RenderSetupAccessor;
import com.paintedvoid.client.mixin.RenderTypeAccessor;
import com.paintedvoid.client.mixin.TextureBindingAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.entity.state.SulfurCubeRenderState;
import net.minecraft.client.renderer.entity.state.TropicalFishRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.item.DyeColor;

/**
 * How mobs look when the host wants them to be drawn.
 * Unpainted ones look like the sky or another look over it, the same way as blocks (see SkyBlocks): first they only block the view, and that before anything else is drawn.
 */
public final class MobRender {
    private MobRender() {}

    /** The key of the mob that a render state belongs to. */
    public static final RenderStateDataKey<Identifier> KEY = RenderStateDataKey.create(() -> "Void Paint key");
    /** Everything with this order is drawn right after the sky (see PreparedFrameMixin). */
    public static final int SKY_ORDER = -10_000;
    /** What the game uses for bodies that are invisible, but not to this player. */
    private static final int GHOST = 0x26FFFFFF;

    /** The key of a mob that doesn't have its normal look, or null. */
    private static Identifier changed(EntityRenderState state) {
        if (!ClientOptions.is(PaintOption.DRAW_MOBS)) return null;
        Identifier key = state.getData(KEY);
        return key != null && (ClientPaints.get(key) != null || ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS)) ? key : null;
    }

    /** Draws the body of a mob. @return false if it has its normal look */
    public static <S> boolean submit(SubmitNodeCollector collector, Model<? super S> model, S modelState, EntityRenderState state,
                                     PoseStack pose, Identifier normalTexture, int light, int overlay, int outline) {
        Identifier key = changed(state);
        if (key == null) return false;
        Identifier paint = ShapeTextures.mob(key);
        // clear pixels of a painted mob have the look of unpainted ones too
        if (ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS) && !state.isInvisible)
            submitLook(Look.Kind.ENTITY, collector, model, modelState, pose, normalTexture, light, overlay);
        if (paint != null) {
            RenderType type = state.isInvisible ? RenderTypes.entityTranslucentCull(paint) : RenderTypes.entityCutout(paint);
            collector.submitModel(model, modelState, pose, type, light, overlay, state.isInvisible ? GHOST : -1, null, outline);
        } else if (outline != 0) {
            collector.submitModel(model, modelState, pose, RenderTypes.outline(normalTexture), light, overlay, -1, null, outline);
        }
        return true;
    }

    /** Draws a model with the look of unpainted blocks or mobs. */
    static <S> void submitLook(Look.Kind kind, SubmitNodeCollector collector, Model<? super S> model, S modelState, PoseStack pose, Identifier normalTexture, int light, int overlay) {
        collector.order(SKY_ORDER).submitModel(model, modelState, pose, LookTypes.model(kind, normalTexture), light, overlay, -1, null, 0);
    }

    // ------------------------------------------------------------------ what mobs wear

    /** What's being drawn right now. Layers draw themselves in many ways, so only the texture is swapped in the end. */
    private record Worn(SubmitNodeCollector collector, Identifier paint, boolean tinted) {}

    private static Worn worn;

    /** @return null if it can't be painted on its own */
    public static MobLayer layerOf(RenderLayer<?, ?> layer, EntityRenderState state) {
        return switch (layer) {
            case SheepWoolLayer l -> MobLayer.WOOL;
            case SlimeOuterLayer l -> MobLayer.OUTSIDE;
            case DrownedOuterLayer l -> MobLayer.CLOTHES;
            case SkeletonClothingLayer<?, ?> l -> MobLayer.CLOTHES;
            case FrostbiteOuterLayer l -> MobLayer.CLOTHES;
            case HorseMarkingLayer l -> MobLayer.MARKINGS;
            case WolfCollarLayer l -> MobLayer.COLLAR;
            case CatCollarLayer l -> MobLayer.COLLAR;
            case TropicalFishPatternLayer l when state instanceof TropicalFishRenderState fish ->
                    fish.pattern.base() == TropicalFish.Base.SMALL ? MobLayer.SMALL_PATTERN : MobLayer.LARGE_PATTERN;
            default -> null;
        };
    }

    /** Draws a layer with its painting, or with the look of unpainted mobs. */
    public static void drawLayer(RenderLayer<?, ?> layer, EntityRenderState state, SubmitNodeCollector collector, Runnable drawing) {
        MobLayer kind = ClientOptions.is(PaintOption.DRAW_MOBS) && ClientPaints.knowsMobLayers() && !state.isInvisible ? layerOf(layer, state) : null;
        Identifier body = kind == null ? null : state.getData(KEY);
        if (body == null) {
            if (!hidesLayer(layer, state)) drawing.run();
            return;
        }
        Identifier paint = ShapeTextures.mob(kind.of(body));
        if (paint == null && !ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS)) {
            drawing.run();
            return;
        }
        // white wool isn't quite white in the game, but it should have the colors of the painting
        boolean dyed = state instanceof SheepRenderState sheep && (sheep.isJebSheep || sheep.woolColor != DyeColor.WHITE);
        worn = new Worn(collector, paint, dyed);
        try {
            drawing.run();
        } finally {
            worn = null;
        }
    }

    /** The game is about to draw a model. @return whether it was drawn in another way instead */
    public static <S> boolean replaceLayer(OrderedSubmitNodeCollector to, Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint, int outline) {
        if (MobShape.isCapturing()) {
            MobShape.captureLayer(model, state, pose, textureOf(type), tint);
            return true;
        }
        Worn layer = worn;
        Identifier texture = layer == null ? null : textureOf(type);
        if (texture == null) return false;
        worn = null; // these are drawn as they are
        try {
            if (layer.paint != null) {
                to.submitModel(model, state, pose, RenderTypes.entityCutout(layer.paint), light, overlay, layer.tinted ? tint : -1, null, outline);
            } else {
                submitLook(Look.Kind.ENTITY, layer.collector, model, state, pose, texture, light, overlay);
                if (outline != 0) to.submitModel(model, state, pose, RenderTypes.outline(texture), light, overlay, -1, null, outline);
            }
            return true;
        } finally {
            worn = layer;
        }
    }

    private static Identifier textureOf(RenderType type) {
        Object binding = ((RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).paintedvoid$state()).paintedvoid$textures().get("Sampler0");
        return binding == null ? null : ((TextureBindingAccessor) binding).paintedvoid$location();
    }

    /** Layers that are part of the normal look of a mob, like wool and glowing eyes. Armour, held items and such still show. */
    public static boolean hidesLayer(RenderLayer<?, ?> layer, EntityRenderState state) {
        if (changed(state) == null) return false;
        if (layer instanceof SulfurCubeInnerLayer) return !(state instanceof SulfurCubeRenderState cube) || cube.containedBlock.isEmpty();
        return layer instanceof EyesLayer || layer instanceof LivingEntityEmissiveLayer || layer instanceof BreezeEyesLayer || layer instanceof BreezeWindLayer
                || layer instanceof SheepWoolLayer || layer instanceof SheepWoolUndercoatLayer || layer instanceof CatCollarLayer || layer instanceof WolfCollarLayer
                || layer instanceof VillagerProfessionLayer || layer instanceof SlimeOuterLayer || layer instanceof TropicalFishPatternLayer
                || layer instanceof HorseMarkingLayer || layer instanceof SkeletonClothingLayer || layer instanceof DrownedOuterLayer
                || layer instanceof FrostbiteOuterLayer || layer instanceof IronGolemCrackinessLayer;
    }
}
