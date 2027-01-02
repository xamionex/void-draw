package com.paintedvoid.test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import javax.imageio.ImageIO;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Creates paintings without the paint screen, in the way that the original mod saves them. */
public final class Paint {
    private Paint() {
    }

    /** The original textures of everything, or null where there is none. */
    public static Map<Identifier, int[]> originals(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            Map<Identifier, int[]> all = new HashMap<>();

            for (Identifier key : PaintKeys.allKeys()) {
                int[] pixels = PaintKeys.isShapeKey(key) ? T.call(T.type("com.paintedvoid.client.OriginalTexture"), "ofShape", key) : T.call(T.type("com.paintedvoid.client.OriginalTexture"), "of", key, PaintKeys.faces(key));

                if (pixels == null) {
                    T.log("no original texture: " + key);
                } else {
                    all.put(key, pixels);
                }
            }

            return all;
        });
    }

    /** Writes files like the original does: "namespace__path.png" with "/" as "~". The six faces of a block are in two rows of three, and things with a 3D shape have a single 64x64 image. */
    public static void write(Path save, Map<Identifier, int[]> paintings) {
        Path dir = save.resolve("paintedvoid");

        try {
            Files.createDirectories(dir);

            for (Map.Entry<Identifier, int[]> entry : paintings.entrySet()) {
                int[] pixels = entry.getValue();
                boolean block = pixels.length == 6 * 256;
                boolean shape = pixels.length == 64 * 64;
                BufferedImage image = new BufferedImage(shape ? 64 : block ? 48 : 16, shape ? 64 : block ? 32 : 16, BufferedImage.TYPE_INT_ARGB);

                for (int i = 0; i < pixels.length; i++) {
                    int face = i / 256;

                    if (shape) {
                        image.setRGB(i % 64, i / 64, pixels[i]);
                    } else {
                        image.setRGB(face % 3 * 16 + i % 16, face / 3 * 16 + i % 256 / 16, pixels[i]);
                    }
                }

                Identifier key = entry.getKey();
                ImageIO.write(image, "png", dir.resolve(key.getNamespace() + "__" + key.getPath().replace('/', '~') + ".png").toFile());
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Lets the server send a painting to everyone, as if someone had just finished it. */
    public static void send(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, String id, int[] pixels) {
        server.runOnServer(s -> {
            Identifier key = Identifier.parse(id);
            Map<Identifier, int[]> paints = T.get(T.get(com.paintedvoid.PaintedVoid.class, "paintServer"), "paints");
            paints.put(key, pixels);
            s.getPlayerList().getPlayers().forEach(player -> net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new com.paintedvoid.net.Payloads.SyncPaint(key, 0, pixels, "test")));
        });
    }

    public interface Pattern {
        int at(int face, int x, int y);
    }

    public static int[] pattern(String id, Pattern pattern) {
        int[] pixels = new int[PaintKeys.pixels(Identifier.parse(id))];

        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = pattern.at(i / 256, i % 16, i % 256 / 16);
        }

        return pixels;
    }

    /** A painting for something with a 3D shape. */
    public static int[] shape(java.util.function.IntBinaryOperator pattern) {
        int[] pixels = new int[64 * 64];

        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = pattern.applyAsInt(i % 64, i / 64);
        }

        return pixels;
    }

    public static Map<Identifier, int[]> all(Function<Identifier, int[]> painter) {
        Map<Identifier, int[]> all = new HashMap<>();
        PaintKeys.allKeys().forEach(key -> {
            int[] pixels = painter.apply(key);

            if (pixels != null) {
                all.put(key, pixels);
            }
        });
        return all;
    }
}
