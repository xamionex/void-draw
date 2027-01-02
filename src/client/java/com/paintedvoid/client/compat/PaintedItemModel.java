package com.paintedvoid.client.compat;

//? if <1.21.5 {
/*import com.paintedvoid.client.PaintedItems;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
*///?}

/** Before 1.21.5, items are drawn with a whole model instead of just its sides. */
public final class PaintedItemModel /*? if <1.21.5 {*//*implements BakedModel*//*?}*/ {
    //? if >=1.21.5 {
    private PaintedItemModel() {}
    //?} else {
    /*private final BakedModel normal;
    private final List<BakedQuad> quads;

    private PaintedItemModel(BakedModel normal, List<BakedQuad> quads) {
        this.normal = normal;
        this.quads = quads;
    }

    /^* What to draw for this item, see PaintedItems. ^/
    public static BakedModel of(Item item, BakedModel normal) { return PaintedItems.quadsFor(item, normal, PaintedItemModel::sides, quads -> new PaintedItemModel(normal, quads)); }

    private static List<BakedQuad> sides(BakedModel model) {
        List<BakedQuad> out = new ArrayList<>();
        for (Direction side : Direction.values()) out.addAll(model.getQuads(null, side, RandomSource.create(42L)));
        out.addAll(model.getQuads(null, null, RandomSource.create(42L)));
        return out;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) { return side == null ? quads : List.of(); }

    @Override
    public boolean useAmbientOcclusion() { return normal.useAmbientOcclusion(); }

    @Override
    public boolean isGui3d() { return normal.isGui3d(); }

    @Override
    public boolean usesBlockLight() { return normal.usesBlockLight(); }

    @Override
    public TextureAtlasSprite getParticleIcon() { return normal.getParticleIcon(); }

    @Override
    public ItemTransforms getTransforms() { return normal.getTransforms(); }

    //? if <1.21.4 {
    /^@Override
    public boolean isCustomRenderer() { return normal.isCustomRenderer(); }
    ^///?}
    //? if <1.21.2 {
    /^@Override
    public net.minecraft.client.renderer.block.model.ItemOverrides getOverrides() { return normal.getOverrides(); }
    ^///?}
    *///?}
}
