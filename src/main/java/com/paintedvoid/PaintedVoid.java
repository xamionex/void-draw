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
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PaintedVoid implements ModInitializer {
    public static final String MOD_ID = "paintedvoid";
    public static final Logger LOGGER = LoggerFactory.getLogger("Void Draw");

    private static PaintServer paintServer;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(Payloads.OpenPainter.ID, Payloads.OpenPainter.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.SyncPaint.ID, Payloads.SyncPaint.CODEC);
        PayloadTypeRegistry.playC2S().register(Payloads.SubmitPaint.ID, Payloads.SubmitPaint.CODEC);
        PayloadTypeRegistry.playC2S().register(Payloads.CancelPaint.ID, Payloads.CancelPaint.CODEC);

        ServerLifecycleEvents.SERVER_STARTED.register(server -> paintServer = new PaintServer(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> paintServer = null);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (paintServer != null) paintServer.onJoin(handler.getPlayer());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (paintServer != null) paintServer.onLeave(handler.getPlayer());
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (paintServer != null && player instanceof ServerPlayerEntity sp) {
                paintServer.request(sp, PaintKeys.of(state.getBlock()), false);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (paintServer == null) return;
            if (server.getTicks() % 20 == 0) paintServer.scanInventories();
            if (server.getTicks() % 4 == 0) paintServer.scanLiquids();
            if (server.getTicks() % 4 == 2) paintServer.scanArmor();
        });

        ServerPlayNetworking.registerGlobalReceiver(Payloads.SubmitPaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onSubmit(ctx.player(), payload.key(), payload.pixels());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.CancelPaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onCancel(ctx.player(), payload.key());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) ->
                dispatcher.register(CommandManager.literal("paintedvoid").executes(ctx -> {
                    if (paintServer == null) return 0;
                    int n = paintServer.count(), t = paintServer.total();
                    ctx.getSource().sendFeedback(() -> Text.literal("Painted " + n + " / " + t
                            + " things so far (" + (100 * n / Math.max(1, t)) + "%)"), false);
                    return n;
                })));
    }
}
