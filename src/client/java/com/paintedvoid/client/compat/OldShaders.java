package com.paintedvoid.client.compat;

//? if <1.21.5 {
/*//? if <1.21.2 {
/^import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
^///?}
//? if <1.21.2
/^import com.mojang.blaze3d.vertex.DefaultVertexFormat;^/
import com.mojang.blaze3d.vertex.VertexFormat;
import com.paintedvoid.PaintedVoid;
//? if <1.21.2 {
/^import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
^///?}
import net.minecraft.client.renderer.RenderStateShard;
//? if >=1.21.2 {
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.ShaderProgram;
//?} else
/^import net.minecraft.client.renderer.ShaderInstance;^/
import net.minecraft.resources.Identifier;
//? if <1.21.2 {
/^import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
^///?}

//? if <1.21.2 {
/^import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
^///?}
import java.util.Map;
//? if <1.21.2 {
/^import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
^///?}
*///?}

/** From 1.21.5 on, pipelines say which shaders they use. Before that, these do it together with a JSON file next to the shaders. */
final class OldShaders {
    private OldShaders() {}

    //? if >=1.21.2 <1.21.5 {
    /*/^* @param defines what the shader is told, an empty text if it only matters that it's there ^/
    static RenderStateShard.ShaderStateShard create(String name, VertexFormat format, Map<String, String> defines) {
        ShaderDefines.Builder all = ShaderDefines.builder();
        defines.forEach((key, value) -> {
            if (value.isEmpty()) all.define(key);
            else all.define(key, value);
        });
        return new RenderStateShard.ShaderStateShard(new ShaderProgram(Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "core/" + name), format, all.build()));
    }
    *///?} else if <1.21.2 {
    /*/^* The game only reads shaders of its own here, and can't tell them anything either. So these read the same files as in newer versions, and put them together before the game gets them. ^/
    private static final class Program {
        private static final Pattern IMPORT = Pattern.compile("(?m)^#moj_import <(?:(\\w+):)?([\\w./]+)>.*$");

        final String file, name;
        final VertexFormat format;
        final Map<String, String> defines;
        private ShaderInstance shader;
        private boolean broken;

        Program(String file, VertexFormat format, Map<String, String> defines) {
            this.file = file;
            this.format = format;
            this.defines = defines;
            name = PaintedVoid.MOD_ID + "/" + file + "_" + ALL.size();
        }

        ShaderInstance get() {
            if (shader == null && !broken) load();
            // better than a crash
            return shader != null ? shader : format == DefaultVertexFormat.BLOCK ? GameRenderer.getRendertypeSolidShader() : GameRenderer.getRendertypeEntityCutoutNoCullShader();
        }

        void load() {
            close();
            ResourceManager files = Minecraft.getInstance().getResourceManager();
            try {
                Identifier info = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "shaders/core/" + file + ".json");
                // blocks have another name for this, and the game has a vertex shader for each of its layers
                JsonObject json = JsonParser.parseString(read(files, info).replace("ModelOffset", "ChunkOffset")).getAsJsonObject();
                String vertex = json.get("vertex").getAsString().replace("minecraft:core/terrain", "minecraft:core/rendertype_solid"), fragment = json.get("fragment").getAsString();
                json.addProperty("vertex", name);
                json.addProperty("fragment", name);
                Map<String, String> made = Map.of(".json", json.toString(), ".vsh", source(files, vertex + ".vsh"), ".fsh", source(files, fragment + ".fsh"));
                var pack = files.getResourceOrThrow(info).source();
                shader = new ShaderInstance(id -> Optional.ofNullable(made.get(id.getPath().replace("shaders/core/" + name, "")))
                        .map(text -> new Resource(pack, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)))), name, format);
            } catch (IOException | RuntimeException e) {
                broken = true;
                PaintedVoid.LOGGER.error("Can't load the shader {}", name, e);
            }
        }

        void close() {
            if (shader != null) shader.close();
            shader = null;
            broken = false;
        }

        private String source(ResourceManager files, String path) throws IOException {
            StringBuilder all = new StringBuilder();
            defines.forEach((key, value) -> all.append("#define ").append(key).append(' ').append(value).append('\n'));
            String text = withImports(files, read(files, Identifier.parse(path).withPrefix("shaders/")), new HashSet<>());
            int end = text.indexOf('\n') + 1; // the version has to come first
            return text.substring(0, end) + all + text.substring(end);
        }

        private static String withImports(ResourceManager files, String text, Set<String> known) throws IOException {
            StringBuilder out = new StringBuilder();
            Matcher m = IMPORT.matcher(text);
            while (m.find()) {
                Identifier id = Identifier.fromNamespaceAndPath(m.group(1) == null ? "minecraft" : m.group(1), "shaders/include/" + m.group(2));
                String part = known.add(id.toString()) ? withImports(files, read(files, id), known).replaceAll("(?m)^#version.*$", "") : "";
                m.appendReplacement(out, Matcher.quoteReplacement(part));
            }
            return m.appendTail(out).toString();
        }

        private static String read(ResourceManager files, Identifier id) throws IOException {
            try (var in = files.open(id)) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
    }

    private static final Map<String, Program> ALL = new LinkedHashMap<>();

    static {
        // the resource packs may have changed
        CoreShaderRegistrationCallback.EVENT.register(context -> ALL.values().forEach(Program::load));
    }

    /^* @param defines what the shader is told, an empty text if it only matters that it's there ^/
    static RenderStateShard.ShaderStateShard create(String name, VertexFormat format, Map<String, String> defines) {
        Program program = ALL.computeIfAbsent(name + defines, key -> new Program(name, format, defines));
        return new RenderStateShard.ShaderStateShard(program::get);
    }
    *///?}
}
