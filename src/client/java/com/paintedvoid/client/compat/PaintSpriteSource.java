package com.paintedvoid.client.compat;

import com.mojang.serialization.MapCodec;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.PaintSheet;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
//? if <1.21.5
/*import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;*/
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/** Makes room for the paintings in the block atlas. Used by assets/minecraft/atlases/blocks.json. */
public record PaintSpriteSource() implements SpriteSource {
    public static final MapCodec<PaintSpriteSource> CODEC = MapCodec.unit(new PaintSpriteSource());
    //? if <1.21.5
    /*public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);*/

    @Override
    public void run(ResourceManager rm, Output output) {
        output.add(PaintSheet.ID, opener -> PaintSheet.blankSheet());
        for (Identifier key : PaintKeys.blockAndItemKeys()) {
            if (!PaintKeys.isLiquid(key)) continue;
            Identifier sprite = PaintSheet.liquidSprite(key);
            output.add(sprite, opener -> PaintSheet.blankTile(sprite));
        }
        //? if <26.2
        /*SignModels.addSprites(rm, output);*/
    }

    //? if >=1.21.5 {
    @Override
    public MapCodec<PaintSpriteSource> codec() { return CODEC; }
    //?} else {
    /*@Override
    public SpriteSourceType type() { return TYPE; }
    *///?}
}
