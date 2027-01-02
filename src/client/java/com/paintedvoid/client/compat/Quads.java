package com.paintedvoid.client.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=26.4
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
//? if >=1.21.6 {
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
//?}
//? if >=1.21.6 <26.4
/*import net.minecraft.client.renderer.RenderPipelines;*/
//? if <1.21.6
/*import net.minecraft.client.renderer.RenderType;*/
//? if >=1.21.6 {
import org.joml.Matrix3x2f;
//?} else
/*import org.joml.Matrix4f;*/
import org.jspecify.annotations.Nullable;

/** Shapes with four corners in any place, which the game can't draw itself. They all come in front of what was drawn before draw(). */
public final class Quads {
    private final FloatArrayList corners = new FloatArrayList();
    private final IntArrayList colors = new IntArrayList();

    /** The corners have to go around against the clock, or nothing is drawn. */
    public void add(float x0, float y0, int color0, float x1, float y1, int color1, float x2, float y2, int color2, float x3, float y3, int color3) {
        //? if <1.21.6 {
        /*if (started != null && waiting != this) {
            drawWaiting();
            waiting = this;
        }
        *///?}
        for (float f : new float[]{x0, y0, x1, y1, x2, y2, x3, y3}) corners.add(f);
        for (int color : new int[]{color0, color1, color2, color3}) colors.add(color);
    }

    /** From now on everything that's added shows up by itself, below what's drawn after it. That's one element for the GUI, which compares every new one with all others from 1.21.6 on. */
    public static Quads start(Graphics ctx) { return start(ctx, null); }

    /** Cuts off everything outside of this area. */
    public static Quads start(Graphics ctx, @Nullable ScreenRectangle area) {
        Quads quads = new Quads();
        //? if >=1.21.6 {
        quads.submit(ctx.vanilla(), area != null ? area : new ScreenRectangle(0, 0, ctx.guiWidth(), ctx.guiHeight()), area != null);
        //?} else {
        /*quads.started = ctx.vanilla();
        quads.area = area;
        quads.pose = new Matrix4f(quads.started.pose().last().pose());
        *///?}
        return quads;
    }

    /** @param area where all of them are */
    public void draw(GuiGraphicsExtractor ctx, ScreenRectangle area) {
        if (colors.isEmpty()) return;
        //? if >=1.21.6 {
        submit(ctx, area, false);
        //?} else {
        /*drawWaiting();
        draw(ctx, ctx.pose().last().pose());
        *///?}
    }

    /** Has to come before anything else that's drawn without the class Graphics, and at the end. There's only something to do in versions that draw everything right away. */
    static void drawWaiting() {
        //? if <1.21.6 {
        /*Quads quads = waiting;
        waiting = null;
        if (quads == null) return;
        ScreenRectangle area = quads.area;
        if (area != null) quads.started.enableScissor(area.left(), area.top(), area.right(), area.bottom());
        quads.draw(quads.started, quads.pose);
        if (area != null) quads.started.disableScissor();
        quads.corners.clear();
        quads.colors.clear();
        *///?}
    }

    //? if >=1.21.6 {
    private void submit(GuiGraphicsExtractor ctx, ScreenRectangle area, boolean cutsOff) {
        Matrix3x2f pose = new Matrix3x2f(ctx.pose());
        ScreenRectangle scissor = ctx.scissorStack.peek(), all = area.transformMaxBounds(pose), bounds = scissor == null ? all : scissor.intersection(all);
        if (bounds != null) ctx.guiRenderState.addGuiElement(new State(corners, colors, pose, cutsOff ? bounds : scissor, bounds));
    }

    private record State(FloatArrayList corners, IntArrayList colors, Matrix3x2f pose, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer vc/*? if <1.21.9 {*//*, float z*//*?}*/) {
            //? if <1.21.9 {
            /*// the game crashes if an element has no corners
            if (colors.isEmpty()) for (int i = 0; i < 4; i++) vc.addVertexWith2DPose(pose, 0, 0, z).setColor(0);
            *///?}
            for (int i = 0; i < colors.size(); i++) vc.addVertexWith2DPose(pose, corners.getFloat(2 * i), corners.getFloat(2 * i + 1)/*? if <1.21.9 {*//*, z*//*?}*/).setColor(colors.getInt(i));
        }

        //? if >=26.4 {
        @Override public GuiPipeline pipeline() { return GuiPipeline.DEFAULT; }
        //?} else
        /*@Override public com.mojang.blaze3d.pipeline.RenderPipeline pipeline() { return RenderPipelines.GUI; }*/
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }
    //?} else {
    /*/^* What was added to since the last time that something else was drawn, or null. ^/
    private static Quads waiting;

    private GuiGraphicsExtractor started;
    private ScreenRectangle area;
    private Matrix4f pose;

    private void draw(GuiGraphicsExtractor ctx, Matrix4f pose) {
        //? if >=1.21.2 {
        ctx.drawSpecial(source -> build(source.getBuffer(RenderType.gui()), pose));
        //?} else {
        /^build(ctx.bufferSource().getBuffer(RenderType.gui()), pose);
        ctx.flush();
        ^///?}
    }

    private void build(VertexConsumer vc, Matrix4f pose) {
        for (int i = 0; i < colors.size(); i++) vc.addVertex(pose, corners.getFloat(2 * i), corners.getFloat(2 * i + 1), 0).setColor(colors.getInt(i));
    }
    *///?}
}
