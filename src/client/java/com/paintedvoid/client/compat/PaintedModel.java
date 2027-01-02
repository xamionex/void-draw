package com.paintedvoid.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.Look;
import com.paintedvoid.client.ModelPaint;
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=1.21.4
import net.minecraft.client.renderer.special.SpecialModelRenderer;
//? if <26.1
/*import net.minecraft.world.item.ItemDisplayContext;*/
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
//? if >=1.21.6 <1.21.11
/*import org.joml.Vector3f;*/
//? if >=1.21.11
import org.joml.Vector3fc;

//? if >=1.21.6 <1.21.11
/*import java.util.Set;*/
//? if >=1.21.11
import java.util.function.Consumer;

/** For items of chests, heads and so on, and for such blocks that aren't in the world, like the chest in a minecart. See ModelPaint. Before 1.21.4, SpecialModelWrapperMixin does that. */
//? if <1.21.4 {
/*final class PaintedModel {}
*///?} else {
public record PaintedModel<T>(Block block, SpecialModelRenderer<T> original, Look.Kind kind) implements SpecialModelRenderer<T> {
    //? if >=1.21.4 <1.21.9 {
    /*@Override
    public void render(T argument, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean glint) {
        ModelPaint.draw(block, new Drawing(buffers), kind, () -> original.render(argument, context, pose, Drawing.watched(buffers), light, overlay, glint));
    }
    *///?} else if >=26.1 {
    @Override
    public void submit(T argument, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean glint, int outline) {
        ModelPaint.draw(block, new Drawing(collector), kind, () -> original.submit(argument, pose, collector, light, overlay, glint, outline));
    }
    //?} else {
    /*@Override
    public void submit(T argument, ItemDisplayContext context, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean glint, int outline) {
        ModelPaint.draw(block, new Drawing(collector), kind, () -> original.submit(argument, context, pose, collector, light, overlay, glint, outline));
    }
    *///?}

    //? if >=1.21.11 {
    @Override
    public void getExtents(Consumer<Vector3fc> output) { original.getExtents(output); }
    //?} else if >=1.21.6 {
    /*@Override
    public void getExtents(Set<Vector3f> output) { original.getExtents(output); }
    *///?}

    @Override
    public T extractArgument(ItemStack stack) { return original.extractArgument(stack); }
}
//?}
