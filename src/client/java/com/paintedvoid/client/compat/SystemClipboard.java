package com.paintedvoid.client.compat;

import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.Picture;
import org.jspecify.annotations.Nullable;
//? if >=26.3 {
import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLStdinc;
import org.lwjgl.sdl.SDL_ClipboardCleanupCallback;
import org.lwjgl.sdl.SDL_ClipboardDataCallback;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
//?} else
/*import net.minecraft.util.Util;*/

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
//? if <26.3 {
/*import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.SystemFlavorMap;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
*///?}
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
//? if <26.3
/*import java.io.File;*/
import java.io.IOException;
//? if <26.3
/*import java.io.InputStream;*/
//? if >=26.3 {
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
//?}
import java.nio.file.Files;
import java.nio.file.Path;
//? if >=26.3 {
import java.util.HashMap;
//?}
import java.util.Iterator;
import java.util.List;
//? if >=26.3 {
import java.util.Map;
//?} else {
/*import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
*///?}

/** Pictures in the clipboard of the computer. The game itself only uses it for text. Everything here has to run on the render thread. */
public final class SystemClipboard {
    /** Bigger pictures lose some detail while they're read, which nobody can see once they're pixelized. */
    private static final int LONGEST = 2048;

    private static final String PNG = "image/png", BMP = "image/bmp";
    /** The best ones first. Windows gives screenshots as BMP. */
    private static final List<String> READABLE = List.of(PNG, BMP, "image/jpeg", "image/gif", "image/tiff");

    private SystemClipboard() {}

    //? if >=26.3 {
    private static final String FILES = "text/uri-list";

    /** What other programs can ask for at any time, until something else is copied. */
    private static Map<String, ByteBuffer> offered = Map.of();
    private static SDL_ClipboardDataCallback callback;
    /** SDL doesn't need one, but LWJGL does. */
    private static SDL_ClipboardCleanupCallback cleanup;

    private static ByteBuffer memory(byte[] data) { return MemoryUtil.memAlloc(data.length).put(data).flip(); }

