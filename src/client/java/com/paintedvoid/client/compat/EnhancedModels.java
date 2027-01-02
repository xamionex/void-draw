package com.paintedvoid.client.compat;

//? if <1.21.5 {
/*import com.paintedvoid.client.ModelPaint;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
*///?}

/** Before 1.21.5, there's Enhanced Block Entities, which turns chests, bells and so on into normal block models. The game has to draw the painted ones, see ModelPaint. */
public final class EnhancedModels {
    private EnhancedModels() {}

    //? if <1.21.5 {
    /*/^* The blocks that the mod draws itself. ^/
    public static final class Blocks extends HashSet<Block> {
        @Override
        public boolean contains(Object block) { return super.contains(block) && !ModelPaint.isOurs((Block) block); }
    }

    /^* @return the model without what the game draws separately, like the body of a bell ^/
    static BakedModel withoutSpecial(BakedModel model, BlockState state) {
        Map<Direction, List<BakedQuad>> outside = new EnumMap<>(Direction.class);
        boolean changed = false;
        for (Direction d : Direction.values()) {
            outside.put(d, withoutSpecial(model, state, d));
            changed |= outside.get(d).size() < sides(model, state, d).size();
        }
        List<BakedQuad> general = withoutSpecial(model, state, null);
        if (!changed && general.size() == sides(model, state, null).size()) return model;
        return new SimpleBakedModel(general, outside, model.useAmbientOcclusion(), model.usesBlockLight(), model.isGui3d(), model.getParticleIcon(), ItemTransforms.NO_TRANSFORMS
                //? if <1.21.2
                /^, model.getOverrides()^/
        );
    }

    /^* These textures are only for models that aren't block models. ^/
    private static List<BakedQuad> withoutSpecial(BakedModel model, BlockState state, @Nullable Direction side) {
        return sides(model, state, side).stream().filter(q -> !BakedQuads.sprite(q).contents().name().getPath().startsWith("entity/")).toList();
    }

    private static List<BakedQuad> sides(BakedModel model, BlockState state, @Nullable Direction side) { return model.getQuads(state, side, RandomSource.create(42L)); }
    *///?}
}
