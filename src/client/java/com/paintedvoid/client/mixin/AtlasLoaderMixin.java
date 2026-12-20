package com.paintedvoid.client.mixin;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.ClientPaints;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.client.texture.SpriteOpener;
import net.minecraft.client.texture.atlas.AtlasLoader;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.metadata.ResourceMetadata;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Adds one blank sprite per paintable thing to the block atlas (blocks: a 3x2 grid of faces). */
@Mixin(AtlasLoader.class)
public class AtlasLoaderMixin {
    @Unique private boolean paintedvoid$blocks;

    @Inject(method = "of", at = @At("RETURN"))
    private static void paintedvoid$tag(ResourceManager rm, Identifier id, CallbackInfoReturnable<AtlasLoader> cir) {
        if (id.getNamespace().equals("minecraft") && id.getPath().equals("blocks")) {
            ((AtlasLoaderMixin) (Object) cir.getReturnValue()).paintedvoid$blocks = true;
        }
    }

    @Inject(method = "loadSources", at = @At("RETURN"), cancellable = true)
    private void paintedvoid$addPaintSprites(ResourceManager rm, CallbackInfoReturnable<List<Function<SpriteOpener, SpriteContents>>> cir) {
        if (!paintedvoid$blocks) return;
        List<Function<SpriteOpener, SpriteContents>> list = new ArrayList<>(cir.getReturnValue());
        for (Identifier key : PaintKeys.allKeys()) {
            if (PaintKeys.isShapeKey(key)) continue; // drawn with their own texture (see ShapeTextures)
            Identifier spriteId = PaintKeys.spriteId(key);
            list.add(opener -> {
                int w = PaintKeys.imageWidth(key), h = PaintKeys.imageHeight(key);
                NativeImage img = new NativeImage(w, h, true);
                ClientPaints.fillImage(key, img);
                return new SpriteContents(spriteId, new SpriteDimensions(w, h), img, ResourceMetadata.NONE);
            });
        }
        cir.setReturnValue(list);
    }
}
