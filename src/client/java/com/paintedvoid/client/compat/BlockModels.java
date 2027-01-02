package com.paintedvoid.client.compat;

import com.paintedvoid.client.BlockPainting;
import net.minecraft.client.Minecraft;
//? if <26.1
/*import net.minecraft.client.renderer.ItemBlockRenderTypes;*/
//? if <1.21.6
/*import net.minecraft.client.renderer.RenderType;*/
//? if >=1.21.5 {
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
//?} else
/*import net.minecraft.client.resources.model.BakedModel;*/
//? if >=1.21.6
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
//? if <1.21.2
/*import net.minecraft.core.BlockPos;*/
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
//? if <1.21.2
/*import net.minecraft.world.level.EmptyBlockGetter;*/
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The models that blocks have in this game. */
public final class BlockModels {
    private BlockModels() {}

    //? if >=1.21.5 {
    private static BlockStateModel get(BlockState state) {
    //?} else
    /*private static BakedModel get(BlockState state) {*/
        //? if >=26.1 {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        //?} else {
        /*return Minecraft.getInstance().getModelManager().getBlockModelShaper().getBlockModel(state);
        *///?}
    }

    /** How a state can be painted, or null if another mod replaced its model. */
    public static @Nullable BlockPainting painting(BlockState state) { return get(state) instanceof PaintedBlockModel m ? m.painting() : null; }

    /** The normal model of a state. */
    public static List<BlockPart> unpaintedParts(BlockState state) {
        var model = get(state);
        if (model instanceof PaintedBlockModel m) model = m.wrapped();
        List<BlockPart> out = new ArrayList<>();
        //? if >=1.21.5 {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), parts);
        for (BlockStateModelPart part : parts) {
            List<BakedQuad> outside = new ArrayList<>();
            for (Direction d : Direction.values()) outside.addAll(part.getQuads(d));
            //? if >=26.1 {
            out.add(new BlockPart(part.getQuads(null), outside, part.particleMaterial().sprite()));
            //?} else {
            /*out.add(new BlockPart(part.getQuads(null), outside, part.particleIcon()));
            *///?}
        }
        //?} else {
        /*List<BakedQuad> outside = new ArrayList<>();
        for (Direction d : Direction.values()) outside.addAll(model.getQuads(state, d, RandomSource.create(42L)));
        out.add(new BlockPart(model.getQuads(state, null, RandomSource.create(42L)), outside, model.getParticleIcon()));
        *///?}
        //? if <1.21.11
        /*out.replaceAll(part -> new BlockPart(part.general().stream().filter(BakedQuads::hasArea).toList(), part.outside(), part.particle()));*/
        return out;
    }

    /** The state that stands for all others. Signs turn their front to the other side before 26.1. */
    public static BlockState defaultState(Block block) {
        BlockState state = block.defaultBlockState();
        return block instanceof SignBlock && state.hasProperty(BlockStateProperties.ROTATION_16) ? state.setValue(BlockStateProperties.ROTATION_16, 8) : state;
    }

    /** The color that the game adds to a side, where the biome doesn't matter. */
    public static int color(BlockState state, int tintIndex) {
        var colors = Minecraft.getInstance().getBlockColors();
        //? if >=26.1 {
        var source = colors.getTintSource(state, tintIndex);
        return source == null ? -1 : 0xFF000000 | source.color(state);
        //?} else {
        /*return 0xFF000000 | colors.getColor(state, null, null, tintIndex);
        *///?}
    }

    public static boolean isSolid(BlockState state) {
        //? if >=1.21.2 {
        return state.isSolidRender();
        //?} else
        /*return state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);*/
    }

    /** Is any part of this state normally see-through? */
    public static boolean hasClearPixels(BlockState state) {
        //? if <26.2
        /*if (SignModels.isDrawnByGame(state.getBlock())) return SignModels.hasClearPixels(state.getBlock());*/
        //? if >=26.1 {
        for (BlockPart part : unpaintedParts(state)) for (BakedQuad q : part.quads()) if (q.materialInfo().layer() != ChunkSectionLayer.SOLID) return true;
        return false;
        //?} elif >=1.21.6 {
        /*return ItemBlockRenderTypes.getChunkRenderType(state) != ChunkSectionLayer.SOLID;
        *///?} else {
        /*return ItemBlockRenderTypes.getChunkRenderType(state) != RenderType.solid();
        *///?}
    }
}
