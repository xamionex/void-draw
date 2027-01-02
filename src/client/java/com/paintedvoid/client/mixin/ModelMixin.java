package com.paintedvoid.client.mixin;

//? if >=26.2 <26.3 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
*///?}
import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.21.9 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import com.paintedvoid.client.compat.ModelBuffers;
*///?}
//? if >=1.21.9 {
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.compat.Drawing;
//?}
//? if >=26.2 <26.3
/*import com.paintedvoid.client.compat.LookTypes;*/
//? if <1.21.2 || >=1.21.9
import com.paintedvoid.client.compat.PosedModel;
//? if >=1.21.9
import net.minecraft.client.model.Model;
//? if <26.2
/*import net.minecraft.client.model.geom.ModelPart;*/
//? if >=1.21.9
import net.minecraft.client.renderer.SubmitNodeCollection;
//? if >=1.21.9 <26.3
/*import net.minecraft.client.renderer.feature.ModelFeatureRenderer;*/
//? if >=1.21.9 {
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//?}
//? if >=26.3
import net.minecraft.client.renderer.texture.UvMapping;
//? if >=1.21.9 <26.2
/*import net.minecraft.util.Unit;*/
//? if <1.21.2
/*import org.apache.commons.lang3.ArrayUtils;*/
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21.2 || >=1.21.9
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if <1.21.2 {

/*import java.util.List;
import java.util.Map;
*///?}

/** All models come through here, whatever they belong to (see ModelPaint and MobRender). Before 1.21.9 that's when they're drawn, and it has to come before Sodium, which does that in its own way. */
//? if >=1.21.9 {
@Mixin(SubmitNodeCollection.class)
//?} else
/*@Mixin(value = ModelPart.class, priority = 100)*/
public class ModelMixin/*? if <1.21.2 {*//* implements PosedModel.Named*//*?}*/ {
    //? if <1.21.2 {
    /*@Unique
    private PosedModel.Named paintedvoid$parent;
    @Unique
    private String paintedvoid$name;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void paintedvoid$nameChildren(List<ModelPart.Cube> cubes, Map<String, ModelPart> children, CallbackInfo ci) {
        children.forEach((name, part) -> ((PosedModel.Named) (Object) part).paintedvoid$putInto(this, name));
    }

    @Override
    public void paintedvoid$putInto(PosedModel.Named parent, String name) {
        paintedvoid$parent = parent;
        paintedvoid$name = name;
    }

    @Override
    public String[] paintedvoid$path() { return paintedvoid$parent == null ? new String[0] : ArrayUtils.add(paintedvoid$parent.paintedvoid$path(), paintedvoid$name); }
    *///?}

    //? if >=26.3 {
    @Inject(method = "submitModel", at = @At("HEAD"), cancellable = true)
    private <S> void paintedvoid$paint(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint,
                                       UvMapping texture, int outline, CallbackInfo ci) {
        if (paintedvoid$replace(new PosedModel(model, state, pose), type, light, overlay, tint, texture instanceof TextureAtlasSprite s ? s : null, outline)) ci.cancel();
    }
    //?} else if >=1.21.9 {
    /*@Inject(method = "submitModel", at = @At("HEAD"), cancellable = true)
    private <S> void paintedvoid$paint(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint,
                                       TextureAtlasSprite texture, int outline, ModelFeatureRenderer.CrumblingOverlay cracks, CallbackInfo ci) {
        if (paintedvoid$replace(new PosedModel(model, state, pose), type, light, overlay, tint, texture, outline)) ci.cancel();
    }
    *///?} else {
    /*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$paint(PoseStack pose, VertexConsumer into, int light, int overlay, int tint, CallbackInfo ci) {
        if (ModelBuffers.replace((ModelPart) (Object) this, pose, into, light, overlay, tint)) ci.cancel();
    }
    *///?}

    /** Decorated pots and conduits are drawn in parts, which only come through submitModel from 26.2 on. */
    //? if >=1.21.9 <26.2 {
    /*@Inject(method = "submitModelPart", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$paintPart(ModelPart part, PoseStack pose, RenderType type, int light, int overlay, TextureAtlasSprite texture, boolean sheeted,
                                       boolean glint, int tint, ModelFeatureRenderer.CrumblingOverlay cracks, int outline, CallbackInfo ci) {
        PosedModel model = new PosedModel(new Model.Simple(part, file -> type), Unit.INSTANCE, pose);
        if (paintedvoid$replace(model, type, light, overlay, tint, texture, outline)) ci.cancel();
    }
    *///?}

    /** The ones that go over the sky are blended, but have to be drawn together with what's solid. */
    //? if >=26.2 <26.3 {
    /*@ModifyExpressionValue(method = "submitModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderType;hasBlending()Z"))
    private boolean paintedvoid$solid(boolean blended, @Local(argsOnly = true) RenderType type) { return blended && !LookTypes.isOverSky(type.pipeline()); }
    *///?}

    //? if >=1.21.9 {
    @Unique
    private boolean paintedvoid$replace(PosedModel model, RenderType type, int light, int overlay, int tint, TextureAtlasSprite texture, int outline) {
        return ModelPaint.replace(model, light, overlay, texture, outline)
                || MobRender.replace(new Drawing((SubmitNodeCollection) (Object) this), model, type, light, overlay, tint, outline);
    }
    //?}
}
