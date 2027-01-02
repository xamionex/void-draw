package com.paintedvoid.client.mixin;

//? if >=1.21.2 <1.21.6 || >=26.1
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
//? if <1.21.2 || >=26.4
import com.mojang.blaze3d.systems.RenderSystem;
//? if >=26.3
import com.mojang.renderpearl.api.commands.RenderPass;
//? if >=26.4 {
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
//?}
//? if <26.1
/*import com.paintedvoid.client.compat.LookUniforms;*/
//? if >=26.1
import com.paintedvoid.client.compat.PaintedBlockModel;
//? if >=26.2
import com.paintedvoid.client.compat.SkyFrame;
//? if <26.2
/*import com.paintedvoid.client.compat.SkyMobs;*/
//? if <26.1 {
/*import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
*///?}
//? if >=1.21.11 <26.1
/*import net.minecraft.client.Minecraft;*/
import net.minecraft.client.renderer.LevelRenderer;
//? if >=1.21.11 <26.1
/*import net.minecraft.client.renderer.Sheets;*/
//? if <1.21.9
/*import net.minecraft.client.renderer.culling.Frustum;*/
//? if >=26.1
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
//? if >=26.2
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
//? if >=26.4
import net.minecraft.client.renderer.state.OptionsRenderState;
//? if >=1.21.9 <26.2
/*import net.minecraft.client.renderer.state.level.LevelRenderState;*/
//? if >=26.4
import org.spongepowered.asm.mixin.Final;
//? if <26.1 {
/*import org.joml.Matrix4f;
import org.joml.Vector3f;
*///?}
//? if >=1.21.2 <26.1
/*import org.joml.Vector4f;*/
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.2 <1.21.9 || >=26.4
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    //? if >=26.4 {
    @Shadow @Final private OptionsRenderState optionsRenderState;

    @Shadow protected abstract boolean shouldRenderSky();
    @Shadow protected abstract void blitSky(RenderPass renderPass, GpuSampler sampler);
    //?}

    //? if >=1.21.6 <26.1 {
    /*/^* Without a world, GlobalSettingsUniformMixin does this. ^/
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void paintedvoid$updateLooks(CallbackInfo ci, @Local(argsOnly = true) DeltaTracker time, @Local(argsOnly = true) Camera camera,
                                         @Local(argsOnly = true, ordinal = 0) Matrix4f rotation, @Local(argsOnly = true, ordinal = 1) Matrix4f projection, @Local(argsOnly = true) Vector4f fog) {
        LookUniforms.update(camera, rotation, projection, new Vector3f(fog.x, fog.y, fog.z), time.getGameTimeDeltaPartialTick(false));
    }
    *///?} else if >=1.21.2 <1.21.6 {
    /*/^* Without a world, GlobalSettingsUniformMixin does this. ^/
    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/FogRenderer;computeFogColor(Lnet/minecraft/client/Camera;FLnet/minecraft/client/multiplayer/ClientLevel;IF)Lorg/joml/Vector4f;"))
    private Vector4f paintedvoid$updateLooks(Vector4f fog, @Local(argsOnly = true) DeltaTracker time, @Local(argsOnly = true) Camera camera,
                                             @Local(argsOnly = true, ordinal = 0) Matrix4f rotation, @Local(argsOnly = true, ordinal = 1) Matrix4f projection) {
        LookUniforms.update(camera, rotation, projection, new Vector3f(fog.x, fog.y, fog.z), time.getGameTimeDeltaPartialTick(false));
        return fog;
    }
    *///?} else if <1.21.2 {
    /*/^* Without a world, GlobalSettingsUniformMixin does this. ^/
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FogRenderer;levelFogColor()V", shift = At.Shift.AFTER))
    private void paintedvoid$updateLooks(CallbackInfo ci, @Local(argsOnly = true) DeltaTracker time, @Local(argsOnly = true) Camera camera,
                                         @Local(argsOnly = true, ordinal = 0) Matrix4f rotation, @Local(argsOnly = true, ordinal = 1) Matrix4f projection) {
        LookUniforms.update(camera, rotation, projection, new Vector3f(RenderSystem.getShaderFogColor()), time.getGameTimeDeltaPartialTick(false));
    }
    *///?}

    /** Mobs that look like the sky have to be there before all solid blocks (see MobRender). */
    //? if >=26.3 {
    @Inject(method = "executeSolid", at = @At("HEAD"))
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) RenderPass renderPass,
                                       @Local(argsOnly = true) FeatureRenderDispatcher.PreparedFrame featureFrame) {
        // with the "improved fog" setting, the game only draws the sky after all solid blocks, but clear blocks need it before that (see SkyBlocks), and so do those mobs
        //? if >=26.4
        if (optionsRenderState.improvedFog && shouldRenderSky()) blitSky(renderPass, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        ((SkyFrame) featureFrame).paintedvoid$drawSkyMobs(renderPass);
    }
    //?} else if >=26.2 {
    /*@Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/blaze3d/textures/GpuSampler;)V"))
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) FeatureRenderDispatcher.PreparedFrame featureFrame) {
        ((SkyFrame) featureFrame).paintedvoid$drawSkyMobs();
    }
    *///?} else if >=26.1 {
    /*@Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/blaze3d/textures/GpuSampler;)V"))
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) LevelRenderState state) { SkyMobs.draw(state); }
    *///?} else if >=1.21.11 {
    /*@Inject(method = "method_62214", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/blaze3d/textures/GpuSampler;)V"))
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) LevelRenderState state) { SkyMobs.draw(state); }
    *///?} else if >=1.21.9 {
    /*@Inject(method = "method_62214", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;)V"))
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) LevelRenderState state) { SkyMobs.draw(state); }
    *///?} else if >=1.21.2 {
    /*@Shadow private Frustum cullingFrustum;

    @Inject(method = "method_62214", at = @At(value = "INVOKE", ordinal = 0,
            //? if >=1.21.6 {
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;)V"))
            //?} else
            /^target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSectionLayer(Lnet/minecraft/client/renderer/RenderType;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))^/
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) DeltaTracker time, @Local(argsOnly = true) Camera camera) {
        SkyMobs.draw(camera, cullingFrustum, time.getGameTimeDeltaPartialTick(false));
    }
    *///?} else {
    /*@Inject(method = "renderLevel", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSectionLayer(Lnet/minecraft/client/renderer/RenderType;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void paintedvoid$skyFirst(CallbackInfo ci, @Local(argsOnly = true) DeltaTracker time, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true, ordinal = 0) Matrix4f rotation,
                                      @Local Frustum frustum) {
        // the game only does this after all solid blocks
        RenderSystem.getModelViewStack().pushMatrix().mul(rotation);
        RenderSystem.applyModelViewMatrix();
        SkyMobs.draw(camera, frustum, time.getGameTimeDeltaPartialTick(false));
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
    *///?}

    //? if >=1.21.11 <26.1 {
    /*/^* The game forgets these items here and draws them after the glint, which can't be seen then. Paintings of items are drawn like this. ^/
    @Inject(method = "method_62214", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Sheets;bannerSheet()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private void paintedvoid$beforeGlint(CallbackInfo ci) { Minecraft.getInstance().renderBuffers().bufferSource().endBatch(Sheets.translucentBlockItemSheet()); }
    *///?}

    //? if >=26.1 {
    /** Cracks show on clear blocks too, so you can see what you're breaking. */
    @ModifyExpressionValue(method = "submitBlockDestroyAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockStateModelSet;get(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;"))
    private BlockStateModel paintedvoid$crackNormalShape(BlockStateModel model) {
        return model instanceof PaintedBlockModel pm ? pm.wrapped() : model;
    }
    //?}
}
