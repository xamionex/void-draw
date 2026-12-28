package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.joml.Vector3fc;

import java.util.*;

/**
 * Works out from the model of a block how it's best painted.
 * However it's painted, the painting always has the same six faces, and this tells which pixels of those end up on the block.
 */
public final class BlockShape {
    public enum Kind {
        /** A full cube, or something without a normal model: six whole faces. */
        CUBE,
        /** Planes with the same texture on all of them, like flowers, crops and rails: one canvas for everything. */
        FLAT,
        /** Small things like torches and lanterns: painted straight onto the 3D shape. */
        SOLID,
        /** Uses most of each face, but not all of it, like stairs and walls: six faces with the unused pixels marked. */
        PARTIAL
    }

    private static final int N = PaintKeys.SIZE, P = PaintKeys.PIXELS, TOTAL = 6 * P;
    /** With more used pixels than this, separate faces are easier to paint than the 3D shape. */
    private static final int MANY_PIXELS = 900;
    /** How many different states can be next to each other in the 3D view. */
    private static final int MAX_PIECES = 4;
    /** On older servers, the bottom of doors and tall plants is painted together with the top. */
    private record Id(Identifier key, boolean separateHalves) {}
    private static final Map<Id, BlockShape> CACHE = new HashMap<>();

    public final Kind kind;
    /** What the block looks like, or null for cubes. Its texture is laid out like PaintKeys.toImage. */
    public final ShapeModel model;
    /** The pixels that show in any state of the block, in the order of the painting. */
    private final BitSet used;
    /** A face that is really used. */
    public final int mainFace;

    private BlockShape(Kind kind, ShapeModel model, BitSet used, int mainFace) {
        this.kind = kind;
        this.model = model;
        this.used = used;
        this.mainFace = mainFace;
    }

    /** Only for blocks with six faces. */
    public static synchronized BlockShape of(Identifier key) {
        Id id = new Id(key, ClientPaints.separateHalves());
        BlockShape shape = CACHE.get(id);
        if (shape == null) CACHE.put(id, shape = create(key));
        return shape;
    }

    /** Models can change when resources are loaded. */
    static synchronized void clearCache() {
        CACHE.clear();
        ModelShape.clearCache();
    }

    public boolean uses(int face, int x, int y) {
        int pixel = y * N + x;
        if (kind == Kind.CUBE) return true;
        if (kind != Kind.FLAT) return used.get(face * P + pixel);
        for (int f = 0; f < 6; f++) if (used.get(f * P + pixel)) return true;
        return false;
    }

    /** One side of a model, with the pixels of the painting that are on it. */
    private record Side(BakedQuad quad, int face, float[][] uv) {}

    private static BlockShape create(Identifier key) {
        Block block = PaintKeys.block(key);
        BitSet all = new BitSet(TOTAL);
        all.set(0, TOTAL);
        BlockShape cube = new BlockShape(Kind.CUBE, null, all, 1);
        List<Side> main = sides(key, displayState(key));
        ModelShape special = ModelShape.of(block);
        if (special != null && main.isEmpty()) {
            BitSet used = special.used();
            if (used.cardinality() == TOTAL) return cube;
            return new BlockShape(used.cardinality() > MANY_PIXELS ? Kind.PARTIAL : Kind.SOLID, ShapeModel.block(List.of(special.outside())), used, Direction.NORTH.ordinal());
        }
        if (main.isEmpty() || isCube(main)) return cube;

        BitSet mainPixels = pixels(main);
        Map<BitSet, List<Side>> looks = new LinkedHashMap<>();
        looks.put(mainPixels, main);
        for (BlockState state : states(key)) {
            List<Side> sides = sides(key, state);
            looks.putIfAbsent(pixels(sides), sides);
        }
        BitSet used = new BitSet(TOTAL);
        looks.keySet().forEach(used::or);
        if (isFlat(main)) return new BlockShape(Kind.FLAT, ShapeModel.block(List.of(faces(main))), used, main.getFirst().face);

        // find the fewest states that show everything there is to paint, for example a standing and a hanging lantern
        BitSet missing = (BitSet) used.clone();
        List<List<ShapeModel.Face>> pieces = new ArrayList<>();
        List<Side> first = null;
        while (!missing.isEmpty() && pieces.size() <= MAX_PIECES) {
            BitSet best = null;
            int most = 0;
            for (BitSet look : looks.keySet()) {
                BitSet shows = (BitSet) look.clone();
                shows.and(missing);
                if (shows.cardinality() <= most) continue;
                most = shows.cardinality();
                best = look;
            }
            missing.andNot(best);
            pieces.add(faces(looks.get(best)));
            if (first == null) first = looks.get(best);
        }
        List<ShapeModel.Face> whole = faces(main);
        if (special != null) {
            // bells hang in a normal model
            used.or(special.used());
            whole.addAll(special.outside());
            pieces.getFirst().addAll(special.outside());
        }
        if (used.cardinality() > MANY_PIXELS || pieces.size() > MAX_PIECES)
            return new BlockShape(Kind.PARTIAL, ShapeModel.block(List.of(whole)), used, largestFace(used));
        ShapeModel parts = pieces.size() == 1 && PaintKeys.otherHalf(key) != null ? parts(block, first) : null;
        return new BlockShape(Kind.SOLID, parts != null ? parts : ShapeModel.block(pieces), used, main.getFirst().face);
    }

