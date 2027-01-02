package com.paintedvoid.client.compat;

//? if <26.3 {
/*//? if >=1.21.5 {
import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.opengl.GlRenderPipeline;
//?}
import com.mojang.blaze3d.opengl.GlStateManager;
//? if >=1.21.5
import com.mojang.blaze3d.pipeline.RenderPipeline;
//? if <1.21.5
/^import com.mojang.blaze3d.systems.RenderSystem;^/
//? if >=26.1
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.PersonalOptions;
//? if >=1.21.2 <1.21.5
/^import net.minecraft.client.renderer.CoreShaders;^/
//? if <1.21.2
/^import net.minecraft.client.renderer.GameRenderer;^/
//? if <1.21.5
/^import net.minecraft.client.renderer.RenderStateShard;^/
//? if >=1.21.5
import net.minecraft.client.renderer.pipeline.RenderPipelines;
//? if <1.21.9
/^import net.minecraft.client.renderer.rendertype.RenderType;^/
//? if >=1.21.5
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL33C;

import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
//? if >=1.21.5
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
*///?}

/**
 * Does the same as IrisLooks for versions before 26.3, where the programs of shader packs belong to OpenGL and can't be copied.
 *
 * So the programs themselves are changed, and get a switch: it's off for everything normal, and only on while something unpainted is drawn. Things that match the sky
 * are drawn without any colors, which leaves the picture as it is, and still blocks the view.
 */
public final class OldIrisLooks {
    private OldIrisLooks() {}

