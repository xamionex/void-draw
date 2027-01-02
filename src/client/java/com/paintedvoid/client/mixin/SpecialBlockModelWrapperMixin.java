package com.paintedvoid.client.mixin;

//? if >=1.21.4 <26.1
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;*/
//? if >=1.21.4 {
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelShape;
import com.paintedvoid.client.compat.PaintedModel;
//?} else
/*import net.minecraft.client.Minecraft;*/
//? if >=1.21.4 <26.1
/*import net.minecraft.client.renderer.SpecialBlockModelRenderer;*/
//? if >=26.1
import net.minecraft.client.renderer.block.model.SpecialBlockModelWrapper;
//? if >=1.21.4
import net.minecraft.client.renderer.special.SpecialModelRenderer;
//? if >=1.21.4 <26.1
/*import net.minecraft.world.level.block.Block;*/
//? if >=26.1
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.4
import org.spongepowered.asm.mixin.injection.At;
//? if >=26.1
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Chests in minecarts and other blocks that entities show. Before 1.21.4, SpecialModelWrapperMixin does that. */
//? if >=26.1 {
@Mixin(SpecialBlockModelWrapper.class)
//?} else if >=1.21.4 {
/*@Mixin(SpecialBlockModelRenderer.class)
*///?} else
/*@Mixin(Minecraft.class)*/
public class SpecialBlockModelWrapperMixin {
    //? if >=26.1 {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockModelRenderState;setupSpecialModel(Lnet/minecraft/client/renderer/special/SpecialModelRenderer;Lorg/joml/Matrix4fc;)V"))
    private SpecialModelRenderer<?> paintedvoid$paint(SpecialModelRenderer<?> renderer, @Local(argsOnly = true) BlockState state) {
        return ModelShape.isSpecial(state.getBlock()) ? new PaintedModel<>(state.getBlock(), renderer, Look.Kind.BLOCK) : renderer;
    }
    //?} else if >=1.21.4 {
    /*@ModifyExpressionValue(method = "renderByBlock", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object paintedvoid$paint(Object renderer, @Local(argsOnly = true) Block block) {
        return renderer != null && ModelShape.isSpecial(block) ? new PaintedModel<>(block, (SpecialModelRenderer<?>) renderer, Look.Kind.BLOCK) : renderer;
    }
    *///?}
}
