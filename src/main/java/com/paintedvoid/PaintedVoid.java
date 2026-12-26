package com.paintedvoid;

import com.paintedvoid.net.Payloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PaintedVoid implements ModInitializer {
    public static final String MOD_ID = "paintedvoid";
    public static final Logger LOGGER = LoggerFactory.getLogger("Void Draw");

    private static PaintServer paintServer;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(Payloads.OpenPainter.ID, Payloads.OpenPainter.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.SyncPaint.ID, Payloads.SyncPaint.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.SubmitPaint.ID, Payloads.SubmitPaint.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.Repaint.ID, Payloads.Repaint.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.CancelPaint.ID, Payloads.CancelPaint.CODEC);

        ServerLifecycleEvents.SERVER_STARTED.register(server -> paintServer = new PaintServer(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> paintServer = null);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (paintServer != null) paintServer.onJoin(handler.getPlayer());
        });
        // this one comes in on a network thread, while the server may still be handing out things to paint
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> {
            if (paintServer != null) paintServer.onLeave(handler.getPlayer());
        }));

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer sp) onBlockBroken(sp, state);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (paintServer == null) return;
            if (server.getTickCount() % 20 == 0) paintServer.scanInventories();
            if (server.getTickCount() % 4 == 0) paintServer.scanLiquids();
            if (server.getTickCount() % 4 == 2) paintServer.scanArmor();
        });

        ServerPlayNetworking.registerGlobalReceiver(Payloads.SubmitPaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onSubmit(ctx.player(), payload.key(), payload.pixels());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Repaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onRepaint(ctx.player(), payload.key());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.CancelPaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onCancel(ctx.player(), payload.key());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) ->
                dispatcher.register(Commands.literal("paintedvoid").executes(ctx -> {
                    if (paintServer == null) return 0;
                    int n = paintServer.count(), t = paintServer.total();
                    ctx.getSource().sendSuccess(() -> Component.literal("Painted " + n + " / " + t
                            + " things so far (" + (100 * n / Math.max(1, t)) + "%)"), false);
                    return n;
                })));
    }

    /** A player broke a block. There isn't an event for all of them, see ServerPlayerGameModeMixin. */
    public static void onBlockBroken(ServerPlayer player, BlockState state) {
        if (paintServer != null) paintServer.request(player, PaintKeys.of(state.getBlock()), false);
    }
}
