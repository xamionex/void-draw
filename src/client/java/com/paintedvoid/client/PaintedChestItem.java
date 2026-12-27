package com.paintedvoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/** Draws the item of a chest with its painting, or not at all if there is none. */
public record PaintedChestItem(Block block) implements NoDataSpecialModelRenderer {
    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean glint, int outline) {
        Identifier paint = ShapeTextures.chest(PaintKeys.of(block), ChestType.SINGLE);
        if (paint != null) collector.submitModel(ChestShape.itemModel(), 0f, pose, RenderTypes.entityCutoutCull(paint), light, overlay, outline);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) { ChestShape.itemModel().root().getExtentsForGui(new PoseStack(), output); }
}
