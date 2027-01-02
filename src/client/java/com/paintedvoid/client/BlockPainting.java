package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.compat.BakedQuads;
import com.paintedvoid.client.compat.BlockModels;
import com.paintedvoid.client.compat.BlockPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Function;

/** Which of the painted faces belongs to which side of a block's normal model, see PaintedBlockModel. */
public final class BlockPainting {
    private final BlockState state;
    private final Block block;
    /** The painting of the block, and the one that's only for this half if it's the top of a door or tall plant. */
    private final Faces main, top;
    /** For things that need a texture before they're painted. */
    public final TextureAtlasSprite blank;
    private final SeeThrough seeThrough;

    /** @param paints the painted faces of a key (see PaintSheet) */
    public BlockPainting(BlockState state, Function<Identifier, TextureAtlasSprite[]> paints, TextureAtlasSprite blank, SeeThrough seeThrough) {
        this.state = state;
        this.block = state.getBlock();
        Identifier key = PaintKeys.of(block), half = PaintKeys.of(state);
        this.main = new Faces(key, paints.apply(key));
        this.top = half.equals(key) ? null : new Faces(half, paints.apply(half));
        this.blank = blank;
        this.seeThrough = seeThrough;
    }

    /** The painting that's on this block now, or null if it doesn't have one. */
    public @Nullable Faces current() {
        if (top != null && ClientPaints.get(top.key) != null) return top;
        return PaintFlag.painted(block) ? main : null;
    }

    /** Only matters for blocks that aren't painted. */
    public boolean hasNormalLook() { return PaintFlag.visible(block); }

    /** Do clear pixels of the painting stay see-through, like on leaves and glass? */
    public boolean isSeeThrough() { return seeThrough.is(block); }

    /** The painted face for a side of the normal model, in the painting with this key. */
    int faceIndex(Identifier key, BakedQuad q) {
        return (top != null && top.key.equals(key) ? top : main).faceIndex(q);
    }

    /** One of the paintings of the block. */
    public final class Faces {
        private final Identifier key;
        private final TextureAtlasSprite[] paint;
        private volatile Map<TextureAtlasSprite, EnumSet<Direction>> defaultFaces;

        private Faces(Identifier key, TextureAtlasSprite[] paint) {
            this.key = key;
            this.paint = paint;
        }

        /** Which faces each vanilla texture sits on in the default state, e.g. of an upright log or a north-facing furnace. */
        private Map<TextureAtlasSprite, EnumSet<Direction>> defaultFaces() {
            Map<TextureAtlasSprite, EnumSet<Direction>> m = defaultFaces;
            if (m == null) {
                m = new LinkedHashMap<>();
                // the tops of young pitcher crops are empty
                for (BlockPart p : BlockModels.unpaintedParts(this == top ? BlockShape.displayState(key) : BlockShape.defaultState(key)))
                    for (BakedQuad q : p.quads())
                        m.computeIfAbsent(BakedQuads.sprite(q), s -> EnumSet.noneOf(Direction.class)).add(BakedQuads.side(q));
                if (this == top) separate(m);
                defaultFaces = m;
            }
            return m;
        }

        /**
         * Picks the painted face for a quad. Faces follow the block: a log lying on its side shows
         * its painted top on the end, and a furnace's painted front turns with the furnace.
         */
        private TextureAtlasSprite faceOf(BakedQuad q) {
            return paint.length == 1 ? paint[0] : paint[faceIndex(q)];
        }

        int faceIndex(BakedQuad q) {
            Direction d = BakedQuads.side(q);
            EnumSet<Direction> set = defaultFaces().get(BakedQuads.sprite(q));
            if (set == null || set.isEmpty() || set.contains(d)) return d.ordinal();
            for (Direction o : set) if (o.getAxisDirection() == d.getAxisDirection()) return o.ordinal();
            return set.iterator().next().ordinal();
        }

        public List<BakedQuad> paint(List<BakedQuad> quads) {
            if (PaintKeys.isBedKey(key)) return BedShape.quads(quads, BedShape.pieceOf(state), state.getValue(BedBlock.FACING), paint);
            return Retexture.quads(quads, this::faceOf);
        }

        /** The painted face that breaking particles come from: the one with the same texture as the normal particles. */
        public TextureAtlasSprite particle(TextureAtlasSprite original) {
            if (paint.length == 1) return paint[0];
            if (PaintKeys.isBedKey(key)) return paint[BedShape.top()];
            EnumSet<Direction> set = defaultFaces().get(original);
            Direction d = set == null || set.contains(Direction.UP) ? Direction.UP : set.iterator().next();
            return paint[d.ordinal()];
        }
    }

    /**
     * The flower on top of a sunflower faces the same way as some of its leaves.
     * When different textures would share a face like that, each of them gets one for itself.
     */
    private static void separate(Map<TextureAtlasSprite, EnumSet<Direction>> faces) {
        EnumSet<Direction> free = EnumSet.allOf(Direction.class);
        boolean shared = false;
        for (EnumSet<Direction> set : faces.values()) for (Direction d : set) shared |= !free.remove(d);
        if (!shared || faces.size() > 6) return;
        free = EnumSet.allOf(Direction.class);
        // the ones with the fewest faces choose first
        List<EnumSet<Direction>> order = new ArrayList<>(faces.values());
        order.sort(Comparator.comparingInt(EnumSet::size));
        for (EnumSet<Direction> set : order) {
            set.retainAll(free);
            Direction own = set.isEmpty() ? free.iterator().next() : set.iterator().next();
            set.clear();
            set.add(own);
            free.remove(own);
        }
    }
}
