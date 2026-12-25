package com.paintedvoid.client.mixin.bbe;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Keeps the chests, bells etc. of Better Block Entities out of the "solid" layer, where nothing shows (see SkyBlocks). */
@Pseudo
@Mixin(targets = "betterblockentities.client.chunk.pipeline.BBEEmitter")
public class BBEEmitterMixin {
    @ModifyVariable(method = "setRenderType", at = @At("HEAD"), argsOnly = true, require = 0)
    private ChunkSectionLayer paintedvoid$keepVisible(ChunkSectionLayer layer) {
        return layer == ChunkSectionLayer.SOLID ? ChunkSectionLayer.CUTOUT : layer;
    }
}
