package com.paintedvoid.client.compat;

//? if <1.21.5
/*import com.google.common.collect.MapMaker;*/
import com.paintedvoid.client.BlockPainting;
//? if >=1.21.4
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
//? if <1.21.4
/*import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;*/
//? if <1.21.5
/*import net.minecraft.client.renderer.block.model.ItemTransforms;*/
//? if >=1.21.9
import net.minecraft.client.renderer.block.MovingBlockRenderState;
//? if >=1.21.5 {
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
//?}
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//? if <1.21.5
/*import net.minecraft.client.resources.model.BakedModel;*/
import net.minecraft.client.resources.model.geometry.BakedQuad;
//? if >=26.1
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
//? if >=1.21.5
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
//? if >=1.21.4
import java.util.function.Predicate;
//? if <1.21.5
/*import java.util.function.Supplier;*/

/**
 * Wraps every block model: a clear block keeps its normal shape (drawn as sky, see SkyBlocks); once painted it renders the
 * original shape with each face using its own painted face.
 *
 * In the world, a painted block is drawn twice: its normal shape in the "solid" layer, which only
 * blocks the view like a clear block does (see SkyBlocks), and its painting on top. So pixels left
 * clear show the sky, not whatever is behind the block. Blocks that are normally see-through
 * (leaves, vines, plants, glass) skip the first part, so you see through their clear pixels.
 */
//? if >=1.21.5 {
public final class PaintedBlockModel implements BlockStateModel {
    private final BlockStateModel wrapped, normal;
    private final BlockPainting painting;
    private final Map<BlockPainting.Faces, Map<BlockStateModelPart, BlockStateModelPart>> parts = new ConcurrentHashMap<>();

    /** @param normal what an unpainted block has, which is the same apart from signs before 26.2 */
    public PaintedBlockModel(BlockStateModel wrapped, BlockStateModel normal, BlockPainting painting) {
        this.wrapped = wrapped;
        this.normal = normal;
        this.painting = painting;
    }

    public BlockStateModel wrapped() { return wrapped; }
//?} else {
/*public final class PaintedBlockModel implements BakedModel {
    private final BakedModel wrapped, normal;
    private final BlockPainting painting;
    /^* Chunks ask for the same ones again and again. Some mods make new ones every time, so they aren't kept longer than the original. ^/
    private final Map<BlockPainting.Faces, Map<BakedQuad, List<BakedQuad>>> quads = new ConcurrentHashMap<>();

    /^* @param normal what an unpainted block has, which is the same apart from signs and, before 1.21.2, torches ^/
    public PaintedBlockModel(BakedModel wrapped, BakedModel normal, BlockPainting painting) {
        this.wrapped = wrapped;
        this.normal = normal;
        this.painting = painting;
    }

    public BakedModel wrapped() { return wrapped; }
*///?}

    public BlockPainting painting() { return painting; }

    /** Blocks that are carried, falling or pushed by a piston aren't part of a chunk. */
    private static boolean isInChunk(BlockAndTintGetter level) {
        //? if >=1.21.9
        if (level instanceof MovingBlockRenderState) return false;
        //? if >=26.1
        if (level == BlockAndTintGetter.EMPTY) return false;
        //? if >=1.21.2 <26.1
        /*if (level instanceof net.minecraft.world.level.EmptyBlockAndTintGetter) return false;*/
        return !(level instanceof Level);
    }

    //? if >=1.21.5 {
    private BlockStateModelPart paint(BlockPainting.Faces faces, BlockStateModelPart part) {
        return parts.computeIfAbsent(faces, f -> new ConcurrentHashMap<>()).computeIfAbsent(part, p -> new Part(faces, p));
    }