    //? if <26.3 {
    /*private enum Mode {
        /^* Without a shader pack. ^/
        OFF,
        PACK,
        /^* Only blocks the view. ^/
        HIDDEN
    }

    /^* 0 if it's off, otherwise the number of the kind of thing + 1, and 4 more if the texture is an atlas of many items. ^/
    private static final String SWITCH = "VoidPaintUse";
    /^* The ones that draw what we want to change, and the ones that Iris uses instead of our own shaders. ^/
    private static final Pattern MODELS = Pattern.compile("(entities_cutout|block_entity|hand_cutout|hand_water)_diffuse"), TERRAIN = Pattern.compile("(?!.*(translucent|water)).*(terrain|shadow).*");
    /^* Where the switch of each program is, and what it's set to. ^/
    private static final Map<Integer, int[]> PROGRAMS = new HashMap<>();
    private static Mode mode = Mode.OFF;
    private static int current;

    // ------------------------------------------------------------------ changing the programs

    /^* @param sources the finished shaders of a program of the pack, by their type ^/
    public static Map<?, String> change(String name, Map<?, String> sources, boolean isTerrain) {
        if (sources == null || !(isTerrain ? TERRAIN : MODELS).matcher(name).matches()) return sources;
        boolean onlyCut = name.contains("shadow");
        String place = isTerrain ? "look_terrain(ClipToWorld, vec3(1.0))" : "look_model(uv)";
        Map<Object, String> out = new LinkedHashMap<>(sources);
        for (var e : out.entrySet()) {
            if (!((Enum<?>) e.getKey()).name().equals("FRAGMENT") || e.getValue() == null) continue;
            try {
                String changed = PackShaders.showLook(e.getValue(), "(" + SWITCH + " != 0)", "((" + SWITCH + " & 3) - 1)", onlyCut ? "texture(LOOK_TEXTURE, uv)" : place, "(" + SWITCH + " > 4)");
                if (changed == null) continue;
                int line = changed.indexOf("vec4 look_texture(vec2 uv);");
                changed = changed.substring(0, line) + "uniform int " + SWITCH + ";\n" + changed.substring(line);
                String mistakes = mistakes(changed);
                if (mistakes == null) e.setValue(changed);
                else PaintedVoid.LOGGER.error("Can't change {} of this shader pack for unpainted things, so they match the sky: {}", name, mistakes);
            } catch (IOException | RuntimeException ex) {
                PaintedVoid.LOGGER.error("Can't change {} of this shader pack for unpainted things", name, ex);
            }
        }
        return out;
    }

    /^* Packs can be written in ways that don't work with our changes, and then they have to stay as they are. ^/
    private static @Nullable String mistakes(String fragment) {
        int shader = GL33C.glCreateShader(GL33C.GL_FRAGMENT_SHADER);
        GL33C.glShaderSource(shader, fragment);
        GL33C.glCompileShader(shader);
        String out = GL33C.glGetShaderi(shader, GL33C.GL_COMPILE_STATUS) != 0 ? null : GL33C.glGetShaderInfoLog(shader);
        GL33C.glDeleteShader(shader);
        return out;
    }

    /^* @return whether it's one that we changed ^/
    static boolean connect(int program) {
        int place = GL33C.glGetUniformLocation(program, SWITCH);
        if (place < 0) PROGRAMS.remove(program);
        else PROGRAMS.put(program, new int[]{place, 0});
        return place >= 0;
    }

    /^* @return false if this program doesn't know any looks ^/
    private static boolean turn(int program, int value) {
        int[] at = PROGRAMS.get(program);
        if (at == null) return false;
        if (at[1] != value) GlLooks.set(program, at[0], value);
        at[1] = value;
        return true;
    }

    // ------------------------------------------------------------------ using them

    private static @Nullable MethodHandle packInUse, shadows;
    private static boolean searched;

    private static boolean ask(boolean aboutShadows) {
        if (!searched) {
            searched = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object iris = api.getMethod("getInstance").invoke(null);
                var lookup = MethodHandles.publicLookup();
                packInUse = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
                shadows = lookup.findVirtual(api, "isRenderingShadowPass", MethodType.methodType(boolean.class)).bindTo(iris);
            } catch (ReflectiveOperationException e) {
                // most players don't have it
            }
        }
        MethodHandle question = aboutShadows ? shadows : packInUse;
        if (question == null) return false;
        try {
            return (boolean) question.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    //? if <1.21.9 {
    /^/^¹* Iris puts mobs and blocks like chests into types of its own, which say what's being drawn. ¹^/
    static RenderType unwrap(RenderType type) {
        if (!type.getClass().getName().startsWith("net.irisshaders.")) return type;
        try {
            return (RenderType) type.getClass().getMethod("unwrap").invoke(type);
        } catch (ReflectiveOperationException e) {
            return type;
        }
    }
    ^///?}

    private static boolean isFromPack(Object program) { return program.getClass().getName().startsWith("net.irisshaders."); }

    private static int value(Look.Kind kind, boolean atlas) { return kind.ordinal() + 1 + (atlas ? 4 : 0); }

    /^* @param knowsLooks whether the program was changed ^/
    private static Mode mode(Look.Kind kind, boolean knowsLooks) {
        if (ask(true)) return Mode.PACK;
        // items always have a look, because there can be anything behind them
        boolean clear = kind != Look.Kind.ITEM && (LookUniforms.isOnlySky() || PersonalOptions.look(kind) == Look.INVISIBLE);
        return clear || !knowsLooks ? Mode.HIDDEN : Mode.PACK;
    }

    //? if <26.2 {
    /^/^¹* Sodium is going to draw a layer of chunks. @param isClear whether it has the unpainted blocks ¹^/
    public static void beginChunks(boolean isClear) {
        if (!ask(false)) return;
        current = GL33C.glGetInteger(GL33C.GL_CURRENT_PROGRAM);
        boolean knowsLooks = turn(current, isClear ? value(Look.Kind.BLOCK, false) : 0);
        if (!isClear) return;
        mode = mode(Look.Kind.BLOCK, knowsLooks);
        GlStateManager._disableBlend();
        allow(mode == Mode.PACK, mode == Mode.PACK);
    }

    public static void endChunks() {
        if (mode == Mode.OFF) return;
        mode = Mode.OFF;
        // what this layer has without a pack, see SkyBlocks
        GlStateManager._enableBlend();
        allow(true, false);
    }

    private static void allow(boolean color, boolean alpha) {
        //? if >=26.1 {
        GlStateManager._colorMask((color ? ColorTargetState.WRITE_COLOR : 0) | (alpha ? ColorTargetState.WRITE_ALPHA : 0));
        //?} else
        /^¹GlStateManager._colorMask(color, color, color, alpha);¹^/
    }
    ^///?}

    //? if >=1.21.5 {
    /^* The same settings for shader packs, which don't know how to blend things with the sky. ^/
    private record Variants(RenderPipeline pack, RenderPipeline hidden, Look.Kind kind) {}
    private static final Map<RenderPipeline, Variants> VARIANTS = new IdentityHashMap<>();
    private static final Map<RenderPipeline, Integer> VALUES = new IdentityHashMap<>();

    /^* @param builder what the pipeline was just made with, which can't be used for anything else afterwards ^/
    public static void add(RenderPipeline pipeline, RenderPipeline.Builder builder, Look.Kind kind, boolean atlas) {
        Identifier name = pipeline.getLocation();
        //? if >=26.2 {
        builder.withColorTargetState(ColorTargetState.DEFAULT);
        //?} elif >=26.1 {
        /^builder.withColorTargetState(ColorTargetState.DEFAULT);
        ^///?} else
        /^builder.withoutBlend().withColorWrite(true, true);^/
        RenderPipeline pack = builder.withLocation(name.withSuffix("_pack")).build();
        //? if >=26.2 {
        builder.withColorTargetState(new ColorTargetState(java.util.Optional.empty(), ColorTargetState.DEFAULT.format(), 0));
        //?} elif >=26.1 {
        /^builder.withColorTargetState(new ColorTargetState(java.util.Optional.empty(), 0));
        ^///?} else
        /^builder.withColorWrite(false, false);^/
        RenderPipeline hidden = builder.withLocation(name.withSuffix("_hidden")).build();
        VARIANTS.put(pipeline, new Variants(pack, hidden, kind));
        for (RenderPipeline p : new RenderPipeline[]{pipeline, pack, hidden}) VALUES.put(p, value(kind, atlas));
    }

    /^* What Iris should use for one of our pipelines instead. ^/
    public static RenderPipeline standIn(RenderPipeline pipeline) {
        if (LookTypes.use(pipeline) == null) return pipeline;
        //? if >=26.1 {
        return RenderPipelines.ENTITY_CUTOUT;
        //?} else
        /^return RenderPipelines.ENTITY_CUTOUT_NO_CULL;^/
    }

    /^* @param compiled the settings of something, and the program that draws it ^/
    public static GlRenderPipeline adjust(GlRenderPipeline compiled) {
        Variants variants = VARIANTS.get(compiled.info());
        if (variants == null || !isFromPack(compiled.program())) return compiled;
        Mode mode = mode(variants.kind, PROGRAMS.containsKey(compiled.program().getProgramId()));
        return new GlRenderPipeline(mode == Mode.HIDDEN ? variants.hidden : variants.pack, compiled.program());
    }

    /^* Right before something is drawn. ^/
    public static void prepare(RenderPipeline pipeline, GlProgram program) {
        if (!PROGRAMS.isEmpty()) turn(program.getProgramId(), VALUES.getOrDefault(pipeline, 0));
    }
    //?} else {
    /^/^¹* Uses the program of the pack for a look if there is one, and ours otherwise. ¹^/
    static RenderStateShard.ShaderStateShard orPack(RenderStateShard.ShaderStateShard ours, Look.Kind kind, boolean atlas) {
        return new RenderStateShard.ShaderStateShard() {
            @Override
            public void setupRenderState() {
                if (!ask(false) || !usePack(kind, atlas)) ours.setupRenderState();
            }

            @Override
            public void clearRenderState() {
                if (mode == Mode.OFF) {
                    ours.clearRenderState();
                    return;
                }
                turn(current, 0);
                if (mode == Mode.HIDDEN) GlStateManager._colorMask(true, true, true, true);
                mode = Mode.OFF;
            }
        };
    }

    private static boolean usePack(Look.Kind kind, boolean atlas) {
        //? if >=1.21.2 {
        var program = RenderSystem.setShader(CoreShaders.RENDERTYPE_ENTITY_CUTOUT_NO_CULL);
        if (program == null || !isFromPack(program)) return false;
        current = program.getProgramId();
        //?} else {
        /^¹var program = GameRenderer.getRendertypeEntityCutoutNoCullShader();
        if (program == null || !isFromPack(program)) return false;
        RenderSystem.setShader(() -> program);
        current = program.getId();
        ¹^///?}
        mode = mode(kind, turn(current, value(kind, atlas)));
        if (mode == Mode.HIDDEN) GlStateManager._colorMask(false, false, false, false);
        return true;
    }

    /^¹* Should what's drawn now go over the sky, or does a shader pack need it another way? Only after the shader was chosen. ¹^/
    static boolean isOff() { return mode == Mode.OFF; }

    static boolean hasColors() { return mode != Mode.HIDDEN; }
    ^///?}
    *///?}
}
