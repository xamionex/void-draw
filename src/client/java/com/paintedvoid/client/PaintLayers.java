package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.net.Payloads;
import net.minecraft.resources.Identifier;

import java.io.*;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * A painting with its effects, which can still be changed. Everything that's painted after an effect lies on top of it.
 * Nothing in here ever changes, so that undo can go back to it.
 */
record PaintLayers(int width, int[] base, List<Layer> layers) {
    /** Of all sides together. */
    static final int MAX_EFFECTS = 128;
    private static final int P = PaintKeys.PIXELS, VERSION = 1;

    sealed interface Layer {
        void draw(int[] pixels, int width);
    }

    /**
     * @param areas what it changes
     * @param face the face of a block that it's on, which goes on some others too
     * @param copies a bit for each of those
     */
    record Effect(PaintEffect effect, List<Match.Area> areas, int face, int copies) implements Layer {
        @Override
        public void draw(int[] pixels, int width) {
            effect.apply(pixels, width, areas);
            for (int f = 0; f < 6; f++) if ((copies >> f & 1) != 0) System.arraycopy(pixels, face * P, pixels, f * P, P);
        }

        /** Is it on this face of a block? */
        boolean isOn(int face) { return (copies >> face & 1) != 0 || areas.stream().anyMatch(a -> a.y1() / PaintKeys.SIZE == face); }

        boolean isMirror() { return effect.kind() == PaintEffect.Kind.MIRROR; }

        /** Every pixel that it can change. */
        private BitSet targets(int width) {
            BitSet all = new BitSet();
            for (Match.Area a : areas) for (int y = a.y1(); y < a.y2(); y++) all.set(y * width + a.x1(), y * width + a.x2());
            for (int f = 0; f < 6; f++) if ((copies >> f & 1) != 0) all.set(f * P, (f + 1) * P);
            return all;
        }
    }

    /** @param pixels only the ones in where count */
    private record Paint(BitSet where, int[] pixels) implements Layer {
        @Override
        public void draw(int[] to, int width) { where.stream().forEach(i -> to[i] = pixels[i]); }
    }

    static PaintLayers of(int width, int[] pixels) { return new PaintLayers(width, pixels, List.of()); }

    boolean hasEffects() { return !layers.isEmpty(); }

    int[] render() {
        int[] pixels = base.clone();
        for (Layer layer : layers) layer.draw(pixels, width);
        return pixels;
    }

    PaintLayers with(Effect effect) {
        List<Layer> all = new ArrayList<>(layers);
        all.add(effect);
        return tidy(all);
    }

    PaintLayers with(int index, Effect effect) {
        List<Layer> all = new ArrayList<>(layers);
        all.set(index, effect);
        return tidy(all);
    }

    PaintLayers without(int index) {
        List<Layer> all = new ArrayList<>(layers);
        all.remove(index);
        return tidy(all);
    }

    /** With what was painted since then. Both are the whole painting, the way it looks. */
    PaintLayers painted(int[] before, int[] now) {
        if (!hasEffects()) return of(width, now);
        BitSet where = new BitSet();
        for (int i = 0; i < now.length; i++) if (before[i] != now[i]) where.set(i);
        List<Layer> all = new ArrayList<>(layers);
        if (all.getLast() instanceof Paint top) {
            all.removeLast();
            where.or(top.where);
        }
        // nothing is left of effects that were painted over completely
        for (int i = all.size() - 1; i >= 0 && all.get(i) instanceof Effect effect; i--) {
            if (effect.isMirror()) continue;
            BitSet left = effect.targets(width);
            left.andNot(where);
            if (!left.isEmpty()) break;
            all.remove(i);
        }
        all.add(new Paint(where, now));
        return tidy(all);
    }

    /** Joins everything that was painted without an effect in between. */
    private PaintLayers tidy(List<Layer> all) {
        int[] bottom = base;
        List<Layer> out = new ArrayList<>();
        for (Layer layer : all) {
            if (!(layer instanceof Paint paint)) out.add(layer);
            else if (out.isEmpty()) {
                bottom = bottom.clone();
                paint.draw(bottom, width);
            } else if (out.getLast() instanceof Paint below) {
                int[] pixels = below.pixels.clone();
                paint.draw(pixels, width);
                BitSet where = (BitSet) below.where.clone();
                where.or(paint.where);
                out.set(out.size() - 1, new Paint(where, pixels));
            } else out.add(paint);
        }
        return new PaintLayers(width, bottom, List.copyOf(out));
    }

    /** The first effect becomes a part of the painting. */
    private PaintLayers flattenFirst() {
        int[] bottom = base.clone();
        layers.getFirst().draw(bottom, width);
        return of(width, bottom).tidy(new ArrayList<>(layers.subList(1, layers.size())));
    }

