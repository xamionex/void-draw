package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Wraps every block model: a clear block keeps its normal shape (drawn as sky, see SkyBlocks); once painted it renders the
 * original shape with each face using its own painted face.
 */
public final class PaintedBlockModel implements BlockStateModel {
    private final BlockStateModel wrapped;
    private final BlockState state;
    private final Block block;
    private final Identifier key;
    private final Material.Baked[] paint;
    private final Material.Baked blank;
    private final SeeThrough seeThrough;
    private final Map<BlockStateModelPart, BlockStateModelPart> parts = new ConcurrentHashMap<>();
    private volatile Map<TextureAtlasSprite, EnumSet<Direction>> defaultFaces;

    /** @param paint the painted faces (see PaintSheet) */
    public PaintedBlockModel(BlockStateModel wrapped, BlockState state, Material.Baked[] paint, Material.Baked blank, SeeThrough seeThrough) {
        this.wrapped = wrapped;
        this.state = state;
        this.block = state.getBlock();
        this.key = PaintKeys.of(block);
        this.paint = paint;
        this.blank = blank;
        this.seeThrough = seeThrough;
    }

    public BlockStateModel wrapped() { return wrapped; }

    /** The unpainted model of the block's default state, e.g. an upright log or a north-facing furnace. */
    public static List<BlockStateModelPart> defaultParts(Identifier key) {
        return unpaintedParts(BuiltInRegistries.BLOCK.getValue(key).defaultBlockState());
    }

