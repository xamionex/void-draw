package com.paintedvoid.client.compat;

//? if <1.21.4
/*import net.fabricmc.fabric.api.renderer.v1.RendererAccess;*/
//? if <1.21.6 {
/*import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.MaterialFinder;
import net.minecraft.client.renderer.RenderType;
*///?}
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
//? if <26.1
/*import net.minecraft.client.renderer.ItemBlockRenderTypes;*/
//? if >=1.21.6
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.level.block.state.BlockState;

/** Nothing shows in the "solid" layer of chunks (see SkyBlocks), so it's only for what blocks the view like a clear block does. */
final class ChunkLayers {
    private ChunkLayers() {}

    /** Puts the side of a block in the "solid" layer, keeping the shading, but not the colors of the biome. */
    static boolean makeSolid(MutableQuadView q) {
        //? if >=1.21.6 {
        set(q, ChunkSectionLayer.SOLID);
        //?} else
        /*set(q, BlendMode.SOLID);*/
        //? if >=1.21.4 {
        q.tintIndex(-1);
        //?} else
        /*q.colorIndex(-1);*/
        return true;
    }

    //? if >=26.1 {
    /** Blocks with their normal look have to stay out of the "solid" layer. */
    static boolean keepVisible(MutableQuadView q, BlockState state) {
        if (q.chunkLayer() == ChunkSectionLayer.SOLID) set(q, ChunkSectionLayer.CUTOUT);
        return true;
    }

    private static void set(MutableQuadView q, ChunkSectionLayer layer) { q.chunkLayer(layer); }
    //?} else if >=1.21.6 {
    /*/^* Blocks with their normal look have to stay out of the "solid" layer. ^/
    static boolean keepVisible(MutableQuadView q, BlockState state) {
        if ((q.renderLayer() == null ? ItemBlockRenderTypes.getChunkRenderType(state) : q.renderLayer()) == ChunkSectionLayer.SOLID) set(q, CUTOUT);
        return true;
    }

    /^* Painted sides don't know their layer. ^/
    static boolean makePainted(MutableQuadView q, BlockState state) {
        set(q, ItemBlockRenderTypes.getChunkRenderType(state) == ChunkSectionLayer.TRANSLUCENT ? ChunkSectionLayer.TRANSLUCENT : CUTOUT);
        return true;
    }

    private static final ChunkSectionLayer CUTOUT = ChunkSectionLayer./^? if >=1.21.11 {^/CUTOUT/^?} else {^//^¹CUTOUT_MIPPED¹^//^?}^/;

    private static void set(MutableQuadView q, ChunkSectionLayer layer) { q.renderLayer(layer); }
    *///?} else {
    /*/^* Blocks with their normal look have to stay out of the "solid" layer. ^/
    static boolean keepVisible(MutableQuadView q, BlockState state) {
        BlendMode own = q.material().blendMode();
        if (own == BlendMode.SOLID || own == BlendMode.DEFAULT && ItemBlockRenderTypes.getChunkRenderType(state) == RenderType.solid()) set(q, BlendMode.CUTOUT_MIPPED);
        return true;
    }

    /^* Painted sides don't know their layer. ^/
    static boolean makePainted(MutableQuadView q, BlockState state) {
        set(q, ItemBlockRenderTypes.getChunkRenderType(state) == RenderType.translucent() ? BlendMode.TRANSLUCENT : BlendMode.CUTOUT_MIPPED);
        return true;
    }

    /^* Chunks are built in several threads. ^/
    private static final ThreadLocal<MaterialFinder> MATERIALS = ThreadLocal.withInitial(() -> renderer().materialFinder());

    private static Renderer renderer() {
        //? if >=1.21.4 {
        return Renderer.get();
        //?} else
        /^¹return RendererAccess.INSTANCE.getRenderer();¹^/
    }

    private static void set(MutableQuadView q, BlendMode layer) { q.material(MATERIALS.get().clear().copyFrom(q.material()).blendMode(layer).find()); }
    *///?}
}
