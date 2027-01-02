package com.paintedvoid.client.compat;

//? if >=26.2 <26.3 {
/*import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
*///?}
//? if <26.2 {
/*import com.paintedvoid.PaintedVoid;
//? if <1.21.6 {
/^import net.minecraft.client.renderer.rendertype.RenderType;
^///?} else
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import java.lang.reflect.Field;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
*///?}

/**
 * Sodium draws chunks with a shader of its own. From 26.2 on, it's replaced by look_sodium.fsh (see SodiumTerrainPipelinesMixin).
 * Before that, Sodium stops working if anything that its shader uses is missing, and that's something else in each of its versions.
 * So the look goes on top of what its shader does.
 */
public final class SodiumLook {
    private SodiumLook() {}

    //? if >=26.2 <26.3 {
    /*/^* Its vertex shader and ours have to agree on a name that changed in Sodium 0.9.4. From 26.3 on, only the number matters. ^/
    public static boolean hasOldFadeName() {
        try (InputStream in = SodiumLook.class.getResourceAsStream("/assets/sodium/shaders/blocks/block_layer_opaque.fsh")) {
            return in != null && new String(in.readAllBytes(), StandardCharsets.UTF_8).contains("in float fadeFactor;");
        } catch (IOException e) {
            return false;
        }
    }
    *///?}

    //? if <26.2 {
    /*private static final Pattern FOG = Pattern.compile("fragColor = _linearFog\\(\\w+, *([^;]*)\\);"), FADE = Pattern.compile("\\w*fadeFactor");

    /^* @param options what Sodium makes a shader for. The mod is built without Sodium, and the names in there aren't the same in all versions. ^/
    public static boolean isClearLayer(Object options) {
        try {
            return hasClearBlocks(options.getClass().getMethod("pass").invoke(options));
        } catch (ReflectiveOperationException | RuntimeException e) {
            PaintedVoid.LOGGER.error("Can't tell which blocks Sodium is going to draw", e);
            return false;
        }
    }

    /^* @param pass what Sodium calls a layer ^/
    public static boolean hasClearBlocks(Object pass) {
        try {
            for (Field field : pass.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                //? if >=1.21.6 {
                if (field.get(pass) == ChunkSectionLayer.SOLID) return true;
                //?} else
                /^if (field.get(pass) == RenderType.solid()) return true;^/
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            PaintedVoid.LOGGER.error("Can't tell which blocks Sodium is going to draw", e);
        }
        return false;
    }

    /^* @param shader what Sodium draws chunks with, which has an alpha value in the "solid" layer but doesn't cut anything out there ^/
    public static String change(String shader) {
        Matcher fog = FOG.matcher(shader);
        if (!shader.contains("void main()") || !fog.find()) {
            PaintedVoid.LOGGER.error("Unpainted blocks can't look like the sky with this version of Sodium");
            return shader;
        }
        // black with white fog, which leaves how much fog there is
        String values = fog.group(1).replace("u_FogColor", "vec4(1.0)");
        Matcher fade = FADE.matcher(values);
        String amount = "_linearFog(vec4(0.0), " + fade.replaceAll("1.0") + ").r";
        String matrices = shader.contains("globals.glsl>") ? "" : "#import <sodium:include/chunk_matrices.glsl>\n";
        return shader.replace("void main()", "void sodium_main()") + """

                %s#import <paintedvoid:include/look.glsl>

                void main() {
                    sodium_main();
                    // never true, but without this the driver leaves out what Sodium looks for
                    if (Looks[0] < 0) return;
                    if (fragColor.a < %s) discard;
                    if (Looks[0] == LOOK_INVISIBLE) {
                        fragColor = vec4(0.0);
                        return;
                    }
                    fragColor = look_terrain(inverse(u_ProjectionMatrix * u_ModelViewMatrix), v_Color.rgb * v_Color.a);
                    fragColor.a *= (1.0 - look_fog(%s))%s;
                }
                """.formatted(matrices, SkyBlocks.ALPHA_CUTOUT, amount, fade.reset().find() ? " * " + fade.group() : "");
    }
    *///?}
}
