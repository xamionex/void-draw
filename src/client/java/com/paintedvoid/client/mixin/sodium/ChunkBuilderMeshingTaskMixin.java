package com.paintedvoid.client.mixin.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.paintedvoid.client.PaintFlag;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Does for Sodium what FluidRendererMixin does for Minecraft itself. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask"/*? if <1.21.2 {*//*, "me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask"*//*?}*/})
public class ChunkBuilderMeshingTaskMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;isEmpty()Z"))
    private boolean paintedvoid$hideFluid(FluidState state, Operation<Boolean> original) {
        return original.call(state) || !PaintFlag.visible(state.createLegacyBlock().getBlock());
    }
}
