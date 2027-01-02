package com.paintedvoid.client.mixin.emf;

//? if <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.paintedvoid.client.compat.ModelBuffers;
import net.minecraft.client.model.geom.ModelPart;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
//? if <1.21.9 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** Entity Model Features draws the models of resource packs in its own way before 1.21.9, so they wouldn't come through ModelMixin. */
@Pseudo
@Mixin(targets = "traben.entity_model_features.models.parts.EMFModelPart")
public class EMFModelPartMixin {
    //? if <1.21.9 {
    /*// This is "render" of ModelPart, which can't be found by its normal name in the class of another mod.
    @Inject(method = "method_22699", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void paintedvoid$paint(PoseStack pose, VertexConsumer into, int light, int overlay, int tint, CallbackInfo ci) {
        if (ModelBuffers.replace((ModelPart) (Object) this, pose, into, light, overlay, tint)) ci.cancel();
    }
    *///?}
}