    // ------------------------------------------------------------------ saving

    /** Empty without effects, because then the painting itself is enough. If it gets too large, the oldest effects can't be changed any more. */
    byte[] write() {
        PaintLayers all = this;
        while (all.hasEffects()) {
            byte[] data = all.pack();
            if (data.length <= Payloads.MAX_EFFECT_BYTES) return data;
            all = all.flattenFirst();
        }
        return new byte[0];
    }

    private byte[] pack() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(bytes)))) {
            out.writeByte(VERSION);
            out.writeInt(width);
            out.writeInt(base.length);
            for (int p : base) out.writeInt(p);
            out.writeShort(layers.size());
            for (Layer layer : layers) {
                out.writeBoolean(layer instanceof Effect);
                switch (layer) {
                    case Effect e -> {
                        out.writeUTF(e.effect.kind().name());
                        for (int value : e.effect.values()) out.writeInt(value);
                        out.writeShort(e.areas.size());
                        for (Match.Area a : e.areas) for (int i : new int[]{a.x1(), a.y1(), a.x2(), a.y2()}) out.writeShort(i);
                        out.writeByte(e.face);
                        out.writeByte(e.copies);
                    }
                    case Paint p -> {
                        for (int i = 0; i < base.length; i++) {
                            out.writeBoolean(p.where.get(i));
                            if (p.where.get(i)) out.writeInt(p.pixels[i]);
                        }
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /**
     * @param pixels what the painting looks like
     * @return without effects if they don't belong to it, for example because someone with an older version painted it again
     */
    static PaintLayers read(byte[] data, int width, int[] pixels) {
        PaintLayers plain = of(width, pixels);
        if (data.length == 0) return plain;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(data))))) {
            if (in.readByte() != VERSION || in.readInt() != width || in.readInt() != pixels.length) return plain;
            int[] base = new int[pixels.length];
            for (int i = 0; i < base.length; i++) base[i] = in.readInt();
            List<Layer> layers = new ArrayList<>();
            int count = in.readUnsignedShort();
            if (count > 2 * MAX_EFFECTS) return plain;
            for (int i = 0; i < count; i++) layers.add(in.readBoolean() ? readEffect(in, width, pixels.length) : readPaint(in, pixels.length));
            PaintLayers found = of(width, base).tidy(layers);
            return looksSame(found.render(), pixels) ? found : plain;
        } catch (IOException | RuntimeException e) {
            // a newer version can have effects that this one doesn't know
            PaintedVoid.LOGGER.warn("Could not read the effects of a painting", e);
            return plain;
        }
    }

    private static Effect readEffect(DataInputStream in, int width, int length) throws IOException {
        PaintEffect.Kind kind = PaintEffect.Kind.valueOf(in.readUTF());
        List<Integer> values = new ArrayList<>();
        for (PaintEffect.Setting s : kind.settings) values.add(Math.clamp(in.readInt(), s.min(), s.max()));
        List<Match.Area> areas = new ArrayList<>();
        for (int i = in.readUnsignedShort(); i > 0; i--) {
            Match.Area a = new Match.Area(in.readUnsignedShort(), in.readUnsignedShort(), in.readUnsignedShort(), in.readUnsignedShort());
            if (a.x1() >= a.x2() || a.y1() >= a.y2() || a.x2() > width || a.y2() > length / width) throw new IOException("Area outside of the painting");
            areas.add(a);
        }
        int face = in.readUnsignedByte(), copies = in.readUnsignedByte();
        if (copies != 0 && (face > 5 || copies > 63 || length != 6 * P)) throw new IOException("Not a block");
        return new Effect(new PaintEffect(kind, List.copyOf(values)), List.copyOf(areas), face, copies);
    }

    private static Paint readPaint(DataInputStream in, int length) throws IOException {
        BitSet where = new BitSet();
        int[] pixels = new int[length];
        for (int i = 0; i < length; i++) {
            if (!in.readBoolean()) continue;
            where.set(i);
            pixels[i] = in.readInt();
        }
        return new Paint(where, pixels);
    }

    /** Clear pixels can have any color. */
    private static boolean looksSame(int[] a, int[] b) {
        for (int i = 0; i < a.length; i++) if (a[i] != b[i] && (a[i] >>> 24 != 0 || b[i] >>> 24 != 0)) return false;
        return true;
    }

    // ------------------------------------------------------------------ from the server

    /** Comes right before the painter opens. */
    private static Payloads.SyncEffects received;

    static void accept(Payloads.SyncEffects effects) { received = effects; }

    static byte[] take(Identifier key) {
        byte[] data = received != null && received.key().equals(key) ? received.data() : new byte[0];
        received = null;
        return data;
    }
}
