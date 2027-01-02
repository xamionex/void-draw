package com.paintedvoid.client.mixin.bbe;

//? if >=1.21.6 <1.21.11 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.ModelPaint;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.level.block.state.BlockState;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
//? if >=1.21.6 <1.21.11 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** Better Block Entities for 1.21.6 to 1.21.10 puts its own code into Sodium for chests, signs and so on. This skips that code for the painted ones and keeps the others visible, and has to come after it. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", priority = 1500)
public class BBEOldBlockRendererMixin {
    //? if >=1.21.6 <1.21.11 {
    /*/^* Without this, their code leaves the block to Sodium. ^/
    @Inject(method = "setupContext", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void paintedvoid$leaveModels(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) BlockState state) {
        if (ModelPaint.isOurs(state.getBlock())) cir.setReturnValue(null);
    }

    /^* Nothing shows in the "solid" layer (see SkyBlocks). ^/
    @ModifyExpressionValue(method = "setupContext", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/renderer/ItemBlockRenderTypes;getChunkRenderType(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;"),
            remap = false, require = 0, expect = 0)
    private ChunkSectionLayer paintedvoid$keepVisible(ChunkSectionLayer layer) { return layer == ChunkSectionLayer.SOLID ? ChunkSectionLayer.CUTOUT_MIPPED : layer; }
    *///?}
}
