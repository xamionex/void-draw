package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.compat.Graphics;
import com.paintedvoid.client.compat.Images;
import com.paintedvoid.client.compat.PictureWidget;
import com.paintedvoid.client.compat.PreviewPicture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.io.IOException;

/** Shows what an unpainted mob, block or item looks like with the current options. It works without a world. */
final class LookPreview extends PictureWidget {
    private static final Identifier MOB = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png"), BLOCK = Identifier.withDefaultNamespace("textures/block/stone.png"),
            ITEM = Identifier.withDefaultNamespace("textures/item/diamond_sword.png");
    private static final int FULL_LIGHT = 0xF000F0;

    private final Look.Kind kind;
    /** Which pixels of the item aren't clear. */
    private static boolean[] solid;

    LookPreview(Look.Kind kind, int width, int height, Component name) {
        super(width, height, name);
        this.kind = kind;
    }

    @Override
    protected void draw(Graphics ctx) {
        ctx.fill(getX(), getY(), getRight(), getBottom(), 0xFF000000);
        ctx.fillGradient(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, 0xFF8A8F98, 0xFF5A5F68);
        int x0 = getX() + 1, y0 = getY() + 1, x1 = getRight() - 1, y1 = getBottom() - 1;
        float size = Math.min(x1 - x0, y1 - y0);
        switch (kind) {
            case ENTITY -> PreviewPicture.draw(ctx, kind, MOB, x0, y0, x1, y1, size * 0.52f, pose -> {
                turn(pose);
                pose.translate(0, -11 / 16f, 0);
            }, null);
            case BLOCK -> PreviewPicture.draw(ctx, kind, BLOCK, x0, y0, x1, y1, size * 0.55f, LookPreview::turn, (at, out) -> box(at, out, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0, 0, 1, 1, true, true, true, true));
            case ITEM -> PreviewPicture.draw(ctx, kind, ITEM, x0, y0, x1, y1, size * 0.75f, LookPreview::swing, LookPreview::item);
        }
    }

    private static void turn(PoseStack pose) {
        pose.rotate(Axis.XP.rotationDegrees(22));
        swing(pose);
    }

    private static void swing(PoseStack pose) { pose.rotate(Axis.YP.rotationDegrees((float) (35 + 20 * Math.sin(Util.getMillis() / 1500.0)))); }

    /** One box for every pixel, only with the sides that show. */
    private static void item(PoseStack.Pose at, VertexConsumer out) {
        if (solid == null) solid = readItem();
        for (int i = 0; i < 256; i++) {
            if (!solid[i]) continue;
            int x = i % 16, y = i / 16;
            box(at, out, x / 16f - 0.5f, y / 16f - 0.5f, -1 / 32f, (x + 1) / 16f - 0.5f, (y + 1) / 16f - 0.5f, 1 / 32f, x / 16f, y / 16f, (x + 1) / 16f, (y + 1) / 16f,
                    isClear(x - 1, y), isClear(x + 1, y), isClear(x, y - 1), isClear(x, y + 1));
        }
    }

    private static boolean isClear(int x, int y) { return x < 0 || y < 0 || x > 15 || y > 15 || !solid[y * 16 + x]; }

    private static boolean[] readItem() {
        boolean[] solid = new boolean[256];
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(ITEM).open(); NativeImage img = NativeImage.read(in)) {
            for (int i = 0; i < 256; i++) solid[i] = Images.get(img, i % 16 * img.getWidth() / 16, i / 16 * img.getHeight() / 16) >>> 24 != 0;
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
