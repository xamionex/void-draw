package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.compat.Images;
import com.paintedvoid.client.compat.Textures;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.io.IOException;
import java.nio.ByteBuffer;

/** What the shaders need to know about the chosen looks (see look.glsl). LookUniforms hands it to them. */
public final class LookData {
    private LookData() {}

    /** In bytes. */
    public static final int SIZE = 2 * 16 * Float.BYTES + 5 * 4 * Float.BYTES;
    public static final Identifier SHEET = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "looks");
    private static final int SHEET_WIDTH = 384, SHEET_HEIGHT = 256;
    /** How long the world border takes to look the same again. */
    private static final int BORDER_MILLIS = 3000;
    private static volatile boolean sheetChanged = true;

    /**
     * What the camera sees.
     *
     * @param top the color of the sky above
     * @param horizon the color of the fog
     * @param time of the day, from 0 to 1
     */
    public record View(Matrix4fc viewRotation, Matrix4fc projection, Vec3 camera, Vector3fc top, Vector3fc horizon, float time, int width, int height) {
        /** For menus without a world behind them. */
        public static View menu(int width, int height) {
            return new View(new Matrix4f(), new Matrix4f(), Vec3.ZERO, new Vector3f(0.47f, 0.65f, 1), new Vector3f(0.75f, 0.85f, 1), Util.getMillis() % 1_200_000L / 1_200_000f, width, height);
        }

        public static Vector3f color(int rgb) { return new Vector3f((rgb >> 16 & 0xFF) / 255f, (rgb >> 8 & 0xFF) / 255f, (rgb & 0xFF) / 255f); }
    }

    /** In the same order as in look.glsl. @param onlySky whatever the player chose */
    public static void write(ByteBuffer out, View view, boolean onlySky) {
        write(out, new Matrix4f(view.viewRotation).invert());
        write(out, view.top.x(), view.top.y(), view.top.z(), 1);
        write(out, view.horizon.x(), view.horizon.y(), view.horizon.z(), 1);
        write(out, (float) Mth.positiveModulo(view.camera.x, 2), (float) Mth.positiveModulo(view.camera.y, 2), (float) Mth.positiveModulo(view.camera.z, 2), Util.getMillis() % BORDER_MILLIS / (float) BORDER_MILLIS);
        write(out, view.width, view.height, view.time, 0);
        for (Look.Kind kind : new Look.Kind[]{Look.Kind.BLOCK, Look.Kind.ENTITY, Look.Kind.ITEM}) out.putInt((onlySky ? Look.INVISIBLE : PersonalOptions.look(kind)).ordinal());
        out.putInt(0);
        write(out, new Matrix4f(view.projection).mul(view.viewRotation).invert());
    }

    private static void write(ByteBuffer out, float... values) { for (float value : values) out.putFloat(value); }

    private static void write(ByteBuffer out, Matrix4f matrix) { write(out, matrix.get(new float[16])); }

    // ------------------------------------------------------------------ pictures

    /** A drawing changed, or the resource packs did. */
    static void updateSheet() { sheetChanged = true; }

    /** The places are the same as in look.glsl. */
    public static void uploadSheet() {
        if (!sheetChanged) return;
        sheetChanged = false;
        NativeImage img = new NativeImage(SHEET_WIDTH, SHEET_HEIGHT, true);
        copy(img, "entity/end_portal/end_portal", "entity/end_portal", 0, 0, 256);
        copy(img, "environment/end_sky", null, 256, 0, 128);
        copy(img, "misc/forcefield", null, 256, 128, 16);
        copy(img, "environment/celestial/moon/full_moon", "environment/moon_phases", 256, 144, 32);
        copy(img, "environment/celestial/sun", "environment/sun", 288, 144, 32);
        for (int number = 1; number <= Look.CUSTOMS; number++) {
            int[] px = CustomLooks.get(number);
            for (int i = 0; i < px.length; i++) Images.set(img, 256 + 16 * number + i % 16, 128 + i / 16, px[i]);
        }
        Textures.add(SHEET, img);
    }

    /** @param before what the texture was called in older versions, or null if it never had another name */
    private static void copy(NativeImage to, String texture, String before, int x0, int y0, int size) {
        var resources = Minecraft.getInstance().getResourceManager();
        Identifier file = file(texture);
        boolean old = before != null && resources.getResource(file).isEmpty();
        if (old) file = file(before);
        try (var in = resources.getResourceOrThrow(file).open(); NativeImage img = NativeImage.read(in)) {
            // all phases of the moon used to be in one picture, which starts with the full moon
            int width = img.getWidth(), height = img.getHeight();
            if (width == 2 * height) width = height /= 2;
            for (int y = 0; y < size; y++)
                for (int x = 0; x < size; x++) Images.set(to, x0 + x, y0 + y, Images.get(img, x * width / size, y * height / size));
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", file, e);
        }
    }

    private static Identifier file(String texture) { return Identifier.withDefaultNamespace("textures/" + texture + ".png"); }
}
