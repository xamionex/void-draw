package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Wraps every block model: a clear block keeps its normal shape (drawn as sky, see SkyBlocks); once painted it renders the
 * original shape with each face using its own painted face.
 */
public final class PaintedBlockModel implements BlockStateModel {
    private final BlockStateModel wrapped;
    private final Block block;
    private final Identifier key;
    private final int faces;
    private final Sprite paint;
    private final Map<BlockModelPart, BlockModelPart> parts = new ConcurrentHashMap<>();
    private volatile Map<Sprite, EnumSet<Direction>> defaultFaces;

    public PaintedBlockModel(BlockStateModel wrapped, Block block, Sprite paint) {
        this.wrapped = wrapped;
        this.block = block;
        this.key = PaintKeys.of(block);
        this.faces = PaintKeys.faces(key);
        this.paint = paint;
    }

    public BlockStateModel wrapped() { return wrapped; }

    /** The unpainted model of the block's default state, e.g. an upright log or a north-facing furnace. */
    public static List<BlockModelPart> defaultParts(Identifier key) {
        BlockState state = Registries.BLOCK.get(key).getDefaultState();
        BlockStateModel m = MinecraftClient.getInstance().getBlockRenderManager().getModels().getModel(state);
        if (m instanceof PaintedBlockModel pm) m = pm.wrapped;
        List<BlockModelPart> out = new ArrayList<>();
        m.addParts(Random.create(42L), out);
        return out;
    }

    private static List<BakedQuad> allQuads(BlockModelPart p) {
        List<BakedQuad> out = new ArrayList<>(p.getQuads(null));
        for (Direction d : Direction.values()) out.addAll(p.getQuads(d));
        return out;
    }

    /** Which faces each vanilla texture sits on in the default state. */
    private Map<Sprite, EnumSet<Direction>> defaultFaces() {
        Map<Sprite, EnumSet<Direction>> m = defaultFaces;
        if (m == null) {
            m = new HashMap<>();
            try {
                for (BlockModelPart p : defaultParts(key))
                    for (BakedQuad q : allQuads(p))
                        m.computeIfAbsent(q.sprite(), s -> EnumSet.noneOf(Direction.class)).add(q.face());
            } catch (Exception ignored) {}
            defaultFaces = m;
        }
        return m;
    }

    /**
     * Picks the painted face for a quad. Faces follow the block: a log lying on its side shows
     * its painted top on the end, and a furnace's painted front turns with the furnace.
     */
    private int faceOf(BakedQuad q) {
        Direction d = q.face();
        EnumSet<Direction> set = defaultFaces().get(q.sprite());
        if (set == null || set.isEmpty() || set.contains(d)) return d.ordinal();
        for (Direction o : set) if (o.getDirection() == d.getDirection()) return o.ordinal();
        return set.iterator().next().ordinal();
    }

    @Override
    public void addParts(Random random, List<BlockModelPart> out) {
        if (!PaintFlag.painted(block)) {
            // Clear block: keep its normal shape. It's drawn in the "solid" layer, which only blocks
            // the view (see SkyBlocks), so you see the sky through it and nothing behind it.
            wrapped.addParts(random, out);
            return;
        }
        int start = out.size();
        wrapped.addParts(random, out);
        for (int i = start; i < out.size(); i++) {
            out.set(i, parts.computeIfAbsent(out.get(i), Part::new));
        }
    }

    @Override
    public Sprite particleSprite() {
        return paint;
    }

    private final class Part implements BlockModelPart {
        private final BlockModelPart original;
        private final List<BakedQuad> general;
        private final Map<Direction, List<BakedQuad>> sided = new EnumMap<>(Direction.class);

        Part(BlockModelPart original) {
            this.original = original;
            this.general = Retexture.quads(original.getQuads(null), paint, faces, PaintedBlockModel.this::faceOf);
            for (Direction d : Direction.values())
                sided.put(d, Retexture.quads(original.getQuads(d), paint, faces, PaintedBlockModel.this::faceOf));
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
        public Sprite particleSprite() {
            return paint;
        }
    }
}
