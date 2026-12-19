package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.jetbrains.annotations.Nullable;

/** Painted water/lava use the painting for the still, flowing and overlay textures. */
public final class PaintedFluidHandler implements FluidRenderHandler {
    private final Identifier key;
    private final Sprite[] sprites = new Sprite[3];

    public PaintedFluidHandler(Identifier key) {
        this.key = key;
    }

    @Override
    public Sprite[] getFluidSprites(@Nullable BlockRenderView view, @Nullable BlockPos pos, FluidState state) {
        return sprites;
    }

    @Override
    public void reloadTextures(SpriteAtlasTexture atlas) {
        Sprite s = atlas.getSprite(PaintKeys.spriteId(key));
        sprites[0] = s;
        sprites[1] = s;
        sprites[2] = s;
    }
}