    /** Clear blocks have no parts: outside of chunks they're invisible. */
    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> out) {
        BlockPainting.Faces faces = painting.current();
        if (faces == null) {
            if (painting.hasNormalLook()) normal.collectParts(random, out);
            return;
        }
        int start = out.size();
        wrapped.collectParts(random, out);
        for (int i = start; i < out.size(); i++) out.set(i, paint(faces, out.get(i)));
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest) {
        boolean inChunk = isInChunk(level);
        BlockPainting.Faces faces = painting.current();
        if (faces == null) {
            boolean look = painting.hasNormalLook();
            if (!look && !inChunk) return;
            if (inChunk) emitter.pushTransform(look ? q -> ChunkLayers.keepVisible(q, state) : ChunkLayers::makeSolid);
            (look ? normal : wrapped).emitQuads(emitter, level, pos, state, random, cullTest);
            if (inChunk) emitter.popTransform();
            return;
        }

        List<BlockStateModelPart> list = new ArrayList<>();
        wrapped.collectParts(random, list);
        boolean blocksView = inChunk && !painting.isSeeThrough();
        for (BlockStateModelPart original : list) {
            if (blocksView) {
                emitter.pushTransform(ChunkLayers::makeSolid);
                original.emitQuads(emitter, cullTest);
                emitter.popTransform();
            }
            //? if <26.1
            /*emitter.pushTransform(q -> ChunkLayers.makePainted(q, state));*/
            paint(faces, original).emitQuads(emitter, cullTest);
            //? if <26.1
            /*emitter.popTransform();*/
        }
    }
    //?} else {
    /*private List<BakedQuad> paint(BlockPainting.Faces faces, List<BakedQuad> originals) {
        Map<BakedQuad, List<BakedQuad>> painted = quads.computeIfAbsent(faces, f -> new MapMaker().weakKeys().makeMap());
        List<BakedQuad> out = new ArrayList<>(originals.size());
        for (BakedQuad q : originals) out.addAll(painted.computeIfAbsent(q, one -> faces.paint(List.of(one))));
        return out;
    }

    /^* Clear blocks have no sides: outside of chunks they're invisible. ^/
    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        BlockPainting.Faces faces = painting.current();
        if (faces != null) return paint(faces, wrapped.getQuads(state, side, random));
        return painting.hasNormalLook() ? normal.getQuads(state, side, random) : List.of();
    }

    //? if >=1.21.4 {
    @Override
    public void emitBlockQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, Predicate<@Nullable Direction> cullTest) {
        Runnable shape = () -> (painting.current() == null && painting.hasNormalLook() ? normal : wrapped).emitBlockQuads(emitter, level, state, pos, random, cullTest);
        Runnable painted = () -> BakedModel.super.emitBlockQuads(emitter, level, state, pos, random, cullTest);
    //?} else {
    /^@Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext emitter) {
        Runnable shape = () -> (painting.current() == null && painting.hasNormalLook() ? normal : wrapped).emitBlockQuads(level, state, pos, random, emitter);
        Runnable painted = () -> BakedModel.super.emitBlockQuads(level, state, pos, random, emitter);
    ^///?}
        boolean inChunk = isInChunk(level);
        if (painting.current() == null) {
            boolean look = painting.hasNormalLook();
            if (!look && !inChunk) return;
            if (inChunk) emitter.pushTransform(look ? q -> ChunkLayers.keepVisible(q, state) : ChunkLayers::makeSolid);
            shape.run();
            if (inChunk) emitter.popTransform();
            return;
        }
        if (inChunk && !painting.isSeeThrough()) {
            emitter.pushTransform(ChunkLayers::makeSolid);
            shape.run();
            emitter.popTransform();
        }
        emitter.pushTransform(q -> ChunkLayers.makePainted(q, state));
        painted.run(); // what getQuads returns
        emitter.popTransform();
    }

    @Override
    public boolean isVanillaAdapter() { return false; }

    @Override
    public boolean useAmbientOcclusion() { return wrapped.useAmbientOcclusion(); }

    @Override
    public boolean isGui3d() { return wrapped.isGui3d(); }

    @Override
    public boolean usesBlockLight() { return wrapped.usesBlockLight(); }

    @Override
    public ItemTransforms getTransforms() { return wrapped.getTransforms(); }

    //? if <1.21.4 {
    /^@Override
    public boolean isCustomRenderer() { return wrapped.isCustomRenderer(); }
    ^///?}
    //? if <1.21.2 {
    /^@Override
    public net.minecraft.client.renderer.block.model.ItemOverrides getOverrides() { return wrapped.getOverrides(); }
    ^///?}
    *///?}

    //? if >=26.1 {
    @Override
    public Material.Baked particleMaterial() {
        BlockPainting.Faces faces = painting.current();
        if (faces != null) return new Material.Baked(faces.particle(wrapped.particleMaterial().sprite()), false);
        return painting.hasNormalLook() ? wrapped.particleMaterial() : new Material.Baked(painting.blank, false);
    }

    @Override
    public int materialFlags() {
        if (painting.current() == null && painting.hasNormalLook()) return wrapped.materialFlags();
        return wrapped.materialFlags() & BakedQuad.FLAG_TRANSLUCENT; // paintings are never animated
    }
    //?} else if >=1.21.5 {
    /*@Override
    public TextureAtlasSprite particleIcon() {
        BlockPainting.Faces faces = painting.current();
        if (faces != null) return faces.particle(wrapped.particleIcon());
        return painting.hasNormalLook() ? wrapped.particleIcon() : painting.blank;
    }
    *///?} else {
    /*@Override
    public TextureAtlasSprite getParticleIcon() {
        BlockPainting.Faces faces = painting.current();
        if (faces != null) return faces.particle(wrapped.getParticleIcon());
        return painting.hasNormalLook() ? wrapped.getParticleIcon() : painting.blank;
    }
    *///?}

    //? if >=1.21.5 {
    private static final class Part implements BlockStateModelPart {
        private final BlockStateModelPart original;
        private final BlockPainting.Faces faces;
        private final List<BakedQuad> general;
        private final Map<Direction, List<BakedQuad>> sided = new EnumMap<>(Direction.class);

        Part(BlockPainting.Faces faces, BlockStateModelPart original) {
            this.faces = faces;
            this.original = original;
            this.general = faces.paint(original.getQuads(null));
            for (Direction d : Direction.values()) sided.put(d, faces.paint(original.getQuads(d)));
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) { return side == null ? general : sided.get(side); }

        @Override
        public boolean useAmbientOcclusion() { return original.useAmbientOcclusion(); }

        //? if >=26.1 {
        @Override
        public Material.Baked particleMaterial() { return new Material.Baked(faces.particle(original.particleMaterial().sprite()), false); }

        @Override
        public int materialFlags() { return original.materialFlags() & BakedQuad.FLAG_TRANSLUCENT; }
        //?} else {
        /*@Override
        public TextureAtlasSprite particleIcon() { return faces.particle(original.particleIcon()); }
        *///?}
    }
    //?}
}
