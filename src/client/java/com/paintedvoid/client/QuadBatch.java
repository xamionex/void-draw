package com.paintedvoid.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.floats.FloatList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/**
 * Any number of coloured shapes that count as a single GUI element. The GUI compares every new element
 * with all earlier ones, so drawing each pixel of a painting on its own would be very slow.
 */
final class QuadBatch implements GuiElementRenderState {
    private final FloatList positions = new FloatArrayList();
    private final IntList colors = new IntArrayList();
    private final Matrix3x2f pose;
    private final ScreenRectangle bounds;
    private final @Nullable ScreenRectangle scissor;

    private QuadBatch(Matrix3x2f pose, ScreenRectangle bounds, @Nullable ScreenRectangle scissor) {
        this.pose = pose;
        this.bounds = bounds;
        this.scissor = scissor;
    }

    /** Shapes can be added until the frame is finished. They're all below whatever is drawn after this call. */
    static QuadBatch start(GuiGraphicsExtractor ctx) {
        return add(ctx, new QuadBatch(new Matrix3x2f(ctx.pose()), new ScreenRectangle(0, 0, ctx.guiWidth(), ctx.guiHeight()), null));
    }

    /** Cuts off everything outside of this area. */
    static QuadBatch start(GuiGraphicsExtractor ctx, ScreenRectangle area) {
        return add(ctx, new QuadBatch(new Matrix3x2f(ctx.pose()), area, area));
    }

    private static QuadBatch add(GuiGraphicsExtractor ctx, QuadBatch batch) {
        ctx.guiRenderState.addGuiElement(batch);
        return batch;
    }

    private void vertex(float x, float y, int color) {
        positions.add(x);
        positions.add(y);
        colors.add(color);
    }

    void fill(float x0, float y0, float x1, float y1, int color) {
        fillGradient(x0, y0, x1, y1, color, color);
    }

    void fillGradient(float x0, float y0, float x1, float y1, int top, int bottom) {
        vertex(x0, y0, top);
        vertex(x0, y1, bottom);
        vertex(x1, y1, bottom);
        vertex(x1, y0, top);
    }

    void border(float x, float y, float w, float h, int color) {
        fill(x, y, x + w, y + 1, color);
        fill(x, y + h - 1, x + w, y + h, color);
        fill(x, y + 1, x + 1, y + h - 1, color);
        fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** The corners can go round either way, so it shows whichever way it faces. */
    void quad(float[] a, float[] b, float[] c, float[] d, int color) {
        boolean clockwise = (c[0] - a[0]) * (d[1] - b[1]) > (c[1] - a[1]) * (d[0] - b[0]);
        float[] second = clockwise ? d : b, fourth = clockwise ? b : d;
        vertex(a[0], a[1], color);
        vertex(second[0], second[1], color);
        vertex(c[0], c[1], color);
        vertex(fourth[0], fourth[1], color);
    }

    void line(float[] a, float[] b, float w, int color) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) return;
        float nx = -dy / len * w / 2, ny = dx / len * w / 2;
        quad(new float[]{a[0] + nx, a[1] + ny}, new float[]{b[0] + nx, b[1] + ny},
                new float[]{b[0] - nx, b[1] - ny}, new float[]{a[0] - nx, a[1] - ny}, color);
    }

    @Override
    public void buildVertices(VertexConsumer vc) {
        for (int i = 0; i < colors.size(); i++)
            vc.addVertexWith2DPose(pose, positions.getFloat(2 * i), positions.getFloat(2 * i + 1)).setColor(colors.getInt(i));
    }

    @Override public GuiPipeline pipeline() { return GuiPipeline.DEFAULT; }
    @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    @Override public @Nullable ScreenRectangle scissorArea() { return scissor; }
    @Override public ScreenRectangle bounds() { return bounds; }
}