    /** Tall plants can have parts with different textures, like the flower and the stem of a sunflower. @return null if there's only one */
    private static ShapeModel parts(Block block, List<Side> sides) {
        Map<TextureAtlasSprite, List<Side>> parts = new LinkedHashMap<>();
        for (Side s : sides) parts.computeIfAbsent(s.quad.materialInfo().sprite(), k -> new ArrayList<>()).add(s);
        if (parts.size() < 2) return null;
        List<String> names = new ArrayList<>();
        parts.forEach((sprite, of) -> names.add(partName(block, sprite, of)));
        return ShapeModel.blockParts(names, parts.values().stream().map(BlockShape::faces).toList());
    }

    /** From the name of its texture: "sunflower_front" is the "Front" of a sunflower. */
    private static String partName(Block block, TextureAtlasSprite sprite, List<Side> sides) {
        String path = sprite.contents().name().getPath();
        String name = path.substring(path.lastIndexOf('/') + 1).replace(PaintKeys.of(block).getPath() + "_", "");
        // the stem in the upper half of a plant is also called "top"
        if (name.equals("top") && sides.stream().noneMatch(s -> s.quad.direction() == Direction.UP)) name = "stem";
        if (name.endsWith("_top")) name = name.substring(0, name.length() - 4);
        return Character.toUpperCase(name.charAt(0)) + name.substring(1).replace('_', ' ');
    }

    /** The face with the most to paint, which for doors isn't the top. */
    private static int largestFace(BitSet used) {
        int best = Direction.UP.ordinal();
        for (int f = 0; f < 6; f++)
            if (used.get(f * P, (f + 1) * P).cardinality() > used.get(best * P, (best + 1) * P).cardinality()) best = f;
        return best;
    }

    /** All states that have this painting. */
    private static List<BlockState> states(Identifier key) {
        List<BlockState> all = PaintKeys.block(key).getStateDefinition().getPossibleStates();
        if (!PaintKeys.isTopKey(key) && (PaintKeys.topOf(key) == null || !ClientPaints.separateHalves())) return all;
        return all.stream().filter(state -> PaintKeys.of(state).equals(key)).toList();
    }

    /** The state that the painter shows: the default one, or a fully grown crop. */
    static BlockState displayState(Identifier key) {
        Block block = PaintKeys.block(key);
        if (block instanceof CropBlock crop) return crop.getStateForAge(crop.getMaxAge());
        BlockState state = defaultState(key);
        if (hasSides(state)) return state;
        for (BlockState other : states(key)) if (hasSides(other)) return other;
        return state;
    }

