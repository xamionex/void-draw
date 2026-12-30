package com.paintedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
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
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public class PaintedVoidClient implements ClientModInitializer {
    /** After all other mods that change models, because things like connected textures have to work on the normal ones. */
    private static final Identifier PAINT_PHASE = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paint");
    private static KeyMapping repaintKey;
    /** Kinds of mobs that opened the painter once already, so looking at them doesn't any more. */
    private static final Set<Identifier> seenMobs = new HashSet<>();
    /** A painter that has to wait until another screen is closed, see isInterruptible. */
    private static Payloads.OpenPainter waiting;
    /** Void Record goes from its list to the recorder without a screen in between for a moment. */
    private static final int WAIT_TICKS = 5;
    private static int waited;

    @Override
    public void onInitializeClient() {
        PersonalOptions.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "void_paint"));
        repaintKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.paintedvoid.repaint", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category),
                KeyMappingContext.IN_GAME);

        Registry.register(BuiltInClientRegistries.SPRITE_SOURCE_TYPE,
                Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "paintings"), PaintSpriteSource.CODEC);

        ModelLoadingPlugin.register(ctx -> {
            SeeThrough seeThrough = new SeeThrough();
            Map<Identifier, Material.Baked[]> paints = new ConcurrentHashMap<>(); // shared by all states of a block
            var event = ctx.modifyBlockModelAfterBake();
            event.addPhaseOrdering(ModelModifier.WRAP_LAST_PHASE, PAINT_PHASE);
            event.register(PAINT_PHASE, (model, c) -> {
                BlockState state = c.state();
                if (state.isAir()) return model; // item frames, as far as the game is concerned
                Function<Identifier, TextureAtlasSprite> atlas = id -> c.baker().materials().get(new Material(id), () -> PaintedVoid.MOD_ID).sprite();
                return new PaintedBlockModel(model, state, key -> paints.computeIfAbsent(key, k -> PaintSheet.faces(k, atlas)), PaintSheet.blank(atlas), seeThrough);
            });
        });

        PictureInPictureRendererRegistry.register(ctx -> new LookPreview.Renderer());
        registerLiquid(Fluids.WATER, Blocks.WATER);
        registerLiquid(Fluids.LAVA, Blocks.LAVA);

        ClientPlayNetworking.registerGlobalReceiver(Payloads.Halves.ID, (p, ctx) -> {});
        ClientPlayNetworking.registerGlobalReceiver(Payloads.ArmorPieces.ID, (p, ctx) -> {});
        ClientPlayNetworking.registerGlobalReceiver(Payloads.MobLayers.ID, (p, ctx) -> {});
        ClientPlayNetworking.registerGlobalReceiver(Payloads.SyncPaint.ID,
                (p, ctx) -> ClientPaints.accept(p.key(), p.width(), p.pixels(), p.painter()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Options.ID, (p, ctx) -> ClientOptions.accept(p));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Percentages.ID, (p, ctx) -> ClientOptions.accept(p));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.PlayerBusy.ID, (p, ctx) -> BusyPlayers.accept(p));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Imports.ID, (p, ctx) -> {
            if (ctx.client().gui.screen() instanceof ImportScreen screen) screen.accept(p.sources());
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.ImportDone.ID, (p, ctx) -> {
            if (ctx.client().gui.screen() instanceof ImportScreen screen) screen.accept(p);
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.SyncEffects.ID, (p, ctx) -> PaintLayers.accept(p));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.OpenPainter.ID,
                (p, ctx) -> {
                    waiting = p;
                    waited = WAIT_TICKS; // opens right away if nothing is in the way
                    openWaiting(ctx.client());
                });

        // when joining instead of leaving, because the game drops everything that's scheduled while it leaves a world
        ClientPlayConnectionEvents.INIT.register((handler, client) -> {
            ClientPaints.clear();
            seenMobs.clear();
            BusyPlayers.clear();
            waiting = null;
        });
        ClientTickEvents.END_CLIENT_TICK.register(PaintedVoidClient::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof PauseScreen pause && pause.showsPauseMenu() && ClientPlayNetworking.canSend(Payloads.SetOption.ID)) addButton(client, pause);
        });
    }

    private static void tick(Minecraft client) {
        ClientPaints.tick(client);
        while (repaintKey.consumeClick()) requestRepaint(client);
        openWaiting(client);
        SetupScreen.openOnce(client);
        BusyPlayers.tick(client);
        lookAtMob(client);
    }

    /** Recordings, own looks and options would be lost or forgotten if a painter took their place. */
    private static boolean isInterruptible(Screen screen) {
        return screen == null || !(screen instanceof PaintScreen painter && painter.isCustom()) && !(screen instanceof OptionsScreen) && !(screen instanceof ImportScreen)
                && !(screen instanceof SetupScreen) && !screen.getClass().getName().startsWith("com.voidrecord.");
    }

    private static void openWaiting(Minecraft client) {
        if (waiting == null) return;
        Screen screen = client.gui.screen();
        if (!isInterruptible(screen)) waited = 0;
        else if (waited++ >= WAIT_TICKS) {
            Payloads.OpenPainter next = waiting;
            waiting = null;
            openPainter(client, next.key(), next.entity());
        }
    }

    private static void openPainter(Minecraft client, Identifier key, int entity) {
        MobShape.Result mob = null;
        if (PaintKeys.isMobKey(key)) {
            seenMobs.add(key);
            mob = MobShape.of(key, entity);
            if (mob == null) {
                ClientPlayNetworking.send(new Payloads.CancelPaint(key, true));
                return;
            }
        }
        client.gui.setScreen(new PaintScreen(key, mob));
    }

    /** The mob or boat under the crosshair, if mobs are drawn at all. */
    private static Entity targetedMob(Minecraft client) {
        return ClientOptions.is(PaintOption.DRAW_MOBS) && client.hitResult instanceof EntityHitResult hit && PaintKeys.isMobOrBoat(hit.getEntity())
                && ClientPlayNetworking.canSend(Payloads.PaintMob.ID) ? hit.getEntity() : null;
    }

    /** The first time you look at a kind of mob that nobody has painted yet, the painter opens on its own. */
    private static void lookAtMob(Minecraft client) {
        if (client.player == null || client.player.isSpectator() || client.gui.screen() != null) return;
        Entity mob = targetedMob(client);
        Identifier key = mob == null ? null : PaintKeys.of(mob);
        if (key == null) return;
        boolean isNew = ClientPaints.get(key) == null && seenMobs.add(key);
        if (ClientPaints.knowsMobLayers()) for (PaintKeys.MobLayer layer : PaintKeys.layersOf(mob)) isNew |= ClientPaints.get(layer.of(key)) == null && seenMobs.add(layer.of(key));
        if (!isNew) return;
        ClientPlayNetworking.send(new Payloads.PaintMob(mob.getId(), true));
    }

    /** The keybind re-paints the mob you are looking at, what you hold, or the block you are looking at when your hand is empty. */
    private static void requestRepaint(Minecraft client) {
        if (client.player == null || client.level == null) return;
        Entity mob = targetedMob(client);
        if (mob != null) {
            ClientPlayNetworking.send(new Payloads.PaintMob(mob.getId(), false));
            return;
        }
        Identifier key = null;
        ItemStack held = client.player.getMainHandItem();
        if (!held.isEmpty()) {
            key = PaintKeys.of(held.getItem());
        } else if (client.hitResult instanceof BlockHitResult hit) {
            BlockState state = client.level.getBlockState(hit.getBlockPos());
            key = ClientPaints.separateHalves() ? PaintKeys.of(state) : PaintKeys.of(state.getBlock());
        }
        if (key == null || !ClientPlayNetworking.canSend(Payloads.Repaint.ID)) return;
        ClientPlayNetworking.send(new Payloads.Repaint(key));
    }

    /** Painted liquids can be see-through (lava too), so every liquid is drawn translucent. They aren't tinted by the biome. */
    private static void registerLiquid(Fluid fluid, Block block) {
        Material paint = new Material(PaintSheet.liquidSprite(PaintKeys.of(block)), true);
        FluidRenderingRegistry.register(fluid, new FluidModel.Unbaked(paint, paint, paint, null));
    }

    /**
     * Below all other buttons of the pause menu, or in the corner if there's no space.
     * Void Record has a button there too, so both share a row.
     */
    private static void addButton(Minecraft client, PauseScreen screen) {
        int bottom = 0;
        AbstractWidget other = null;
        for (AbstractWidget widget : Screens.getWidgets(screen)) {
            if (widget.getMessage().getContents() instanceof TranslatableContents text && text.getKey().equals("voidrecord.do_over_sounds")) other = widget;
            if (widget.getX() < screen.width / 2 + 102 && widget.getX() + widget.getWidth() > screen.width / 2 - 102) bottom = Math.max(bottom, widget.getY() + widget.getHeight());
        }
        int x = screen.width / 2 - 102, y = bottom + 4, w = 204;
        if (other != null && other.getWidth() == w) {
            other.setWidth(98);
            x += 106;
            y = other.getY();
            w = 98;
        } else if (other != null) {
            x = other.getX();
            y = other.getY() + 24;
            w = other.getWidth();
        } else if (y + 20 > screen.height) {
            x = y = 4;
            w = 98;
        }
        Screens.getWidgets(screen).add(Button.builder(Component.translatable("paintedvoid.pause_button"), b -> client.gui.setScreen(new OptionsScreen(screen))).bounds(x, y, w, 20).build());
    }
}
