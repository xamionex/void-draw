package com.paintedvoid.net;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.PaintedVoid;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.EnumSet;

public final class Payloads {
    private Payloads() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String name) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, name));
    }

    /** The largest painting of a mob, with up to 5 bytes for each pixel, and some room for the rest. */
    public static final int MAX_BYTES = PaintKeys.MAX_MOB_SIDE * PaintKeys.MAX_MOB_SIDE * 5 + 1024;

    private static int[] readPixels(RegistryFriendlyByteBuf buf) {
        return buf.readVarIntArray(PaintKeys.MAX_MOB_SIDE * PaintKeys.MAX_MOB_SIDE);
    }

    /**
     * Server -> client: open the painter for this key.
     * The name has a number because versions before 1.7 can't read the messages of this one. They count as players without the mod.
     * @param entity the mob to paint, or -1
     */
    public record OpenPainter(Identifier key, int entity) implements CustomPacketPayload {
        public static final Type<OpenPainter> ID = id("open_painter_2");
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenPainter> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeVarInt(p.entity); },
                buf -> new OpenPainter(buf.readIdentifier(), buf.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Server -> client: a finished painting (sent on join and whenever someone paints). */
    public record SyncPaint(Identifier key, int width, int[] pixels, String painter) implements CustomPacketPayload {
        public static final Type<SyncPaint> ID = id("sync_paint_2");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeVarInt(p.width); buf.writeVarIntArray(p.pixels); buf.writeUtf(p.painter); },
                buf -> new SyncPaint(buf.readIdentifier(), buf.readVarInt(), readPixels(buf), buf.readUtf(64)));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: here is my painting. The width only matters for mobs. */
    public record SubmitPaint(Identifier key, int width, int[] pixels) implements CustomPacketPayload {
        public static final Type<SubmitPaint> ID = id("submit_paint_2");
        public static final StreamCodec<RegistryFriendlyByteBuf, SubmitPaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeVarInt(p.width); buf.writeVarIntArray(p.pixels); },
                buf -> new SubmitPaint(buf.readIdentifier(), buf.readVarInt(), readPixels(buf)));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: open the painter again for this key, to change its painting. */
    public record Repaint(Identifier key) implements CustomPacketPayload {
        public static final Type<Repaint> ID = id("repaint");
        public static final StreamCodec<RegistryFriendlyByteBuf, Repaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new Repaint(buf.readIdentifier()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: open the painter for a mob. Automatic is when it's only because the player looked at it. */
    public record PaintMob(int entity, boolean automatic) implements CustomPacketPayload {
        public static final Type<PaintMob> ID = id("paint_mob");
        public static final StreamCodec<RegistryFriendlyByteBuf, PaintMob> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeVarInt(p.entity); buf.writeBoolean(p.automatic); },
                buf -> new PaintMob(buf.readVarInt(), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Server -> client: the options of this world, and whether this player can change them. */
    public record Options(EnumSet<PaintOption> on, boolean editable) implements CustomPacketPayload {
        public static final Type<Options> ID = id("options");
        public static final StreamCodec<RegistryFriendlyByteBuf, Options> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeEnumSet(p.on, PaintOption.class); buf.writeBoolean(p.editable); },
                buf -> new Options(buf.readEnumSet(PaintOption.class), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: change an option. Only works for the host and operators. */
    public record SetOption(PaintOption option, boolean value) implements CustomPacketPayload {
        public static final Type<SetOption> ID = id("set_option");
        public static final StreamCodec<RegistryFriendlyByteBuf, SetOption> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeEnum(p.option); buf.writeBoolean(p.value); },
                buf -> new SetOption(buf.readEnum(PaintOption.class), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: I closed the painter without finishing, or couldn't open it for this at all. */
    public record CancelPaint(Identifier key, boolean impossible) implements CustomPacketPayload {
        public static final Type<CancelPaint> ID = id("cancel_paint_2");
        public static final StreamCodec<RegistryFriendlyByteBuf, CancelPaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeBoolean(p.impossible); },
                buf -> new CancelPaint(buf.readIdentifier(), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
}
