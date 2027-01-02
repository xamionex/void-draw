package com.paintedvoid.client;

import com.paintedvoid.client.compat.BlockModels;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Blocks that are normally see-through in places: leaves, vines, plants, glass, ice...
 * When painted, the pixels you leave clear stay see-through, so you can see the blocks behind.
 * (On a normal solid block, like stone or a log, clear pixels show the sky instead.)
 */
public final class SeeThrough {
    /** Depends on the textures in use, so there's a new one of these whenever resources are loaded. */
    private final Map<Block, Boolean> cache = new ConcurrentHashMap<>();

    public boolean is(Block block) {
        return cache.computeIfAbsent(block, b -> {
            if (b instanceof LeavesBlock) return true;
            // grass blocks have a see-through texture on their sides, but there's always dirt behind it
            if (BlockModels.isSolid(b.defaultBlockState())) return false;
            for (BlockState s : b.getStateDefinition().getPossibleStates()) if (BlockModels.hasClearPixels(s)) return true;
            return false;
        });
    }
}
