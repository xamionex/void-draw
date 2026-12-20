package com.paintedvoid.client.mixin;

import com.paintedvoid.client.ShapeTextures;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BedBlockEntityRenderer;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Function;

/** Painted beds (placed and held) use their 3D painting instead of the vanilla bed texture. */
@Mixin(BedBlockEntityRenderer.class)
public class BedBlockEntityRendererMixin {
    @Redirect(method = "renderPart", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/util/SpriteIdentifier;getVertexConsumer(Lnet/minecraft/client/render/VertexConsumerProvider;Ljava/util/function/Function;)Lnet/minecraft/client/render/VertexConsumer;"))
    private VertexConsumer paintedvoid$paintedBed(SpriteIdentifier sprite, VertexConsumerProvider consumers,
                                                  Function<Identifier, RenderLayer> layer) {
        // sprite is e.g. minecraft:entity/bed/white -> key minecraft:white_bed
        Identifier tex = sprite.getTextureId();
        String path = tex.getPath();
        if (path.startsWith("entity/bed/")) {
            Identifier painted = ShapeTextures.full(Identifier.of(tex.getNamespace(), path.substring("entity/bed/".length()) + "_bed"));
            if (painted != null) return consumers.getBuffer(RenderLayer.getEntityCutout(painted));
        }
        return sprite.getVertexConsumer(consumers, layer);
    }
}
