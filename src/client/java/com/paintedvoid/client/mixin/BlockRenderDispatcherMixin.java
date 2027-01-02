package com.paintedvoid.client.mixin;

//? if <26.1 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.paintedvoid.client.compat.PaintedBlockModel;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
//? if >=1.21.5 {
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
//?} else
/^import net.minecraft.client.resources.model.BakedModel;^/
import org.spongepowered.asm.mixin.injection.At;
*///?} else
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** Cracks show on clear blocks too, so you can see what you're breaking. From 26.1 on, LevelRendererMixin does that. */
//? if >=26.1 {
@Mixin(Minecraft.class)
//?} else
/*@Mixin(BlockRenderDispatcher.class)*/
public class BlockRenderDispatcherMixin {
    //? if >=1.21.5 <26.1 {
    /*@ModifyExpressionValue(method = "renderBreakingTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockModelShaper;getBlockModel(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;"))
    private BlockStateModel paintedvoid$crackNormalShape(BlockStateModel model) { return model instanceof PaintedBlockModel m ? m.wrapped() : model; }
    *///?} else if <1.21.5 {
    /*@ModifyExpressionValue(method = "renderBreakingTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockModelShaper;getBlockModel(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/resources/model/BakedModel;"))
    private BakedModel paintedvoid$crackNormalShape(BakedModel model) { return model instanceof PaintedBlockModel m ? m.wrapped() : model; }
    *///?}
}
