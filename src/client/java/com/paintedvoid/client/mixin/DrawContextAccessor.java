package com.paintedvoid.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the painter draw free-form quads (the 3D block preview). */
@Mixin(DrawContext.class)
public interface DrawContextAccessor {
    @Accessor("vertexConsumers")
    VertexConsumerProvider.Immediate paintedvoid$getVertexConsumers();
}