    static BlockState defaultState(Identifier key) {
        BlockState state = PaintKeys.block(key).defaultBlockState();
        return PaintKeys.isTopKey(key) ? state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER) : state;
    }

    private static boolean hasSides(BlockState state) {
        return PaintedBlockModel.of(state) != null && PaintedBlockModel.unpaintedParts(state).stream().anyMatch(part -> !PaintedBlockModel.allQuads(part).isEmpty());
    }

    private static List<Side> sides(Identifier key, BlockState state) {
        PaintedBlockModel model = PaintedBlockModel.of(state);
        if (model == null) return List.of();
        List<Side> out = new ArrayList<>();
        for (var part : PaintedBlockModel.unpaintedParts(state))
            for (BakedQuad q : PaintedBlockModel.allQuads(part)) {
                float[][] uv = Retexture.uv(q);
                for (float[] c : uv) for (int i = 0; i < 2; i++) c[i] = ShapeModel.snap(Math.clamp(c[i], 0f, 1f) * N);
                out.add(new Side(q, model.faceIndex(key, q), uv));
            }
        return out;
    }

    private static BitSet pixels(List<Side> sides) {
        BitSet out = new BitSet(TOTAL);
        for (Side s : sides) {
            float u1 = N, v1 = N, u2 = 0, v2 = 0;
            for (float[] c : s.uv) {
                u1 = Math.min(u1, c[0]);
                v1 = Math.min(v1, c[1]);
                u2 = Math.max(u2, c[0]);
                v2 = Math.max(v2, c[1]);
            }
            for (int y = (int) Math.floor(v1); y < Math.ceil(v2); y++)
                for (int x = (int) Math.floor(u1); x < Math.ceil(u2); x++) out.set(s.face * P + y * N + x);
        }
        return out;
    }

    /** Does the model fill all six sides of its block space? */
    private static boolean isCube(List<Side> sides) {
        List<Side> outside = new ArrayList<>();
        for (Side s : sides) {
            Direction d = s.quad.direction();
            float at = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            boolean onEdge = true;
            for (int i = 0; i < 4; i++) onEdge &= Math.abs(s.quad.position(i).get(d.getAxis().ordinal()) - at) < 0.001f;
            if (onEdge) outside.add(s);
        }
        return pixels(outside).cardinality() == TOTAL;
    }

    /** Is every side the back of another one, all with the same texture? */
    private static boolean isFlat(List<Side> sides) {
        Set<TextureAtlasSprite> textures = new HashSet<>();
        Map<Set<List<Integer>>, Integer> planes = new HashMap<>();
        for (Side s : sides) {
            textures.add(s.quad.materialInfo().sprite());
            Set<List<Integer>> corners = new HashSet<>();
            for (int i = 0; i < 4; i++) {
                Vector3fc p = s.quad.position(i);
                corners.add(List.of(Math.round(p.x() * 1000), Math.round(p.y() * 1000), Math.round(p.z() * 1000)));
            }
            planes.merge(corners, 1, Integer::sum);
        }
        return textures.size() == 1 && planes.values().stream().allMatch(n -> n > 1);
    }

    private static List<ShapeModel.Face> faces(List<Side> sides) {
        List<ShapeModel.Face> out = new ArrayList<>();
        for (Side s : sides) {
            float[][] corners = new float[4][], uv = new float[4][];
            for (int i = 0; i < 4; i++) {
                Vector3fc p = s.quad.position(i);
                corners[i] = new float[]{p.x() * 16 - 8, p.y() * 16 - 8, p.z() * 16 - 8};
                uv[i] = new float[]{s.uv[i][0] + PaintKeys.tileX(s.face), s.uv[i][1] + PaintKeys.tileY(s.face)};
            }
            ShapeModel.Face f = ShapeModel.quad(corners, uv);
            if (f != null) out.add(f);
        }
        return out;
    }

    /**
     * What the block looks like from the south, for the icon of blocks whose item is flat.
     * @return for each pixel of the icon which pixel of the painting it shows, or -1
     */
    int[] icon(int[] px) {
        int[] out = new int[P];
        Arrays.fill(out, -1);
        if (kind == Kind.CUBE || kind == Kind.FLAT) {
            int face = kind == Kind.FLAT ? mainFace : Direction.SOUTH.ordinal();
            for (int i = 0; i < P; i++) if (px[face * P + i] >>> 24 != 0) out[i] = face * P + i;
            return out;
        }
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                float nearest = Float.NEGATIVE_INFINITY;
                for (ShapeModel.Face f : model.faces) {
                    if (f.piece != 0 && !model.hasBlockParts() || f.out[2] < 0.3f) continue;
                    int[] uv = new int[2];
                    float depth = f.hit(x - 7.5f, 7.5f - y, uv);
                    if (Float.isNaN(depth) || depth <= nearest) continue;
                    int face = uv[1] / N * 3 + uv[0] / N, pixel = face * P + uv[1] % N * N + uv[0] % N;
                    if (px[pixel] >>> 24 == 0) continue;
                    nearest = depth;
                    out[y * N + x] = pixel;
                }
            }
        return out;
    }
}
