package com.paintedvoid.client.compat;

//? if <26.1 {
/*import com.paintedvoid.client.PaintFlag;
import com.paintedvoid.client.PaintedItems;
//? if >=1.21.11
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.item.Item;
*///?}

/** Before 26.1, all sides of an item are drawn in the same way, so they can't say it themselves (see BakedQuads). */
public final class ItemLooks {
    private ItemLooks() {}

    //? if <26.1 {
    /*/^* @param normal how the game would draw it ^/
    public static RenderType type(Item item, RenderType normal) {
        //? if >=1.21.11 {
        boolean fromItems = normal == Sheets.translucentItemSheet();
        if (PaintFlag.painted(item)) return fromItems ? Sheets.translucentBlockItemSheet() : normal; // paintings are in the atlas of blocks
        return PaintedItems.isUnpainted(item) ? LookTypes.item(fromItems ? TextureAtlas.LOCATION_ITEMS : TextureAtlas.LOCATION_BLOCKS) : normal;
        //?} else {
        /^return !PaintFlag.painted(item) && PaintedItems.isUnpainted(item) ? LookTypes.item(TextureAtlas.LOCATION_BLOCKS) : normal;
        ^///?}
    }
    *///?}
}
