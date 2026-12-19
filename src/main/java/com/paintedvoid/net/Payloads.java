package com.paintedvoid.net;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Payloads {
    private Payloads() {}

    private static <T extends CustomPayload> CustomPayload.Id<T> id(String name) {
        return new CustomPayload.Id<>(Identifier.of(PaintedVoid.MOD_ID, name));
    }

    /** Server -> client: open the painter for this key. */
    public record OpenPainter(Identifier key) implements CustomPayload {
        public static final Id<OpenPainter> ID = id("open_painter");
        public static final PacketCodec<RegistryByteBuf, OpenPainter> CODEC = PacketCodec.of(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new OpenPainter(buf.readIdentifier()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server -> client: a finished painting (sent on join and whenever someone paints). */
    public record SyncPaint(Identifier key, int[] pixels, String painter) implements CustomPayload {
        public static final Id<SyncPaint> ID = id("sync_paint");
        public static final PacketCodec<RegistryByteBuf, SyncPaint> CODEC = PacketCodec.of(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeIntArray(p.pixels); buf.writeString(p.painter); },
                buf -> new SyncPaint(buf.readIdentifier(), buf.readIntArray(PaintKeys.PIXELS * 6), buf.readString(64)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client -> server: here is my painting. */
    public record SubmitPaint(Identifier key, int[] pixels) implements CustomPayload {
        public static final Id<SubmitPaint> ID = id("submit_paint");
        public static final PacketCodec<RegistryByteBuf, SubmitPaint> CODEC = PacketCodec.of(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeIntArray(p.pixels); },
                buf -> new SubmitPaint(buf.readIdentifier(), buf.readIntArray(PaintKeys.PIXELS * 6)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client -> server: I closed the painter without finishing. */
    public record CancelPaint(Identifier key) implements CustomPayload {
        public static final Id<CancelPaint> ID = id("cancel_paint");
        public static final PacketCodec<RegistryByteBuf, CancelPaint> CODEC = PacketCodec.of(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new CancelPaint(buf.readIdentifier()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
}
