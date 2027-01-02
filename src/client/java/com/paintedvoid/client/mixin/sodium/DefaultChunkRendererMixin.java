package com.paintedvoid.client.mixin.sodium;

//? if =26.2 {
/*import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderPass;
import com.paintedvoid.client.compat.LookUniforms;
*///?}
//? if <26.2 {
/*import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.paintedvoid.client.compat.OldIrisLooks;
import com.paintedvoid.client.compat.SodiumLook;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
//? if <26.3 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}
//? if <26.2 {
/*import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
*///?}

/** Before 26.3, Sodium draws chunks without the game. So they don't get what the game hands to all of its shaders, and shader packs need to know when there are unpainted blocks in them. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer"/*? if <1.21.2 {*//*, "me.jellysquid.mods.sodium.client.render.chunk.DefaultChunkRenderer"*//*?}*/})
public class DefaultChunkRendererMixin {
    //? if =26.2 {
    /*@Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
    private void paintedvoid$bindLooks(CallbackInfo ci, @Local RenderPass pass) { LookUniforms.bind(pass); }
    *///?}

    //? if <26.2 {
    /*/^* What comes after the layer isn't the same in all versions. ^/
    @ModifyArgs(method = "render", at = @At(value = "INVOKE", target = "begin"))
    private void paintedvoid$rememberLayer(Args args, @Share("clear") LocalBooleanRef clear) { clear.set(SodiumLook.hasClearBlocks(args.get(0))); }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "begin", shift = At.Shift.AFTER))
    private void paintedvoid$beginChunks(CallbackInfo ci, @Share("clear") LocalBooleanRef clear) { OldIrisLooks.beginChunks(clear.get()); }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "end"))
    private void paintedvoid$endChunks(CallbackInfo ci) { OldIrisLooks.endChunks(); }
    *///?}
}
