package com.paintedvoid.client.compat;

import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Changes the programs of shader packs, so that they read a look wherever they normally read the texture of what they draw. */
final class PackShaders {
    private PackShaders() {}

    /** The names that packs can use for the texture of what's being drawn. */
    private static final String TEXTURE = "gtexture|texture|tex|Sampler0|u_BlockTex|u_MainSampler";
    private static final Pattern READS_TEXTURE = Pattern.compile("\\b(texture|textureLod|textureGrad|texelFetch)\\s*\\(\\s*(" + TEXTURE + ")\\s*,");
    /** Names in look.glsl that a pack could have too. */
    private static final Pattern OUR_NAMES = Pattern.compile("\\b(ViewToWorld|SkyTop|SkyHorizon|CameraTile|ScreenAndTime|Looks|ClipToWorld)\\b");

    /**
     * What these are is written in GLSL.
     *
     * @param used whether the look has to be there at all
     * @param kind the number of the kind of thing (see Look.Kind)
     * @param place where the look is asked for
     * @param atlas whether the texture is an atlas of many items
     * @return null if it doesn't read a texture
     */
    static @Nullable String showLook(String source, String used, String kind, String place, String atlas) throws IOException {
        Matcher reads = READS_TEXTURE.matcher(source);
        if (!reads.find()) return null;
        String end = "\n" + read("include/look.glsl") + "\n" + read("include/look_iris.glsl").replace("LOOK_PLACE", place).replace("LOOK_TEXTURE", reads.group(2))
                .replace("LOOK_IS_USED", used).replace("LOOK_INDEX", kind).replace("LOOK_IS_ATLAS", atlas);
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
}
