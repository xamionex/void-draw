package com.paintedvoid.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.ModelShape;
import net.minecraft.client.renderer.block.model.SpecialBlockModelWrapper;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Chests in minecarts and other blocks that entities show. */
@Mixin(SpecialBlockModelWrapper.class)
public class SpecialBlockModelWrapperMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockModelRenderState;setupSpecialModel(Lnet/minecraft/client/renderer/special/SpecialModelRenderer;Lorg/joml/Matrix4fc;)V"))
    private SpecialModelRenderer<?> paintedvoid$paint(SpecialModelRenderer<?> renderer, @Local(argsOnly = true) BlockState state) {
        return ModelShape.isSpecial(state.getBlock()) ? new ModelPaint.Painted<>(state.getBlock(), renderer, Look.Kind.BLOCK) : renderer;
    }
}
