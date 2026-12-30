package com.paintedvoid.client;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;

/** Hands the chosen looks to the shaders (see look.glsl). They get them in every render pass, next to what the game itself hands to all of its shaders. */
public final class LookUniforms {
    private LookUniforms() {}

    private static final String UNIFORM = "VoidPaintLook";
    static final String SAMPLER = "VoidPaintSheet";
    public static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform(UNIFORM, UniformType.UNIFORM_BUFFER).withUniform(SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final int SIZE = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putIVec4().putMat4f().get();

    private static final Identifier SHEET = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "looks");
    private static final int SHEET_WIDTH = 384, SHEET_HEIGHT = 256;
    private static final Vector3fc DAY_TOP = new Vector3f(0.47f, 0.65f, 1), DAY_HORIZON = new Vector3f(0.75f, 0.85f, 1);
    /** How long the world border takes to look the same again. */
    private static final int BORDER_MILLIS = 3000;

    private static GpuBuffer looks, onlySky;
    private static TextureResources sheet;
    private static volatile boolean sheetChanged = true;
    private static boolean skyOnly;

    /** A drawing changed, or the resource packs did. */
    static void updateSheet() { sheetChanged = true; }

    /** Once per frame, before anything is drawn. */
    public static void update(int width, int height, Vec3 camera) {
        if (sheetChanged) {
            sheetChanged = false;
            uploadSheet();
        }
        if (looks == null) {
            looks = RenderSystem.getDevice().createBuffer(() -> "Void Paint looks", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
            onlySky = RenderSystem.getDevice().createBuffer(() -> "Void Paint sky", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
        }
        write(looks, width, height, camera, PersonalOptions.look(Look.Kind.BLOCK), PersonalOptions.look(Look.Kind.ENTITY), PersonalOptions.look(Look.Kind.ITEM));
        write(onlySky, width, height, camera, Look.INVISIBLE, Look.INVISIBLE, Look.INVISIBLE);
    }

    private static void write(GpuBuffer buffer, int width, int height, Vec3 camera, Look block, Look entity, Look item) {
        var state = Minecraft.getInstance().gameRenderer.gameRenderState();
        var level = state.levelRenderState;
        boolean inLevel = state.shouldRenderLevel;
        Vector3fc top = inLevel && level.skyRenderState.skyColor != null ? level.skyRenderState.skyColor : DAY_TOP;
        Vector4f fog = level.cameraRenderState.fogData.color;
        Vector3fc horizon = inLevel ? new Vector3f(fog.x, fog.y, fog.z) : DAY_HORIZON;
        float time = inLevel ? (level.gameTime % 24000L + level.worldPartialTicks) / 24000 : Util.getMillis() % 1_200_000L / 1_200_000f;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, SIZE)
                    .putMat4f(new Matrix4f(level.cameraRenderState.viewRotationMatrix).invert())
                    .putVec4(top.x(), top.y(), top.z(), 1)
                    .putVec4(horizon.x(), horizon.y(), horizon.z(), 1)
                    .putVec4((float) Mth.positiveModulo(camera.x, 2), (float) Mth.positiveModulo(camera.y, 2), (float) Mth.positiveModulo(camera.z, 2), Util.getMillis() % BORDER_MILLIS / (float) BORDER_MILLIS)
                    .putVec4(width, height, time, 0)
                    .putIVec4(block.ordinal(), entity.ordinal(), item.ordinal(), 0)
                    .putMat4f(new Matrix4f(level.cameraRenderState.projectionMatrix).mul(level.cameraRenderState.viewRotationMatrix).invert())
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
        }
    }

    public static void bind(RenderPass pass) {
        if (looks == null) return;
        pass.setUniform(UNIFORM, skyOnly ? onlySky : looks);
        pass.setUniform(SAMPLER, sheetView(), sheetSampler());
    }

    static GpuTextureView sheetView() { return Minecraft.getInstance().getTextureManager().getTexture(SHEET).textureView(); }

    static GpuSampler sheetSampler() { return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST); }

    /** See withOnlySky. */
    static boolean isOnlySky() { return skyOnly; }

    /** Everything that's drawn in here looks like the sky, whatever the player chose. */
    public static void withOnlySky(RenderPass pass, Runnable drawing) {
        skyOnly = true;
        try {
            drawing.run();
        } finally {
            skyOnly = false;
            bind(pass);
        }
    }

    // ------------------------------------------------------------------ pictures

    /** The places are the same as in look.glsl. */
    private static void uploadSheet() {
        try (NativeImage img = new NativeImage(SHEET_WIDTH, SHEET_HEIGHT, true)) {
            copy(img, "entity/end_portal/end_portal", 0, 0, 256);
            copy(img, "environment/end_sky", 256, 0, 128);
            copy(img, "misc/forcefield", 256, 128, 16);
            copy(img, "environment/celestial/moon/full_moon", 256, 144, 32);
            copy(img, "environment/celestial/sun", 288, 144, 32);
            for (int number = 1; number <= Look.CUSTOMS; number++) {
                int[] px = CustomLooks.get(number);
                for (int i = 0; i < px.length; i++) img.setPixel(256 + 16 * number + i % 16, 128 + i / 16, px[i]);
            }
            var textures = Minecraft.getInstance().getTextureManager();
            if (sheet != null) {
                textures.release(SHEET);
                sheet.close();
            }
            sheet = TextureResources.from2dImage(SHEET::toString, img);
            textures.registerProvider(SHEET, new ExternalTextureProvider(sheet));
        }
    }

    private static void copy(NativeImage to, String texture, int x0, int y0, int size) {
        Identifier file = Identifier.withDefaultNamespace("textures/" + texture + ".png");
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).open(); NativeImage img = NativeImage.read(in)) {
            for (int y = 0; y < size; y++)
                for (int x = 0; x < size; x++) to.setPixel(x0 + x, y0 + y, img.getPixel(x * img.getWidth() / size, y * img.getHeight() / size));
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", file, e);
        }
    }
}
