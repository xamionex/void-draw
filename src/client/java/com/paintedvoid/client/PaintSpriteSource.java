package com.paintedvoid.client;

import com.mojang.serialization.MapCodec;
import com.paintedvoid.PaintKeys;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/** Makes room for the paintings in the block atlas. Used by assets/minecraft/atlases/blocks.json. */
public record PaintSpriteSource() implements SpriteSource {
    public static final MapCodec<PaintSpriteSource> CODEC = MapCodec.unit(new PaintSpriteSource());

    @Override
    public void run(ResourceManager rm, Output output) {
        output.add(PaintSheet.ID, opener -> PaintSheet.blankSheet());
        for (Identifier key : PaintKeys.blockAndItemKeys()) {
            if (!PaintKeys.isLiquid(key)) continue;
            Identifier sprite = PaintSheet.liquidSprite(key);
            output.add(sprite, opener -> PaintSheet.blankTile(sprite));
        }
    }

    @Override
    public MapCodec<PaintSpriteSource> codec() {
        return CODEC;
    }
}
