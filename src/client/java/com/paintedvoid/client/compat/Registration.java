package com.paintedvoid.client.compat;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.BlockPainting;
import com.paintedvoid.client.PaintSheet;
import com.paintedvoid.client.SeeThrough;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.SpriteSourceRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
//?} else {
/*import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
//? if >=1.21.5 {
import net.fabricmc.fabric.api.client.rendering.v1.AtlasSourceRegistry;
//?} else
/^import net.fabricmc.fabric.api.client.rendering.v1.AtlasSourceTypeRegistry;^/
//? if <1.21.6 {
/^import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.RenderType;
^///?} else {
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
//?}
//? if <1.21.5 {
/^import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelResourceLocation;
^///?}
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
*///?}
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

//? if <1.21.5
/*import java.util.HashMap;*/
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Tells the game about the sprites, models and liquids that paintings need. */
public final class Registration {
    private Registration() {}

    /** After all other mods that change models, because things like connected textures have to work on the normal ones. */
    private static final Identifier PAINT_PHASE = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paint");

    public static void register() {
        Identifier sprites = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paintings");
        //? if >=26.1 {
        SpriteSourceRegistry.register(sprites, PaintSpriteSource.CODEC);
        PictureInPictureRendererRegistry.register(ctx -> new PreviewPicture.Renderer(/*? if <26.2 {*//*ctx.bufferSource()*//*?}*/));
        //?} else if >=1.21.5 {
        /*AtlasSourceRegistry.register(sprites, PaintSpriteSource.CODEC);
        *///?} else
        /*AtlasSourceTypeRegistry.register(sprites, PaintSpriteSource.TYPE);*/
        //? if >=1.21.6 <26.1
        /*SpecialGuiElementRegistry.register(ctx -> new PreviewPicture.Renderer(ctx.vertexConsumers()));*/

        ModelLoadingPlugin.register(ctx -> {
            SeeThrough seeThrough = new SeeThrough();
            Map<Identifier, TextureAtlasSprite[]> paints = new ConcurrentHashMap<>(); // shared by all states of a block
            //? if <1.21.5 {
            /*Map<ModelResourceLocation, BlockState> states = new HashMap<>();
            for (BlockState state : Block.BLOCK_STATE_REGISTRY) states.put(BlockModelShaper.stateToModelLocation(state), state);
            *///?}
            //? if >=1.21.4 {
            var event = ctx.modifyBlockModelAfterBake();
            //?} else
            /*var event = ctx.modifyModelAfterBake();*/
            event.addPhaseOrdering(ModelModifier.WRAP_LAST_PHASE, PAINT_PHASE);
            event.register(PAINT_PHASE, (model, c) -> {
                //? if >=1.21.5 {
                BlockState state = c.state();
                //?} else if >=1.21.4 {
                /*BlockState state = states.get(c.id());
                *///?} else
                /*BlockState state = model == null || c.topLevelId() == null ? null : states.get(c.topLevelId());*/
                if (state == null || state.isAir()) return model; // item frames, as far as the game is concerned
                //? if >=26.1 {
                Function<Identifier, TextureAtlasSprite> atlas = id -> c.baker().materials().get(new Material(id), () -> PaintedVoid.MOD_ID).sprite();
                //?} else if >=1.21.5 {
                /*Function<Identifier, TextureAtlasSprite> atlas = id -> c.baker().sprites().get(new Material(TextureAtlas.LOCATION_BLOCKS, id), () -> PaintedVoid.MOD_ID);
                *///?} else if >=1.21.4 {
                /*Function<Identifier, TextureAtlasSprite> atlas = id -> c.baker().sprites().get(new Material(TextureAtlas.LOCATION_BLOCKS, id));
                *///?} else
                /*Function<Identifier, TextureAtlasSprite> atlas = id -> c.textureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, id));*/
                //? if <26.2 {
                /*if (SignModels.isDrawnByGame(state.getBlock())) return new PaintedBlockModel(SignModels.create(model, state, atlas), model, painting(state, paints, atlas, seeThrough));
                *///?}
                //? if <1.21.2
                /*if (TorchModels.isTorch(state.getBlock())) return new PaintedBlockModel(TorchModels.create(model, state), model, painting(state, paints, atlas, seeThrough));*/
                //? if <1.21.5
                /*if (SpecialModels.isSpecial(state.getBlock())) return new PaintedBlockModel(EnhancedModels.withoutSpecial(model, state), model, painting(state, paints, atlas, seeThrough));*/
                return new PaintedBlockModel(model, model, painting(state, paints, atlas, seeThrough));
            });
        });

        //? if >=26.4 {
        registerLiquid(Blocks.WATER, Fluids.WATER);
        registerLiquid(Blocks.LAVA, Fluids.LAVA);
        //?} else {
        /*registerLiquid(Blocks.WATER, Fluids.WATER, Fluids.FLOWING_WATER);
        registerLiquid(Blocks.LAVA, Fluids.LAVA, Fluids.FLOWING_LAVA);
        *///?}
    }

    private static BlockPainting painting(BlockState state, Map<Identifier, TextureAtlasSprite[]> paints, Function<Identifier, TextureAtlasSprite> atlas, SeeThrough seeThrough) {
        return new BlockPainting(state, key -> paints.computeIfAbsent(key, k -> PaintSheet.faces(k, atlas)), PaintSheet.blank(atlas), seeThrough);
    }

    /** Painted liquids can be see-through (lava too), so every liquid is drawn translucent. They aren't tinted by the biome. */
    private static void registerLiquid(Block block, Fluid... fluids) {
        Identifier sprite = PaintSheet.liquidSprite(PaintKeys.of(block));
        //? if >=26.1 {
        Material paint = new Material(sprite, true);
        FluidModel.Unbaked model = new FluidModel.Unbaked(paint, paint, paint, null);
        for (Fluid fluid : fluids) FluidRenderingRegistry.register(fluid, model);
        //?} else {
        /*for (Fluid fluid : fluids) {
            FluidRenderHandlerRegistry.INSTANCE.register(fluid, new SimpleFluidRenderHandler(sprite, sprite, sprite));
            //? if >=1.21.6 {
            BlockRenderLayerMap.putFluid(fluid, ChunkSectionLayer.TRANSLUCENT);
            //?} else
            /^BlockRenderLayerMap.INSTANCE.putFluid(fluid, RenderType.translucent());^/
        }
        *///?}
    }
}
