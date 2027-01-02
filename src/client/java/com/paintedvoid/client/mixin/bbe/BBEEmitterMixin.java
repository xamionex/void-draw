package com.paintedvoid.client.mixin.bbe;

//? if <1.21.6
/*import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;*/
//? if >=1.21.6
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Keeps the chests, bells etc. of Better Block Entities out of the "solid" layer, where nothing shows (see SkyBlocks). For 1.21.6 to 1.21.10, BBEOldBlockRendererMixin does that. */
@Pseudo
//? if >=1.21.6 {
@Mixin(targets = "betterblockentities.client.chunk.pipeline.BBEEmitter")
//?} else
/*@Mixin(targets = "betterblockentities.client.chunk.util.ModelResourceUtil")*/
public class BBEEmitterMixin {
    //? if >=1.21.6 {
    @ModifyVariable(method = "setRenderType", at = @At("HEAD"), argsOnly = true, require = 0)
    private ChunkSectionLayer paintedvoid$keepVisible(ChunkSectionLayer layer) {
        return layer == ChunkSectionLayer.SOLID ? ChunkSectionLayer.CUTOUT : layer;
    }
    //?} else {
    /*@ModifyVariable(method = "toMaterial", at = @At("HEAD"), argsOnly = true, require = 0)
    private static BlendMode paintedvoid$keepVisible(BlendMode layer) {
        return layer == BlendMode.SOLID || layer == BlendMode.DEFAULT ? BlendMode.CUTOUT_MIPPED : layer;
    }
    *///?}
}
