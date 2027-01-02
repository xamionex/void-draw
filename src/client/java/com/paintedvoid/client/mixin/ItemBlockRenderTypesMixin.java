package com.paintedvoid.client.mixin;

//? if <26.1 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.spongepowered.asm.mixin.injection.At;
*///?} else
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** Falling blocks and the ones that pistons push. From 26.1 on, the sides of a block say how they're drawn (see BakedQuads). */
//? if >=26.1 {
@Mixin(Minecraft.class)
//?} else
/*@Mixin(ItemBlockRenderTypes.class)*/
public class ItemBlockRenderTypesMixin {
    //? if >=1.21.11 <26.1 {
    /*/^* Painted ones can have see-through pixels. ^/
    @ModifyReturnValue(method = "getMovingBlockRenderType", at = @At("RETURN"))
    private static RenderType paintedvoid$clearPixels(RenderType type) { return type == RenderTypes.solidMovingBlock() ? RenderTypes.cutoutMovingBlock() : type; }
    *///?} else if <1.21.11 {
    /*/^* Painted ones can have see-through pixels, and nothing shows in the "solid" layer (see SkyBlocks). ^/
    @ModifyReturnValue(method = "getMovingBlockRenderType", at = @At("RETURN"))
    private static RenderType paintedvoid$clearPixels(RenderType type) { return type == RenderType.solid() ? RenderType.cutoutMipped() : type; }
    *///?}
}