    /** The model of a state, or null if another mod replaced it. */
    static @Nullable PaintedBlockModel of(BlockState state) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state) instanceof PaintedBlockModel m ? m : null;
    }

    static List<BlockStateModelPart> unpaintedParts(BlockState state) {
        BlockStateModel m = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        if (m instanceof PaintedBlockModel pm) m = pm.wrapped;
        List<BlockStateModelPart> out = new ArrayList<>();
        m.collectParts(RandomSource.create(42L), out);
        return out;
    }

    /** All sides, but first the ones on the outside of the block. */
    static List<BakedQuad> quadsOutsideFirst(BlockStateModelPart p) {
        List<BakedQuad> out = new ArrayList<>();
        for (Direction d : Direction.values()) out.addAll(p.getQuads(d));
        out.addAll(p.getQuads(null));
        return out;
    }

    static List<BakedQuad> allQuads(BlockStateModelPart p) {
        List<BakedQuad> out = new ArrayList<>(p.getQuads(null));
        for (Direction d : Direction.values()) out.addAll(p.getQuads(d));
        return out;
    }

    /** Which faces each vanilla texture sits on in the default state. */
    private Map<TextureAtlasSprite, EnumSet<Direction>> defaultFaces() {
        Map<TextureAtlasSprite, EnumSet<Direction>> m = defaultFaces;
        if (m == null) {
            m = new HashMap<>();
            for (BlockStateModelPart p : defaultParts(key))
                for (BakedQuad q : allQuads(p))
                    m.computeIfAbsent(q.materialInfo().sprite(), s -> EnumSet.noneOf(Direction.class)).add(q.direction());
            defaultFaces = m;
        }
        return m;
    }

    /**
     * Picks the painted face for a quad. Faces follow the block: a log lying on its side shows
     * its painted top on the end, and a furnace's painted front turns with the furnace.
     */
    private Material.Baked faceOf(BakedQuad q) {
        return paint.length == 1 ? paint[0] : paint[faceIndex(q)];
    }

    int faceIndex(BakedQuad q) {
        Direction d = q.direction();
        EnumSet<Direction> set = defaultFaces().get(q.materialInfo().sprite());
        if (set == null || set.isEmpty() || set.contains(d)) return d.ordinal();
        for (Direction o : set) if (o.getAxisDirection() == d.getAxisDirection()) return o.ordinal();
        return set.iterator().next().ordinal();
    }

    private List<BakedQuad> paintQuads(List<BakedQuad> quads) {
        if (PaintKeys.isBedKey(key)) return BedShape.quads(quads, BedShape.pieceOf(state), state.getValue(BedBlock.FACING), paint);
        return Retexture.quads(quads, this::faceOf);
    }

    /** Clear blocks have no parts: outside of chunks (carried, falling, pushed by a piston...) they're invisible. */
    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> out) {
        if (!PaintFlag.painted(block)) {
            if (PaintFlag.visible(block)) wrapped.collectParts(random, out);
            return;
        }
        int start = out.size();
        wrapped.collectParts(random, out);
        for (int i = start; i < out.size(); i++) {
            out.set(i, parts.computeIfAbsent(out.get(i), Part::new));
        }
    }

    /**
     * In the world, a painted block is drawn twice: its normal shape in the "solid" layer, which only
     * blocks the view like a clear block does (see SkyBlocks), and its painting on top. So pixels left
     * clear show the sky, not whatever is behind the block. Blocks that are normally see-through
     * (leaves, vines, plants, glass) skip the first part, so you see through their clear pixels.
     */
    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                          Predicate<@Nullable Direction> cullTest) {
        boolean inChunk = level != BlockAndTintGetter.EMPTY && !(level instanceof MovingBlockRenderState);
        if (!PaintFlag.painted(block)) {
            if (PaintFlag.visible(block)) {
                if (inChunk) emitter.pushTransform(NOT_SOLID);
                wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
                if (inChunk) emitter.popTransform();
                return;
            }
            if (!inChunk) return;
            // Clear block: keep its normal shape. It's drawn in the "solid" layer, which only blocks
            // the view (see SkyBlocks), so you see the sky through it and nothing behind it.
            emitter.pushTransform(SOLID);
            wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
            emitter.popTransform();
            return;
        }
        List<BlockStateModelPart> list = new ArrayList<>();
        wrapped.collectParts(random, list);
        boolean blocksView = inChunk && !seeThrough.is(block); // leaves, glass etc: clear pixels stay see-through
        for (BlockStateModelPart original : list) {
            if (blocksView) {
                emitter.pushTransform(SOLID);
                original.emitQuads(emitter, cullTest);
                emitter.popTransform();
            }
            parts.computeIfAbsent(original, Part::new).emitQuads(emitter, cullTest);
        }
    }

    /** Puts every quad in the "solid" layer, keeping everything else (shading etc). */
    private static final QuadTransform SOLID = q -> {
        q.chunkLayer(ChunkSectionLayer.SOLID);
        return true;
    };

    /** Nothing shows in the "solid" layer, so blocks with their normal look have to stay out of it. */
    private static final QuadTransform NOT_SOLID = q -> {
        if (q.chunkLayer() == ChunkSectionLayer.SOLID) q.chunkLayer(ChunkSectionLayer.CUTOUT);
        return true;
    };

    @Override
    public Material.Baked particleMaterial() {
        if (!PaintFlag.painted(block)) return PaintFlag.visible(block) ? wrapped.particleMaterial() : blank;
        return particle(wrapped.particleMaterial());
    }

    /** The painted face that breaking particles come from: the one with the same texture as the normal particles. */
    private Material.Baked particle(Material.Baked original) {
        if (paint.length == 1) return paint[0];
        if (PaintKeys.isBedKey(key)) return paint[BedShape.top()];
        EnumSet<Direction> set = defaultFaces().get(original.sprite());
        Direction d = set == null || set.contains(Direction.UP) ? Direction.UP : set.iterator().next();
        return paint[d.ordinal()];
    }

    @Override
    public int materialFlags() {
        if (!PaintFlag.painted(block) && PaintFlag.visible(block)) return wrapped.materialFlags();
        return wrapped.materialFlags() & BakedQuad.FLAG_TRANSLUCENT; // paintings are never animated
    }

    private final class Part implements BlockStateModelPart {
        private final BlockStateModelPart original;
        private final List<BakedQuad> general;
        private final Map<Direction, List<BakedQuad>> sided = new EnumMap<>(Direction.class);

        Part(BlockStateModelPart original) {
            this.original = original;
            this.general = paintQuads(original.getQuads(null));
            for (Direction d : Direction.values()) sided.put(d, paintQuads(original.getQuads(d)));
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) {
            return side == null ? general : sided.get(side);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return original.useAmbientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return particle(original.particleMaterial());
        }

        @Override
        public int materialFlags() {
            return original.materialFlags() & BakedQuad.FLAG_TRANSLUCENT;
        }
    }
}
