package com.paintedvoid.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.PaintedVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerGameMode.class)
public class ServerPlayerGameModeMixin {
    @Shadow @Final protected ServerPlayer player;
    @Shadow protected ServerLevel level;

    /**
     * In creative mode, breaking the foot of a bed or the top of a door removes its other half first.
     * That takes this half along, so there's nothing left to remove here, and no event for a broken block.
     */
    @ModifyExpressionValue(method = "destroyBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean paintedvoid$alreadyGone(boolean removed, BlockPos pos, @Local(name = "state") BlockState state) {
        if (!removed && !level.getBlockState(pos).is(state.getBlock())) PaintedVoid.onBlockBroken(player, state);
        return removed;
    }
}
