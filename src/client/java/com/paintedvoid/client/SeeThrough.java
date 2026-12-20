package com.paintedvoid.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Blocks that are normally see-through in places: leaves, vines, grass, flowers, glass, ice...
 * When painted, the pixels you leave clear stay see-through, so you can see the blocks behind.
 * (On a normal solid block, like stone or a log, clear pixels show the sky instead.)
 */
public final class SeeThrough {
    private SeeThrough() {}

    /** While set, RenderLayersMixin hands back Minecraft's own layer for a block. */
    public static final ThreadLocal<Boolean> VANILLA = ThreadLocal.withInitial(() -> false);
    private static final Map<Block, Boolean> CACHE = new ConcurrentHashMap<>();

    public static boolean is(BlockState state) {
        return CACHE.computeIfAbsent(state.getBlock(), b -> {
            if (b instanceof LeavesBlock) return true; // solid with "fast" graphics, but still leaves
            VANILLA.set(true);
            try {
                return RenderLayers.getBlockLayer(state) != RenderLayer.getSolid();
            } finally {
                VANILLA.set(false);
            }
        });
    }
}
