package com.paintedvoid.client.compat;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.paintedvoid.client.Look;
import net.minecraft.client.Minecraft;
//? if >=1.21.6 {
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
//?}
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.creeper.CreeperModel;
//? if <26.2
/*import net.minecraft.client.renderer.MultiBufferSource;*/
//? if >=26.2
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=1.21.9
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
//? if >=1.21.6
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Something in 3D on a screen that has the look of an unpainted thing. */
public final class PreviewPicture {
    private PreviewPicture() {}

    private static final int FULL_LIGHT = 0xF000F0;
    private static CreeperModel creeper;

    /**
     * Draws it into a part of the screen.
     *
     * @param scale GUI pixels for each block
     * @param turn the y axis points down then, like in the models of mobs
     * @param shape adds the sides with their corners, or null for a creeper
     */
    public static void draw(Graphics ctx, Look.Kind kind, Identifier texture, int x0, int y0, int x1, int y1, float scale, Consumer<PoseStack> turn, @Nullable BiConsumer<PoseStack.Pose, VertexConsumer> shape) {
        //? if >=1.21.6 {
        ctx.vanilla().guiRenderState.addPicturesInPictureState(new State(kind, texture, turn, shape, x0, y0, x1, y1, scale, ctx.vanilla().scissorStack.peek()));
        //?} else {
        /*var gui = ctx.vanilla();
        var pose = gui.pose();
        gui.enableScissor(x0, y0, x1, y1);
        pose.pushPose();
        // in front of everything else here, but behind tooltips
        pose.translate((x0 + x1) / 2f, (y0 + y1) / 2f, 150);
        pose.scale(scale, scale, -scale);
        turn.accept(pose);
        gui.flush();
        Lighting.setupForEntityInInventory();
        //? if >=1.21.2 {
        gui.drawSpecial(buffers -> draw(buffers, pose, kind, texture, shape));
        //?} else
        /^draw(gui.bufferSource(), pose, kind, texture, shape);^/
        gui.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
        gui.disableScissor();
        *///?}
    }

    private static CreeperModel creeper() {
        if (creeper == null) creeper = new CreeperModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.CREEPER));
        return creeper;
    }

    //? if <26.2 {
    /*private static void draw(MultiBufferSource buffers, PoseStack pose, Look.Kind kind, Identifier texture, @Nullable BiConsumer<PoseStack.Pose, VertexConsumer> shape) {
        VertexConsumer buffer = buffers.getBuffer(LookTypes.preview(kind, texture));
        if (shape == null) creeper().renderToBuffer(pose, buffer, FULL_LIGHT, OverlayTexture.NO_OVERLAY, -1);
        else shape.accept(pose.last(), buffer);
    }
    *///?}

    //? if >=1.21.6 {
    record State(Look.Kind kind, Identifier texture, Consumer<PoseStack> turn, @Nullable BiConsumer<PoseStack.Pose, VertexConsumer> shape, int x0, int y0, int x1, int y1, float scale,
                 @Nullable ScreenRectangle scissorArea) implements PictureInPictureRenderState {
        @Override
        public @Nullable ScreenRectangle bounds() { return PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea); }
    }

    static final class Renderer extends PictureInPictureRenderer<State> {
        @Override
        public Class<State> getRenderStateClass() { return State.class; }

        @Override
        protected String getTextureLabel() { return "Void Paint preview"; }

        @Override
        protected float getTranslateY(int height, int guiScale) { return height / 2f; }

        //? if >=26.2 {
        @Override
        protected void renderToTexture(State picture, PoseStack pose, SubmitNodeCollector collector) {
            Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
            picture.turn.accept(pose);
            var type = LookTypes.preview(picture.kind, picture.texture);
            if (picture.shape == null) new Drawing(collector).model(new PosedModel(creeper(), new CreeperRenderState(), pose), type, FULL_LIGHT, OverlayTexture.NO_OVERLAY, -1, 0);
            else collector.submitCustomGeometry(pose, type, picture.shape::accept);
        }
        //?} else {
        /*Renderer(MultiBufferSource.BufferSource bufferSource) { super(bufferSource); }

        @Override
        protected void renderToTexture(State picture, PoseStack pose) {
            Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
            picture.turn.accept(pose);
            draw(bufferSource, pose, picture.kind, picture.texture, picture.shape);
        }
        *///?}
    }
    //?}
}
