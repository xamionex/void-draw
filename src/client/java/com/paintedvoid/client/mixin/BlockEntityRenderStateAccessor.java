package com.paintedvoid.client.mixin;

//? if >=1.21.9 {
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.state.BlockState;
//?} else
/*import net.minecraft.client.Minecraft;*/
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.9
import org.spongepowered.asm.mixin.gen.Accessor;

/** Before 1.21.9 the block itself is still there. */
//? if >=1.21.9 {
@Mixin(BlockEntityRenderState.class)
//?} else
/*@Mixin(Minecraft.class)*/
public interface BlockEntityRenderStateAccessor {
    //? if >=1.21.9 {
    @Accessor("blockState")
    BlockState paintedvoid$getBlockState();
    //?}
}
