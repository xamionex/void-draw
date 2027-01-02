package com.paintedvoid.client.mixin;

//? if <1.21.2 {
/*import com.paintedvoid.client.style.Styles;
import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
//? if <1.21.2
/*import net.minecraft.resources.Identifier;*/
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21.2 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** Tooltips only have textures from 1.21.2 on. Before that their box is drawn line by line, so this makes it look like there was one. */
@Mixin(TooltipRenderUtil.class)
public abstract class StyleTooltipMixin {
    //? if <1.21.2 {
    /*@Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void paintedvoid$styled(GuiGraphicsExtractor ctx, int x, int y, int width, int height, int z, CallbackInfo ci) {
        ctx.pose().pushPose();
        ctx.pose().translate(0, 0, z);
        if (Styles.sprite(ctx, Identifier.withDefaultNamespace("tooltip/background"), x - 12, y - 12, width + 24, height + 24, -1)) ci.cancel();
        ctx.pose().popPose();
    }
    *///?}
}
