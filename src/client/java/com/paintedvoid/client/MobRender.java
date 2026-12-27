package com.paintedvoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintOption;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SulfurCubeRenderState;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;

import java.util.function.Function;

/**
 * How mobs look when the host wants them to be drawn.
 * Unpainted ones look like the sky, the same way as blocks (see SkyBlocks): they only block the view, and that before anything else is drawn.
 */
public final class MobRender {
    private MobRender() {}

    /** The key of the mob that a render state belongs to. */
    public static final RenderStateDataKey<Identifier> KEY = RenderStateDataKey.create(() -> "Void Draw key");
    /** Everything with this order is drawn right after the sky (see PreparedFrameMixin). */
    public static final int SKY_ORDER = -10_000;
    /** What the game uses for bodies that are invisible, but not to this player. */
    private static final int GHOST = 0x26FFFFFF;

    private static final EntityRenderPipelineVariant ONLY_BLOCKS_VIEW = new EntityRenderPipelineVariant("paintedvoid_sky", SkyBlocks.NO_COLOR,
            DepthStencilState.DEFAULT, EntityRenderPipelineVariant.Lighting.PER_FACE, false, true, true, false, false, false, false, false, false);
    private static final Function<Identifier, RenderType> SKY = Util.memoize(texture -> RenderType.create("paintedvoid_sky_mob",
            RenderSetup.nonOitBuilder(RenderPipelines.entity(new RenderPipelines.EntityParameters(ONLY_BLOCKS_VIEW, null)))
                    .withTexture("Sampler0", texture).useLightmap().useOverlay().createRenderSetup()));

    /** The key of a mob that doesn't have its normal look, or null. */
    private static Identifier changed(EntityRenderState state) {
        if (!ClientOptions.is(PaintOption.DRAW_MOBS)) return null;
        Identifier key = state.getData(KEY);
        return key != null && (ClientPaints.get(key) != null || ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS)) ? key : null;
    }

    /** Draws the body of a mob. @return false if it has its normal look */
    public static <S> boolean submit(SubmitNodeCollector collector, Model<? super S> model, S modelState, LivingEntityRenderState state,
                                     PoseStack pose, Identifier normalTexture, int light, int overlay, int outline) {
        Identifier key = changed(state);
        if (key == null) return false;
        Identifier paint = ShapeTextures.mob(key);
        // clear pixels of a painted mob show the sky too
        if (ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS) && !state.isInvisible)
            submitSky(collector, model, modelState, pose, normalTexture, light, overlay);
        if (paint != null) {
            RenderType type = state.isInvisible ? RenderTypes.entityTranslucentCull(paint) : RenderTypes.entityCutout(paint);
            collector.submitModel(model, modelState, pose, type, light, overlay, state.isInvisible ? GHOST : -1, null, outline);
        } else if (outline != 0) {
            collector.submitModel(model, modelState, pose, RenderTypes.outline(normalTexture), light, overlay, -1, null, outline);
        }
        return true;
    }

    /** Makes a model look like the sky. */
    public static <S> void submitSky(SubmitNodeCollector collector, Model<? super S> model, S modelState, PoseStack pose, Identifier normalTexture, int light, int overlay) {
        collector.order(SKY_ORDER).submitModel(model, modelState, pose, SKY.apply(normalTexture), light, overlay, -1, null, 0);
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
