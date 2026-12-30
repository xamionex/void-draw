package com.paintedvoid.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The looks of unpainted things with a shader pack for Iris.
 *
 * A pack draws everything with its own programs, and our shaders can't be used next to them. So unpainted things get a copy of the program that the pack has for normal
 * blocks or mobs, and wherever that one reads the normal texture, the copy reads the look instead. The light, shadows and reflections of the pack then work like on
 * everything else. For things that match the sky, the copy leaves the picture as it is, and only blocks the view.
 *
 * Iris is only there if the player has it, so its classes are used through reflection. Every ExtendedShader has one of these, which makes its copies when they're needed.
 */
public final class IrisLooks implements AutoCloseable {
    /** An ExtendedShader. */
    public interface Program extends AutoCloseable {
        FrontendRenderPipeline paintedvoid$override(RenderPipeline source, FrontendRenderPipeline original, java.util.List<VertexFormat> formats);
        @Override void close();
    }

    /** @param kind null for things that match the sky */
    private record Variant(Look.Kind kind, boolean terrain, boolean atlas) {}

    private static final String IRIS = "net.irisshaders.iris.", SHEET_KEY = "paintedvoid/looks";
    /** The names that packs can use for the texture of what's being drawn. */
    private static final String TEXTURE = "gtexture|texture|tex|Sampler0|u_BlockTex|u_MainSampler";
    private static final Pattern READS_TEXTURE = Pattern.compile("\\b(texture|textureLod|textureGrad|texelFetch)\\s*\\(\\s*(" + TEXTURE + ")\\s*,");
    private static final Pattern OUTPUT = Pattern.compile("\\bout\\s+(?:(?:highp|mediump|lowp)\\s+)?(\\w+)\\s+(\\w+)\\s*;");
    private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(");
    /** Names in look.glsl that a pack could have too. */
    private static final Pattern OUR_NAMES = Pattern.compile("\\b(ViewToWorld|SkyTop|SkyHorizon|CameraTile|ScreenAndTime|Looks|ClipToWorld)\\b");

    private static boolean copying;
    private static boolean warned;

    private final Class<?> type;
    private final Object[] arguments;
    private final Map<Variant, Program> copies = new HashMap<>();

    /** @param arguments what the original was made with */
    public IrisLooks(Class<?> type, Object... arguments) {
        this.type = type;
        this.arguments = arguments;
    }

    public static boolean isCopying() { return copying; }

    /** What Iris should use for one of our pipelines instead. */
    public static RenderPipeline standIn(RenderPipeline pipeline) {
        return LookTypes.use(pipeline) == null ? pipeline : RenderPipelines.entity(new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.CUTOUT, null));
    }

    /** @return null if this isn't for something unpainted, or for its shadow, or if this pack can't be changed */
    public Program copyFor(RenderPipeline pipeline) {
        if (((Enum<?>) arguments[9]).name().startsWith("SHADOW")) return null;
        LookTypes.Use use = LookTypes.use(pipeline);
        boolean terrain = use == null && SkyBlocks.isClearLayer(pipeline);
        if (use == null && !terrain) return null;
        Look.Kind kind = terrain ? Look.Kind.BLOCK : use.kind();
        // items never leave the picture as it is, because there can be anything behind them
        boolean clear = kind != Look.Kind.ITEM && (LookUniforms.isOnlySky() || PersonalOptions.look(kind) == Look.INVISIBLE);
        Variant variant = clear ? new Variant(null, terrain, false) : new Variant(kind, terrain, use != null && use.atlas());
        if (!copies.containsKey(variant)) copies.put(variant, copyOrLess(variant));
        return copies.get(variant);
    }

    @Override
    public void close() {
        for (Program copy : copies.values()) if (copy != null) copy.close();
        copies.clear();
    }

    /** Packs can be written in ways that don't work with our changes, and that must not end the game. */
    private Program copyOrLess(Variant variant) {
        try {
            return copy(variant);
        } catch (Exception e) {
            PaintedVoid.LOGGER.error("Can't change {} of this shader pack for unpainted things", arguments[1], e);
            return variant.kind == null ? null : copyOrLess(new Variant(null, variant.terrain, false));
        }
    }

