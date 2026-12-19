package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintFlag;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.chunk.SectionBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Invisible blocks shouldn't make the game skip rendering whole chunk sections behind them. */
@Mixin(SectionBuilder.class)
public class SectionBuilderMixin {
    @Redirect(method = "build", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/BlockState;isOpaqueFullCube()Z"))
    private boolean paintedvoid$occludes(BlockState state) {
        return state.isOpaqueFullCube() && PaintFlag.painted(state.getBlock());
    }
}
