package com.paintedvoid.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.Defines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderPipeline.class)
public interface RenderPipelineAccessor {
    @Accessor("writeColor") @Mutable void paintedvoid$setWriteColor(boolean v);
    @Accessor("writeAlpha") @Mutable void paintedvoid$setWriteAlpha(boolean v);
    @Accessor("shaderDefines") @Mutable void paintedvoid$setShaderDefines(Defines v);
}