    private Program copy(Variant variant) throws ReflectiveOperationException, IOException {
        Object[] args = arguments.clone();
        copying = true;
        try {
            Map<Object, String> sources = new LinkedHashMap<>((Map<?, String>) arguments[2]);
            for (var e : sources.entrySet()) {
                if (((Enum<?>) e.getKey()).name().equals("FRAGMENT")) e.setValue(variant.kind == null ? leaveSky(e.getValue()) : showLook(e.getValue(), variant));
            }
            args[2] = sources;
            Class<?> override = find("gl.blending.BlendModeOverride");
            if (variant.kind == null) {
                // everything has an alpha of 0, so nothing changes
                Object keep = find("gl.blending.BlendMode").getConstructor(int.class, int.class, int.class, int.class).newInstance(0x302, 0x303, 1, 0x303);
                args[5] = override.getConstructors()[0].newInstance(keep);
                args[3] = null; // they can say that some pictures aren't blended
            } else if (args[5] == null) {
                args[5] = override.getField("OFF").get(null);
            }
            Program copy = (Program) type.getConstructors()[0].newInstance(args);
            try {
                type.getMethod("prepare").invoke(copy); // finds mistakes now, and not in the middle of a frame
            } catch (ReflectiveOperationException e) {
                copy.close();
                throw e;
            }
            return copy;
        } finally {
            copying = false;
        }
    }

    private static Class<?> find(String name) throws ClassNotFoundException { return Class.forName(IRIS + name, true, IrisLooks.class.getClassLoader()); }

    // ------------------------------------------------------------------ shaders

    /** Still leaves out the clear pixels of the normal texture. */
    private static String leaveSky(String source) {
        StringBuilder end = new StringBuilder("\nvoid main() {\n    look_original_main();\n");
        Matcher outputs = OUTPUT.matcher(source);
        while (outputs.find()) end.append("    ").append(outputs.group(2)).append(" = ").append(outputs.group(1)).append("(0);\n");
        return MAIN.matcher(source).replaceFirst("void look_original_main(") + end + "}\n";
    }

    private static String showLook(String source, Variant variant) throws IOException {
        Matcher reads = READS_TEXTURE.matcher(source);
        if (!reads.find()) {
            if (!warned) PaintedVoid.LOGGER.warn("Unpainted things can't have a look with this shader pack, so they match the sky");
            warned = true;
            return leaveSky(source);
        }
        String texture = reads.group(2);
        String end = "\n" + read("include/look.glsl") + "\n" + read("include/look_iris.glsl")
                .replace("LOOK_TEXTURE", texture)
                .replace("LOOK_INDEX", String.valueOf(variant.kind.ordinal()))
                .replace("LOOK_PLACE", variant.terrain ? "look_terrain(inverse(u_ProjectionMatrix * u_ModelViewMatrix), vec3(1.0))" : "look_model(uv)")
                .replace("LOOK_IS_ATLAS", String.valueOf(variant.atlas));
        // these are used further up than they're written
        String start = """
                vec4 look_texture(vec2 uv);
                vec4 look_texture(vec2 uv, float bias);
                vec4 look_textureLod(vec2 uv, float lod);
                vec4 look_textureGrad(vec2 uv, vec2 dx, vec2 dy);
                vec4 look_texelFetch(ivec2 pixel, int lod);
                """;
        String changed = READS_TEXTURE.matcher(source).replaceAll("look_$1(");
        int line = 0;
        for (int at = 0; at >= 0 && at < changed.length(); at = next(changed, at)) if (changed.startsWith("#", at)) line = next(changed, at);
        return changed.substring(0, line) + start + changed.substring(line) + OUR_NAMES.matcher(end).replaceAll("look_$1");
    }

    /** Where the next line starts. */
    private static int next(String text, int at) {
        int end = text.indexOf('\n', at);
        return end < 0 ? text.length() : end + 1;
    }

    private static String read(String shader) throws IOException {
        Identifier file = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "shaders/" + shader);
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // ------------------------------------------------------------------ the pictures of the looks

    /** @param samplers a PackSamplers */
    public static void reserveSheet(Object samplers) {
        try {
            Class<?> type = find("samplers.SamplerHeapLayout$Type");
            samplers.getClass().getMethod("register", type, Object.class, boolean.class).invoke(samplers, type.getField("SAMPLER2D").get(null), SHEET_KEY, true);
        } catch (ReflectiveOperationException e) {
            PaintedVoid.LOGGER.error("Void Paint doesn't work with this version of Iris", e);
        }
    }

    /** @param samplers a ProgramSamplers */
    public static void addSheet(Object samplers) {
        try {
            Class<?> binding = find("gl.sampler.SamplerHolder$TextureBinding"), sampler = find("gl.sampler.GlSampler");
            Object nearest = sampler.getField("NEAREST").get(null);
            Supplier<GpuTextureView> view = LookUniforms::sheetView;
            Supplier<Object> state = () -> nearest;
            Supplier<GpuSampler> ours = LookUniforms::sheetSampler;
            Object sheet = binding.getConstructor(Object.class, Supplier.class, Supplier.class, Supplier.class).newInstance(SHEET_KEY, view, state, ours);
            samplers.getClass().getMethod("addDrawTextureSampler", binding, boolean.class, String[].class).invoke(samplers, sheet, false, new String[]{LookUniforms.SAMPLER});
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Void Paint doesn't work with this version of Iris", e);
        }
    }
}
