package com.paintedvoid.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

/** Shows what an unpainted mob, block or item looks like with the current options. It works without a world. */
final class LookPreview extends AbstractWidget {
    private static final Identifier MOB = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png"), BLOCK = Identifier.withDefaultNamespace("textures/block/stone.png"),
            ITEM = Identifier.withDefaultNamespace("textures/item/diamond_sword.png");
    private static final int FULL_LIGHT = 0xF000F0;

    private final Look.Kind kind;

    LookPreview(Look.Kind kind, int width, int height, Component name) {
        super(0, 0, width, height, name);
        this.kind = kind;
        active = false; // there's nothing to click
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor ctx) {
        ctx.fill(getX(), getY(), getRight(), getBottom(), 0xFF000000);
        ctx.fillGradient(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, 0xFF8A8F98, 0xFF5A5F68);
        ctx.guiRenderState.addPicturesInPictureState(new Picture(kind, getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, ctx.scissorStack.peek()));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return false; }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}

    record Picture(Look.Kind kind, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea) implements PictureInPictureRenderState {
        /** GUI pixels for each block. */
        @Override
        public float scale() { return Math.min(x1 - x0, y1 - y0) * (kind == Look.Kind.ENTITY ? 0.52f : kind == Look.Kind.BLOCK ? 0.55f : 0.75f); }

        @Override
        public @Nullable ScreenRectangle bounds() { return PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea); }
    }

    static final class Renderer extends PictureInPictureRenderer<Picture> {
        private CreeperModel creeper;
        /** Which pixels of the item aren't clear. */
        private boolean[] solid;

        @Override
        public Class<Picture> getRenderStateClass() { return Picture.class; }

        @Override
        protected String getTextureLabel() { return "Void Paint preview"; }

        @Override
        protected float getTranslateY(int height, int guiScale) { return height / 2f; }

        /** Here y points down, like in the models of mobs. */
        @Override
        protected void renderToTexture(Picture picture, PoseStack pose, SubmitNodeCollector collector) {
            Minecraft client = Minecraft.getInstance();
            client.gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
            pose.rotate(Axis.XP.rotationDegrees(picture.kind == Look.Kind.ITEM ? 0 : 22));
            pose.rotate(Axis.YP.rotationDegrees((float) (35 + 20 * Math.sin(Util.getMillis() / 1500.0))));
            switch (picture.kind) {
                case ENTITY -> {
                    if (creeper == null) creeper = new CreeperModel(client.getEntityModels().bakeLayer(ModelLayers.CREEPER));
                    pose.translate(0, -11 / 16f, 0);
                    collector.submitModel(creeper, new CreeperRenderState(), pose, LookTypes.preview(Look.Kind.ENTITY, MOB), FULL_LIGHT, OverlayTexture.NO_OVERLAY, 0);
                }
                case BLOCK -> collector.submitCustomGeometry(pose, LookTypes.preview(Look.Kind.BLOCK, BLOCK), (at, out) -> box(at, out, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0, 0, 1, 1, true, true, true, true));
                case ITEM -> collector.submitCustomGeometry(pose, LookTypes.preview(Look.Kind.ITEM, ITEM), this::item);
            }
        }

        /** One box for every pixel, only with the sides that show. */
        private void item(PoseStack.Pose at, VertexConsumer out) {
            if (solid == null) solid = readItem();
            for (int i = 0; i < 256; i++) {
                if (!solid[i]) continue;
                int x = i % 16, y = i / 16;
                box(at, out, x / 16f - 0.5f, y / 16f - 0.5f, -1 / 32f, (x + 1) / 16f - 0.5f, (y + 1) / 16f - 0.5f, 1 / 32f, x / 16f, y / 16f, (x + 1) / 16f, (y + 1) / 16f,
                        isClear(x - 1, y), isClear(x + 1, y), isClear(x, y - 1), isClear(x, y + 1));
            }
        }

        private boolean isClear(int x, int y) { return x < 0 || y < 0 || x > 15 || y > 15 || !solid[y * 16 + x]; }

        private static boolean[] readItem() {
            boolean[] solid = new boolean[256];
            try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(ITEM).open(); NativeImage img = NativeImage.read(in)) {
                for (int i = 0; i < 256; i++) solid[i] = img.getPixel(i % 16 * img.getWidth() / 16, i / 16 * img.getHeight() / 16) >>> 24 != 0;
            } catch (IOException e) {
                PaintedVoid.LOGGER.warn("Could not read {}", ITEM, e);
            }
            return solid;
        }

        private static void box(PoseStack.Pose at, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1,
                                boolean left, boolean right, boolean top, boolean bottom) {
            float[] uv = {u0, v0, u1, v1};
            quad(at, out, new float[][]{{x0, y0, z1}, {x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}}, uv, 0, 0, 1);
            quad(at, out, new float[][]{{x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}}, uv, 0, 0, -1);
            if (left) quad(at, out, new float[][]{{x0, y0, z0}, {x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}}, uv, -1, 0, 0);
            if (right) quad(at, out, new float[][]{{x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}}, uv, 1, 0, 0);
            if (top) quad(at, out, new float[][]{{x0, y0, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}}, uv, 0, -1, 0);
            if (bottom) quad(at, out, new float[][]{{x0, y1, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}}, uv, 0, 1, 0);
        }

        private static void quad(PoseStack.Pose at, VertexConsumer out, float[][] corners, float[] uv, float nx, float ny, float nz) {
            for (int i = 0; i < 4; i++) {
                float[] c = corners[i];
                out.addVertex(at, c[0], c[1], c[2]).setColor(-1).setUv(uv[i < 2 ? 0 : 2], uv[i == 0 || i == 3 ? 1 : 3])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(at, nx, ny, nz);
            }
        }
    }
}
