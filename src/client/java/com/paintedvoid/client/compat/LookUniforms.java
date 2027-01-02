package com.paintedvoid.client.compat;

//? if >=26.2 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//?}
import com.paintedvoid.client.LookData;
import net.minecraft.client.Minecraft;
//? if <26.1
/*import net.minecraft.client.Camera;*/
//? if >=1.21.11 <26.1
/*import net.minecraft.world.attribute.EnvironmentAttributes;*/
import net.minecraft.world.phys.Vec3;
//? if <26.1
/*import org.joml.Matrix4f;*/
import org.joml.Vector3f;
//? if >=26.2
import org.lwjgl.system.MemoryStack;

/** Hands the chosen looks to the shaders (see look.glsl). They get them in every render pass, next to what the game itself hands to all of its shaders. */
public final class LookUniforms {
    private LookUniforms() {}

    static final String UNIFORM = "VoidPaintLook";
    public static final String SAMPLER = "VoidPaintSheet";
    private static boolean skyOnly;

    /** See withOnlySky. */
    public static boolean isOnlySky() { return skyOnly; }

    //? if >=26.1 {
    /** The game has collected everything that it's going to draw when this is called. */
    private static LookData.View view(int width, int height, Vec3 camera) {
        //? if >=26.2 {
        var state = Minecraft.getInstance().gameRenderer.gameRenderState();
        //?} else {
        /*var state = Minecraft.getInstance().gameRenderer.getGameRenderState();
        *///?}
        LookData.View menu = LookData.View.menu(width, height);
        var level = state.levelRenderState;
        var at = level.cameraRenderState;
        //? if >=26.3 {
        boolean inLevel = state.shouldRenderLevel;
        float partialTick = level.worldPartialTicks;
        var top = level.skyRenderState.skyColor;
        //?} else {
        /*boolean inLevel = Minecraft.getInstance().level != null;
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var top = LookData.View.color(level.skyRenderState.skyColor);
        *///?}
        var fog = at.fogData.color;
        return new LookData.View(at.viewRotationMatrix, at.projectionMatrix, camera, inLevel && top != null ? top : menu.top(), inLevel ? new Vector3f(fog.x, fog.y, fog.z) : menu.horizon(),
                inLevel ? (level.gameTime % 24000L + partialTick) / 24000 : menu.time(), width, height);
    }
    //?}

    //? if >=26.2 {
    //? if >=26.3 {
    public static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform(UNIFORM, UniformType.UNIFORM_BUFFER).withUniform(SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER).build();
    //?} else
    /*public static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform(UNIFORM, UniformType.UNIFORM_BUFFER).withSampler(SAMPLER).build();*/
    private static GpuBuffer looks, onlySky;

    /** Once per frame, before anything is drawn. */
    public static void update(int width, int height, Vec3 camera) {
        LookData.uploadSheet();
        if (looks == null) {
            looks = RenderSystem.getDevice().createBuffer(() -> "Void Paint looks", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, LookData.SIZE);
            onlySky = RenderSystem.getDevice().createBuffer(() -> "Void Paint sky", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, LookData.SIZE);
        }
        LookData.View view = view(width, height, camera);
        write(looks, view, false);
        write(onlySky, view, true);
        //? if <26.3
        /*GlLooks.update(view);*/
    }

    private static void write(GpuBuffer buffer, LookData.View view, boolean onlySky) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = stack.malloc(LookData.SIZE);
            LookData.write(data, view, onlySky);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data.flip());
        }
    }

    public static void bind(RenderPass pass) {
        if (looks == null) return;
        pass.setUniform(UNIFORM, skyOnly ? onlySky : looks);
        //? if >=26.3 {
        pass.setUniform(SAMPLER, sheetView(), sheetSampler());
        //?} else {
        /*pass.bindTexture(SAMPLER, sheetView(), sheetSampler());
        *///?}
    }

    public static GpuTextureView sheetView() {
        var texture = Minecraft.getInstance().getTextureManager().getTexture(LookData.SHEET);
        //? if >=26.4 {
        return texture.textureView();
        //?} else {
        /*return texture.getTextureView();
        *///?}
    }

    public static GpuSampler sheetSampler() { return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST); }

    /** Everything that's drawn in here looks like the sky, whatever the player chose. */
    public static void withOnlySky(Runnable drawing) {
        use(true);
        try {
            drawing.run();
        } finally {
            use(false);
        }
    }

    private static void use(boolean onlySky) {
        skyOnly = onlySky;
        //? if <26.3
        /*GlLooks.use(onlySky);*/
    }
    //?} else {
    /*//? if >=26.1 {
    public static void update(int width, int height, Vec3 camera) { update(view(width, height, camera)); }
    //?} else {
    /^public static void update(Camera camera, Matrix4f rotation, Matrix4f projection, Vector3f fog, float partialTick) {
        var client = Minecraft.getInstance();
        //? if >=1.21.11 {
        int sky = camera.attributeProbe().getValue(EnvironmentAttributes.SKY_COLOR, partialTick);
        Vec3 at = camera.position();
        //?} else {
        /^¹Vec3 at = camera.getPosition();
        var sky = client.level.getSkyColor(at, partialTick);
        ¹^///?}
        //? if >=1.21.2 {
        Vector3f top = LookData.View.color(sky);
        //?} else
        /^¹Vector3f top = sky.toVector3f();¹^/
        update(new LookData.View(rotation, projection, at, top, fog, (client.level.getGameTime() % 24000L + partialTick) / 24000, client.getWindow().getWidth(), client.getWindow().getHeight()));
    }
    ^///?}

    /^* Once per frame, before anything that needs it is drawn. ^/
    public static void update(LookData.View view) { GlLooks.update(view); }

    /^* Everything that's drawn in here looks like the sky, whatever the player chose. ^/
    public static void withOnlySky(Runnable drawing) {
        use(true);
        try {
            drawing.run();
        } finally {
            use(false);
        }
    }

    private static void use(boolean onlySky) {
        skyOnly = onlySky;
        GlLooks.use(onlySky);
    }
    *///?}
}
