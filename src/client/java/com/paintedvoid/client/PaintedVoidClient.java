package com.paintedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.net.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public class PaintedVoidClient implements ClientModInitializer {
    /** After all other mods that change models, because things like connected textures have to work on the normal ones. */
    private static final Identifier PAINT_PHASE = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paint");
    private static KeyMapping repaintKey;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "void_draw"));
        repaintKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.paintedvoid.repaint", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category),
                KeyMappingContext.IN_GAME);

        Registry.register(BuiltInClientRegistries.SPRITE_SOURCE_TYPE,
                Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paintings"), PaintSpriteSource.CODEC);

        ModelLoadingPlugin.register(ctx -> {
            SeeThrough seeThrough = new SeeThrough();
            Map<Block, Material.Baked[]> paints = new ConcurrentHashMap<>(); // shared by all states of a block
            var event = ctx.modifyBlockModelAfterBake();
            event.addPhaseOrdering(ModelModifier.WRAP_LAST_PHASE, PAINT_PHASE);
            event.register(PAINT_PHASE, (model, c) -> {
                BlockState state = c.state();
                if (state.isAir()) return model; // item frames, as far as the game is concerned
                Function<Identifier, TextureAtlasSprite> atlas = id -> c.baker().materials().get(new Material(id), () -> PaintedVoid.MOD_ID).sprite();
                Material.Baked[] paint = paints.computeIfAbsent(state.getBlock(), b -> PaintSheet.faces(PaintKeys.of(b), atlas));
                return new PaintedBlockModel(model, state, paint, PaintSheet.blank(atlas), seeThrough);
            });
        });

        registerLiquid(Fluids.WATER, Blocks.WATER);
        registerLiquid(Fluids.LAVA, Blocks.LAVA);

        ClientPlayNetworking.registerGlobalReceiver(Payloads.SyncPaint.ID,
                (p, ctx) -> ClientPaints.accept(p.key(), p.pixels(), p.painter()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.OpenPainter.ID,
                (p, ctx) -> ctx.client().gui.setScreen(new PaintScreen(p.key())));

        // when joining instead of leaving, because the game drops everything that's scheduled while it leaves a world
        ClientPlayConnectionEvents.INIT.register((handler, client) -> ClientPaints.clear());
        ClientTickEvents.END_CLIENT_TICK.register(PaintedVoidClient::tick);
    }

    private static void tick(Minecraft client) {
        ClientPaints.tick(client);
        while (repaintKey.consumeClick()) requestRepaint(client);
    }

    /** The keybind re-paints what you hold, or the block you are looking at when your hand is empty. */
    private static void requestRepaint(Minecraft client) {
        if (client.player == null || client.level == null) return;
        Identifier key = null;
        ItemStack held = client.player.getMainHandItem();
        if (!held.isEmpty()) {
            key = PaintKeys.of(held.getItem());
        } else if (client.hitResult instanceof BlockHitResult hit) {
            key = PaintKeys.of(client.level.getBlockState(hit.getBlockPos()).getBlock());
        }
        if (key == null || !ClientPlayNetworking.canSend(Payloads.Repaint.ID)) return;
        ClientPlayNetworking.send(new Payloads.Repaint(key));
    }

    /** Painted liquids can be see-through (lava too), so every liquid is drawn translucent. They aren't tinted by the biome. */
    private static void registerLiquid(Fluid fluid, Block block) {
        Material paint = new Material(PaintSheet.liquidSprite(PaintKeys.of(block)), true);
        FluidRenderingRegistry.register(fluid, new FluidModel.Unbaked(paint, paint, paint, null));
    }
}
