package com.paintedvoid.client.mixin;

//? if >=26.3
import com.mojang.renderpearl.api.commands.RenderPass;
//? if >=26.2 {
import com.paintedvoid.client.compat.Drawing;
import com.paintedvoid.client.compat.LookUniforms;
import com.paintedvoid.client.compat.SkyFrame;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
//?} else
/*import net.minecraft.client.Minecraft;*/
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.2
import org.spongepowered.asm.mixin.Shadow;

/** Mobs are normally drawn after all solid blocks. The ones that look like the sky have to come before those (see MobRender). */
//? if >=26.2 {
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
//?} else
/*@Mixin(Minecraft.class)*/
public abstract class PreparedFrameMixin /*? if >=26.2 {*/implements SkyFrame/*?}*/ {
    //? if >=26.2 {
    @Shadow private FeatureFrameContext context;
    @Shadow private SubmitNodeStorage submitNodeStorage;
    //?}

    // At this time they only block the view. They're drawn once more at their normal time, which gives them their look where nothing is in front of them.
    //? if >=26.3 {
    @Shadow protected abstract void executePhase(FeatureRenderPhase<?> phase, FeatureFrameContext context, RenderPass renderPass);

    @Override
    public void paintedvoid$drawSkyMobs(RenderPass renderPass) {
        if (context == null || submitNodeStorage == null) return;
        SubmitNodeCollection mobs = submitNodeStorage.getSubmitsPerOrder().get(Drawing.SKY_ORDER);
        if (mobs == null) return;
        LookUniforms.withOnlySky(() -> executePhase(mobs.solid, context, renderPass));
        LookUniforms.bind(renderPass);
    }
    //?} else if >=26.2 {
    /*@Shadow protected abstract void executePhase(FeatureRenderPhase<?> phase, FeatureFrameContext context);

    @Override
    public void paintedvoid$drawSkyMobs() {
        if (context == null || submitNodeStorage == null) return;
        SubmitNodeCollection mobs = submitNodeStorage.getSubmitsPerOrder().get(Drawing.SKY_ORDER);
        if (mobs != null) LookUniforms.withOnlySky(() -> executePhase(mobs.solid, context));
    }
    *///?}
}
