package com.paintedvoid.client.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.paintedvoid.client.LookUniforms;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.SkyFrame;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Mobs are normally drawn after all solid blocks. The ones that look like the sky have to come before those (see MobRender). */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public abstract class PreparedFrameMixin implements SkyFrame {
    @Shadow private FeatureFrameContext context;
    @Shadow private SubmitNodeStorage submitNodeStorage;

    @Shadow protected abstract void executePhase(FeatureRenderPhase<?> phase, FeatureFrameContext context, RenderPass renderPass);

    /** At this time they only block the view. They're drawn once more at their normal time, which gives them their look where nothing is in front of them. */
    @Override
    public void paintedvoid$drawSkyMobs(RenderPass renderPass) {
        if (context == null || submitNodeStorage == null) return;
        SubmitNodeCollection mobs = submitNodeStorage.getSubmitsPerOrder().get(MobRender.SKY_ORDER);
        if (mobs != null) LookUniforms.withOnlySky(renderPass, () -> executePhase(mobs.solid, context, renderPass));
    }
}
