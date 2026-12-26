package com.paintedvoid.net;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class Payloads {
    private Payloads() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String name) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, name));
    }

    /** Server -> client: open the painter for this key. */
    public record OpenPainter(Identifier key) implements CustomPacketPayload {
        public static final Type<OpenPainter> ID = id("open_painter");
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenPainter> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new OpenPainter(buf.readIdentifier()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Server -> client: a finished painting (sent on join and whenever someone paints). */
    public record SyncPaint(Identifier key, int[] pixels, String painter) implements CustomPacketPayload {
        public static final Type<SyncPaint> ID = id("sync_paint");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeVarIntArray(p.pixels); buf.writeUtf(p.painter); },
                buf -> new SyncPaint(buf.readIdentifier(), buf.readVarIntArray(PaintKeys.MAX_PIXELS), buf.readUtf(64)));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: here is my painting. */
    public record SubmitPaint(Identifier key, int[] pixels) implements CustomPacketPayload {
        public static final Type<SubmitPaint> ID = id("submit_paint");
        public static final StreamCodec<RegistryFriendlyByteBuf, SubmitPaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeVarIntArray(p.pixels); },
                buf -> new SubmitPaint(buf.readIdentifier(), buf.readVarIntArray(PaintKeys.MAX_PIXELS)));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: open the painter again for this key, to change its painting. */
    public record Repaint(Identifier key) implements CustomPacketPayload {
        public static final Type<Repaint> ID = id("repaint");
        public static final StreamCodec<RegistryFriendlyByteBuf, Repaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new Repaint(buf.readIdentifier()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: I closed the painter without finishing. */
    public record CancelPaint(Identifier key) implements CustomPacketPayload {
        public static final Type<CancelPaint> ID = id("cancel_paint");
        public static final StreamCodec<RegistryFriendlyByteBuf, CancelPaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new CancelPaint(buf.readIdentifier()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
}
