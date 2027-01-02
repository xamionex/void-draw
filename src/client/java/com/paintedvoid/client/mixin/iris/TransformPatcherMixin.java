package com.paintedvoid.client.mixin.iris;

//? if <26.3 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.paintedvoid.client.compat.OldIrisLooks;
import org.spongepowered.asm.mixin.injection.At;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if <26.3
/*import java.util.Map;*/

/** Every program of a shader pack goes through here before OpenGL gets it. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.transform.TransformPatcher")
public class TransformPatcherMixin {
    //? if <26.3 {
    /*@ModifyReturnValue(method = "patchVanilla", at = @At("RETURN"))
    private static Map<?, String> paintedvoid$changeModels(Map<?, String> sources, @Local(argsOnly = true, ordinal = 0) String name) { return OldIrisLooks.change(name, sources, false); }

    @ModifyReturnValue(method = "patchSodium", at = @At("RETURN"))
    private static Map<?, String> paintedvoid$changeChunks(Map<?, String> sources, @Local(argsOnly = true, ordinal = 0) String name) { return OldIrisLooks.change(name, sources, true); }
    *///?}
}
