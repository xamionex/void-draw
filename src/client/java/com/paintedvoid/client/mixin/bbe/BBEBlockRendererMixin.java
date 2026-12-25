package com.paintedvoid.client.mixin.bbe;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.paintedvoid.client.PaintFlag;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Better Block Entities makes chests, bells etc. part of the chunks. They're still hidden until painted (see BlockEntityRenderDispatcherMixin). */
@Pseudo
@Mixin(targets = "betterblockentities.client.chunk.pipeline.BBEBlockRenderer")
public class BBEBlockRendererMixin {
    @WrapOperation(method = "emitBlockModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;hasBlockEntity()Z"), require = 0)
    private boolean paintedvoid$hide(BlockState state, Operation<Boolean> original) {
        return original.call(state) && PaintFlag.painted(state.getBlock());
    }
}
