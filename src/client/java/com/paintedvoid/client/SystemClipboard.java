package com.paintedvoid.client;

import com.paintedvoid.PaintedVoid;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLStdinc;
import org.lwjgl.sdl.SDL_ClipboardCleanupCallback;
import org.lwjgl.sdl.SDL_ClipboardDataCallback;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Pictures in the clipboard of the computer. The game itself only uses it for text. Everything here has to run on the render thread. */
final class SystemClipboard {
    private static final String PNG = "image/png", BMP = "image/bmp", FILES = "text/uri-list";
    /** The best ones first. Windows gives screenshots as BMP. */
    private static final List<String> READABLE = List.of(PNG, BMP, "image/jpeg", "image/gif", "image/tiff");
    /** Bigger pictures lose some detail while they're read, which nobody can see once they're pixelized. */
    private static final int LONGEST = 2048;

    /** What other programs can ask for at any time, until something else is copied. */
    private static Map<String, ByteBuffer> offered = Map.of();
    private static SDL_ClipboardDataCallback callback;
    /** SDL doesn't need one, but LWJGL does. */
    private static SDL_ClipboardCleanupCallback cleanup;

    private SystemClipboard() {}

    /** @return whether other programs can paste it */
    static boolean write(Picture picture) {
        Map<String, ByteBuffer> before = offered, next = new HashMap<>();
        try {
            next.put(PNG, encode(picture, "png", BufferedImage.TYPE_INT_ARGB));
            next.put(BMP, encode(picture, "bmp", BufferedImage.TYPE_INT_RGB));
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not copy a picture", e);
            next.values().forEach(MemoryUtil::memFree);
            return false;
        }
        if (callback == null) {
            callback = SDL_ClipboardDataCallback.create(SystemClipboard::answer);
            cleanup = SDL_ClipboardCleanupCallback.create(user -> {});
        }
        offered = next;
        boolean done;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer types = stack.pointers(stack.UTF8(PNG), stack.UTF8(BMP));
            done = SDLClipboard.SDL_SetClipboardData(callback, cleanup, 0, types);
        }
        if (!done) PaintedVoid.LOGGER.warn("Could not copy a picture: {}", SDLError.SDL_GetError());
        before.values().forEach(MemoryUtil::memFree); // nothing asks for the last one any more
        return done;
    }

    private static long answer(long user, long type, long size) {
        ByteBuffer data = offered.get(MemoryUtil.memUTF8Safe(type));
        MemoryUtil.memPutAddress(size, data == null ? 0 : data.remaining());
        return data == null ? 0 : MemoryUtil.memAddress(data);
    }

    private static ByteBuffer encode(Picture picture, String format, int type) throws IOException {
        BufferedImage image = new BufferedImage(picture.w(), picture.h(), type);
        image.setRGB(0, 0, picture.w(), picture.h(), picture.px(), 0, picture.w());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, format, out)) throw new IOException("Can't write " + format);
        return MemoryUtil.memAlloc(out.size()).put(out.toByteArray()).flip();
    }

    /** The picture in the clipboard, or the first file in it if that's one. Null if there is none. */
    static @Nullable Picture read() {
        for (String type : READABLE) {
            byte[] data = data(type);
            Picture picture = data == null ? null : decode(data, type);
            if (picture != null) return picture;
        }
        byte[] files = data(FILES);
        return files == null ? null : readFile(new String(files, StandardCharsets.UTF_8));
    }

    private static byte @Nullable [] data(String type) {
        if (!SDLClipboard.SDL_HasClipboardData(type)) return null;
        ByteBuffer data = SDLClipboard.SDL_GetClipboardData(type);
        if (data == null) return null;
        try {
            byte[] out = new byte[data.remaining()];
            data.get(out);
            return out.length == 0 ? null : out;
        } finally {
            SDLStdinc.nSDL_free(MemoryUtil.memAddress0(data));
        }
    }

    private static @Nullable Picture readFile(String list) {
        for (String line : list.split("[\r\n\0]+")) {
            if (!line.startsWith("file:")) continue;
            try {
                Path file = Path.of(URI.create(line.strip()));
                return Files.isRegularFile(file) ? decode(Files.readAllBytes(file), file.getFileName().toString()) : null;
            } catch (IOException | RuntimeException e) {
                PaintedVoid.LOGGER.warn("Could not read {}", line, e);
                return null;
            }
        }
        return null;
    }

    private static @Nullable Picture decode(byte[] data, String name) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                var param = reader.getDefaultReadParam();
                int step = Math.max(1, Math.ceilDiv(Math.max(reader.getWidth(0), reader.getHeight(0)), LONGEST));
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage image = reader.read(0, param);
                int w = image.getWidth(), h = image.getHeight();
                return new Picture(w, h, image.getRGB(0, 0, w, h, null, 0, w));
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            PaintedVoid.LOGGER.warn("Could not read the picture {} from the clipboard", name, e);
            return null;
        }
    }
}
