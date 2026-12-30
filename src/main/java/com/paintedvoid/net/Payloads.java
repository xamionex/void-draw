package com.paintedvoid.net;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.PaintedVoid;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;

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

    /**
     * Client -> server: the painting of what a mob wears. Comes right before SubmitPaint with the one of its body.
     * Versions before 2.8.0 can't receive this, and the other way round they can't receive MobLayers.
     */
    public record SubmitLayer(Identifier key, int width, int[] pixels) implements CustomPacketPayload {
        public static final Type<SubmitLayer> ID = id("submit_layer");
        public static final StreamCodec<RegistryFriendlyByteBuf, SubmitLayer> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeVarInt(p.width); buf.writeVarIntArray(p.pixels); },
                buf -> new SubmitLayer(buf.readIdentifier(), buf.readVarInt(), readPixels(buf)));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Effects of larger paintings stop being changeable, see PaintLayers in the client. */
    public static final int MAX_EFFECT_BYTES = 512 * 1024;

    /** Client -> server: the effects on a painting, so that they can still be changed later. Comes right before its pixels. Versions before 2.9.0 can't receive this or SyncEffects. */
    public record SubmitEffects(Identifier key, byte[] data) implements CustomPacketPayload {
        public static final Type<SubmitEffects> ID = id("submit_effects");
        public static final StreamCodec<RegistryFriendlyByteBuf, SubmitEffects> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeByteArray(p.data); },
                buf -> new SubmitEffects(buf.readIdentifier(), buf.readByteArray(MAX_EFFECT_BYTES)));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Server -> client: the same, right before the painter opens. Empty without effects. */
    public record SyncEffects(Identifier key, byte[] data) implements CustomPacketPayload {
        public static final Type<SyncEffects> ID = id("sync_effects");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncEffects> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeIdentifier(p.key); buf.writeByteArray(p.data); },
                buf -> new SyncEffects(buf.readIdentifier(), buf.readByteArray(MAX_EFFECT_BYTES)));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Never sent. It tells the server that this player's version can paint what mobs wear. */
    public record MobLayers() implements CustomPacketPayload {
        public static final Type<MobLayers> ID = id("mob_layers");
        public static final StreamCodec<RegistryFriendlyByteBuf, MobLayers> CODEC = StreamCodec.unit(new MobLayers());
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: open the painter again for this key, to change its painting. */
    public record Repaint(Identifier key) implements CustomPacketPayload {
        public static final Type<Repaint> ID = id("repaint");
        public static final StreamCodec<RegistryFriendlyByteBuf, Repaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new Repaint(buf.readIdentifier()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /**
     * Never sent. Whoever can receive this knows that the halves of doors and tall plants have separate paintings, which versions before 2.3.0 don't.
     */
    public record Halves() implements CustomPacketPayload {
        public static final Type<Halves> ID = id("halves");
        public static final StreamCodec<RegistryFriendlyByteBuf, Halves> CODEC = StreamCodec.unit(new Halves());
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Never sent either. It tells the other side that this version has a painting for every piece of armour, instead of one for the whole set. */
    public record ArmorPieces() implements CustomPacketPayload {
        public static final Type<ArmorPieces> ID = id("armor_pieces");
        public static final StreamCodec<RegistryFriendlyByteBuf, ArmorPieces> CODEC = StreamCodec.unit(new ArmorPieces());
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

    /** Server -> client: the percentages that are on, by name. Comes before Options. */
    public record Percentages(Map<String, Integer> values) implements CustomPacketPayload {
        public static final Type<Percentages> ID = id("percentages");
        public static final StreamCodec<RegistryFriendlyByteBuf, Percentages> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), Percentages::values, Percentages::new);
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: change a percentage. Only works for the host and operators. */
    public record SetPercentage(String option, int value) implements CustomPacketPayload {
        public static final Type<SetPercentage> ID = id("set_percentage");
        public static final StreamCodec<RegistryFriendlyByteBuf, SetPercentage> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeUtf(p.option); buf.writeVarInt(p.value); },
                buf -> new SetPercentage(buf.readUtf(), buf.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: turn an option on or off. Only works for the host and operators. By name, so that servers can ignore the ones they don't know. */
    public record SetNamedOption(String option, boolean value) implements CustomPacketPayload {
        public static final Type<SetNamedOption> ID = id("set_option_2");
        public static final StreamCodec<RegistryFriendlyByteBuf, SetNamedOption> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeUtf(p.option); buf.writeBoolean(p.value); },
                buf -> new SetNamedOption(buf.readUtf(), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: the same from versions before 2.0.0. */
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

    /** Client -> server: I closed the painter so that someone else can paint this. */
    public record PassPaint(Identifier key) implements CustomPacketPayload {
        public static final Type<PassPaint> ID = id("pass_paint");
        public static final StreamCodec<RegistryFriendlyByteBuf, PassPaint> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeIdentifier(p.key), buf -> new PassPaint(buf.readIdentifier()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: I opened or closed the painter. */
    public record Busy(boolean busy) implements CustomPacketPayload {
        public static final Type<Busy> ID = id("busy");
        public static final StreamCodec<RegistryFriendlyByteBuf, Busy> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeBoolean(p.busy), buf -> new Busy(buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Server -> client: another player did that. */
    public record PlayerBusy(UUID player, boolean busy) implements CustomPacketPayload {
        public static final Type<PlayerBusy> ID = id("player_busy");
        public static final StreamCodec<RegistryFriendlyByteBuf, PlayerBusy> CODEC = StreamCodec.ofMember(
                (p, buf) -> { buf.writeUUID(p.player); buf.writeBoolean(p.busy); },
                buf -> new PlayerBusy(buf.readUUID(), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: which worlds have paintings? */
    public record FindImports() implements CustomPacketPayload {
        public static final Type<FindImports> ID = id("find_imports");
        public static final StreamCodec<RegistryFriendlyByteBuf, FindImports> CODEC = StreamCodec.unit(new FindImports());
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Client -> server: bring the paintings of this world over. */
    public record RunImport(String world) implements CustomPacketPayload {
        public static final Type<RunImport> ID = id("run_import");
        public static final StreamCodec<RegistryFriendlyByteBuf, RunImport> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeUtf(p.world), buf -> new RunImport(buf.readUtf()));
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /**
     * A world with paintings.
     * @param files how many there are
     * @param missing how many of them are of things that nobody has painted here yet
     */
    public record Source(String world, boolean current, int files, int missing) {}

    /** Server -> client: the answer to FindImports. */
    public record Imports(List<Source> sources) implements CustomPacketPayload {
        public static final Type<Imports> ID = id("imports");
        public static final StreamCodec<RegistryFriendlyByteBuf, Imports> CODEC = StreamCodec.ofMember(
                (p, buf) -> {
                    buf.writeVarInt(p.sources.size());
                    for (Source s : p.sources) { buf.writeUtf(s.world); buf.writeBoolean(s.current); buf.writeVarInt(s.files); buf.writeVarInt(s.missing); }
                },
                buf -> {
                    List<Source> sources = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) sources.add(new Source(buf.readUtf(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt()));
                    return new Imports(sources);
                });
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    /** Server -> client: how the import went. Broken are the names of files that didn't work. */
    public record ImportDone(int paintings, List<String> broken) implements CustomPacketPayload {
        public static final Type<ImportDone> ID = id("import_done");
        public static final StreamCodec<RegistryFriendlyByteBuf, ImportDone> CODEC = StreamCodec.ofMember(
                (p, buf) -> {
                    buf.writeVarInt(p.paintings);
                    buf.writeVarInt(p.broken.size());
                    p.broken.forEach(buf::writeUtf);
                },
                buf -> {
                    int paintings = buf.readVarInt();
                    List<String> broken = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) broken.add(buf.readUtf());
                    return new ImportDone(paintings, broken);
                });
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
}