    /** @return whether other programs can paste it */
    public static boolean write(Picture picture) {
        Map<String, ByteBuffer> before = offered, next = new HashMap<>();
        try {
            next.put(PNG, memory(encode(picture, "png", BufferedImage.TYPE_INT_ARGB)));
            next.put(BMP, memory(encode(picture, "bmp", BufferedImage.TYPE_INT_RGB)));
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

    /** The picture in the clipboard, or the first file in it if that's one. Null if there is none. */
    public static @Nullable Picture read() {
        for (String type : READABLE) {
            byte[] data = data(type);
            Picture picture = data == null ? null : decode(data, type);
            if (picture != null) return picture;
        }
        byte[] files = data(FILES);
        return files == null ? null : readFiles(new String(files, StandardCharsets.UTF_8));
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

    private static @Nullable Picture readFiles(String list) {
        for (String line : list.split("[\r\n\0]+")) {
            if (!line.startsWith("file:")) continue;
            try {
                return readFile(Path.of(URI.create(line.strip())));
            } catch (IOException | RuntimeException e) {
                PaintedVoid.LOGGER.warn("Could not read {}", line, e);
                return null;
            }
        }
        return null;
    }
    //?} else {
    /*// Before 26.3 the game uses GLFW, which only knows text. Java has a clipboard too, but on macOS that one doesn't work together with GLFW.
    private static final boolean MAC = Util.getPlatform() == Util.OS.OSX;
    private static final int TIMEOUT = 2;

    /^* Java waits for the program that has copied something. That could be the game, which doesn't answer while it waits. ^/
    private static final ExecutorService THREAD = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "Void Paint clipboard");
        thread.setDaemon(true);
        return thread;
    });

    private static <T> @Nullable T ask(Callable<T> question, String what) {
        var answer = THREAD.submit(question);
        try {
            return answer.get(TIMEOUT, TimeUnit.SECONDS);
        } catch (Exception e) {
            answer.cancel(true);
            PaintedVoid.LOGGER.warn("Could not {} a picture", what, e);
            return null;
        }
    }

    /^* What was copied here, until something else is copied. ^/
    private static volatile @Nullable Copied offered;

    private record Copied(Picture picture) implements Transferable, ClipboardOwner {
        @Override public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[]{DataFlavor.imageFlavor}; }
        @Override public boolean isDataFlavorSupported(DataFlavor flavor) { return DataFlavor.imageFlavor.equals(flavor); }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
            return image(picture, BufferedImage.TYPE_INT_ARGB);
        }

        @Override public void lostOwnership(Clipboard clipboard, Transferable contents) { if (offered == this) offered = null; }
    }

    /^* It only exists because of MainMixin. ^/
    private static Clipboard java() { return Toolkit.getDefaultToolkit().getSystemClipboard(); }

    /^* @return whether other programs can paste it ^/
    public static boolean write(Picture picture) {
        return Boolean.TRUE.equals(ask(() -> {
            if (MAC) return writeMac(encode(picture, "png", BufferedImage.TYPE_INT_ARGB));
            Copied copied = new Copied(picture);
            java().setContents(copied, copied);
            offered = copied;
            return true;
        }, "copy"));
    }

    /^* The picture in the clipboard, or the first file in it if that's one. Null if there is none. ^/
    public static @Nullable Picture read() {
        return ask(() -> {
            if (MAC) return readMac();
            Copied own = offered;
            if (own != null) return own.picture();
            Clipboard from = java();
            Picture picture = Util.getPlatform() == Util.OS.WINDOWS ? readImage(from) : readTypes(from);
            if (picture != null || !from.isDataFlavorAvailable(DataFlavor.javaFileListFlavor)) return picture;
            List<?> files = (List<?>) from.getData(DataFlavor.javaFileListFlavor);
            return files.isEmpty() ? null : readFile(((File) files.getFirst()).toPath());
        }, "paste");
    }

    private static @Nullable Picture readImage(Clipboard from) throws IOException, UnsupportedFlavorException {
        if (!from.isDataFlavorAvailable(DataFlavor.imageFlavor)) return null;
        Image image = (Image) from.getData(DataFlavor.imageFlavor);
        BufferedImage copy = new BufferedImage(image.getWidth(null), image.getHeight(null), BufferedImage.TYPE_INT_ARGB);
        var graphics = copy.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        // like other pictures, this loses some detail if it's big
        return decode(encode(new Picture(copy.getWidth(), copy.getHeight(), copy.getRGB(0, 0, copy.getWidth(), copy.getHeight(), null, 0, copy.getWidth())), "png", BufferedImage.TYPE_INT_ARGB), "image");
    }

    /^* Otherwise Java asks for any type on Linux, and the other program needs seconds to make some of them. ^/
    private static @Nullable Picture readTypes(Clipboard from) throws ClassNotFoundException {
        for (String type : READABLE) {
            DataFlavor flavor = new DataFlavor(type + ";class=java.io.InputStream");
            ((SystemFlavorMap) SystemFlavorMap.getDefaultFlavorMap()).addFlavorForUnencodedNative(type, flavor);
            try (InputStream in = (InputStream) from.getData(flavor)) {
                Picture picture = decode(in.readAllBytes(), type);
                if (picture != null) return picture;
            } catch (UnsupportedFlavorException e) {
                // the program doesn't have this one
            } catch (IOException e) {
                PaintedVoid.LOGGER.warn("Could not get a picture as {}", type, e);
            }
        }
        return null;
    }

    private static boolean script(String... lines) throws IOException, InterruptedException {
        List<String> command = new java.util.ArrayList<>(List.of("osascript"));
        for (String line : lines) command.addAll(List.of("-e", line));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        if (process.waitFor(TIMEOUT, TimeUnit.SECONDS)) return process.exitValue() == 0;
        process.destroy();
        return false;
    }

    private static boolean writeMac(byte[] png) throws IOException, InterruptedException {
        Path file = Files.createTempFile("voidpaint", ".png");
        try {
            Files.write(file, png);
            return script("set the clipboard to (read (POSIX file \"" + file + "\") as «class PNGf»)");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static @Nullable Picture readMac() throws IOException, InterruptedException {
        Path file = Files.createTempFile("voidpaint", ".png");
        try {
            boolean done = script("set picture to (the clipboard as «class PNGf»)", "set out to open for access (POSIX file \"" + file + "\") with write permission", "write picture to out", "close access out");
            return done && Files.size(file) > 0 ? readFile(file) : null;
        } finally {
            Files.deleteIfExists(file);
        }
    }
    *///?}

    private static @Nullable Picture readFile(Path file) throws IOException {
        return Files.isRegularFile(file) ? decode(Files.readAllBytes(file), file.getFileName().toString()) : null;
    }

    private static byte[] encode(Picture picture, String format, int type) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image(picture, type), format, out)) throw new IOException("Can't write " + format);
        return out.toByteArray();
    }

    private static BufferedImage image(Picture picture, int type) {
        BufferedImage image = new BufferedImage(picture.w(), picture.h(), type);
        image.setRGB(0, 0, picture.w(), picture.h(), picture.px(), 0, picture.w());
        return image;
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
