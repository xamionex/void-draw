package com.paintedvoid;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.paintedvoid.net.Payloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PaintedVoid implements ModInitializer {
    public static final String MOD_ID = "paintedvoid";
    public static final Logger LOGGER = LoggerFactory.getLogger("Void Paint");

    private static PaintServer paintServer;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(Payloads.OpenPainter.ID, Payloads.OpenPainter.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.SyncPaint.ID, Payloads.SyncPaint.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.Options.ID, Payloads.Options.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.Percentages.ID, Payloads.Percentages.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.PlayerBusy.ID, Payloads.PlayerBusy.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.Imports.ID, Payloads.Imports.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.ImportDone.ID, Payloads.ImportDone.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.Halves.ID, Payloads.Halves.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.ArmorPieces.ID, Payloads.ArmorPieces.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.Halves.ID, Payloads.Halves.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.ArmorPieces.ID, Payloads.ArmorPieces.CODEC);
        PayloadTypeRegistry.serverboundPlay().registerLarge(Payloads.SubmitPaint.ID, Payloads.SubmitPaint.CODEC, Payloads.MAX_BYTES);
        PayloadTypeRegistry.serverboundPlay().registerLarge(Payloads.SubmitLayer.ID, Payloads.SubmitLayer.CODEC, Payloads.MAX_BYTES);
        PayloadTypeRegistry.serverboundPlay().registerLarge(Payloads.SubmitEffects.ID, Payloads.SubmitEffects.CODEC, Payloads.MAX_EFFECT_BYTES + 1024);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.SyncEffects.ID, Payloads.SyncEffects.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.MobLayers.ID, Payloads.MobLayers.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.PaintMob.ID, Payloads.PaintMob.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.Busy.ID, Payloads.Busy.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.FindImports.ID, Payloads.FindImports.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.RunImport.ID, Payloads.RunImport.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.SetOption.ID, Payloads.SetOption.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.SetNamedOption.ID, Payloads.SetNamedOption.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.SetPercentage.ID, Payloads.SetPercentage.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.Repaint.ID, Payloads.Repaint.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.CancelPaint.ID, Payloads.CancelPaint.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.PassPaint.ID, Payloads.PassPaint.CODEC);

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

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            return paintServer == null || !(player instanceof ServerPlayer sp) || paintServer.onAttack(sp, entity) ? InteractionResult.PASS : InteractionResult.FAIL;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> paintServer == null || paintServer.onDamage(entity, source));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (paintServer == null) return;
            paintServer.continueImport();
            if (server.getTickCount() % 20 == 0) paintServer.scanInventories();
            if (server.getTickCount() % 4 == 0) paintServer.scanLiquids();
            if (server.getTickCount() % 4 == 2) paintServer.scanArmor();
        });

        ServerPlayNetworking.registerGlobalReceiver(Payloads.Halves.ID, (payload, ctx) -> {});
        ServerPlayNetworking.registerGlobalReceiver(Payloads.ArmorPieces.ID, (payload, ctx) -> {});
        ServerPlayNetworking.registerGlobalReceiver(Payloads.SubmitPaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onSubmit(ctx.player(), payload.key(), payload.width(), payload.pixels());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.SubmitLayer.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onSubmitLayer(ctx.player(), payload.key(), payload.width(), payload.pixels());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.SubmitEffects.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onSubmitEffects(ctx.player(), payload.key(), payload.data());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Repaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onRepaint(ctx.player(), payload.key());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.CancelPaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onCancel(ctx.player(), payload.key(), payload.impossible());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.PassPaint.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onPass(ctx.player(), payload.key());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.PaintMob.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onPaintMob(ctx.player(), payload.entity(), payload.automatic());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Busy.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onBusy(ctx.player(), payload.busy());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.FindImports.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onFindImports(ctx.player());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.RunImport.ID, (payload, ctx) -> {
            if (paintServer != null) paintServer.onImport(ctx.player(), payload.world());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.SetNamedOption.ID, (payload, ctx) -> {
            if (paintServer == null || !paintServer.canChangeOptions(ctx.player())) return;
            for (PaintOption o : PaintOption.values()) if (o.id().equals(payload.option())) paintServer.setOption(o, payload.value());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.SetPercentage.ID, (payload, ctx) -> {
            if (paintServer == null || !paintServer.canChangeOptions(ctx.player())) return;
            for (PaintOption o : PaintOption.values()) if (o.id().equals(payload.option())) paintServer.setPercentage(o, payload.value());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.SetOption.ID, (payload, ctx) -> {
            if (paintServer != null && paintServer.canChangeOptions(ctx.player())) paintServer.setOption(payload.option(), payload.value());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> dispatcher.register(command()));
    }

    private static String describe(PaintOption o) {
        return !paintServer.is(o) ? "off" : o.isPercent ? paintServer.percentage(o) + "%" : "on";
    }

    /** /paintedvoid shows the progress, /paintedvoid option shows or changes an option. */
    private static LiteralArgumentBuilder<CommandSourceStack> command() {
        var option = Commands.literal("option");
        for (PaintOption o : PaintOption.values()) {
            ArgumentType<?> type = o.isPercent ? IntegerArgument.integer(0, 100) : BooleanArgument.bool();
            option.then(Commands.literal(o.id()).executes(ctx -> {
                if (paintServer == null) return 0;
                String value = describe(o);
                ctx.getSource().sendSuccess(() -> Component.literal(o.id() + " is " + value), false);
                return o.isPercent ? paintServer.percentage(o) : paintServer.is(o) ? 1 : 0;
            }).then(Commands.argument("value", type).executes(ctx -> {
                if (paintServer == null) return 0;
                // not in requires(), which can't check for the host of a world without cheats
                ServerPlayer player = ctx.getSource().getPlayer();
                if (player != null ? !paintServer.canChangeOptions(player) : !ctx.getSource().permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                    ctx.getSource().sendFailure(Component.literal("Only the host and operators can change these."));
                    return 0;
                }
                if (o.isPercent) paintServer.setPercentage(o, IntegerArgument.getInteger(ctx, "value"));
                else paintServer.setOption(o, BooleanArgument.getBool(ctx, "value"));
                String value = describe(o);
                ctx.getSource().sendSuccess(() -> Component.literal(o.id() + " is now " + value), true);
                return 1;
            })));
        }
        return Commands.literal("paintedvoid").executes(ctx -> {
            if (paintServer == null) return 0;
            int n = paintServer.count(), t = paintServer.total(), mobs = paintServer.mobCount();
            ctx.getSource().sendSuccess(() -> Component.literal("Painted " + n + " / " + t + " things so far (" + (100 * n / Math.max(1, t)) + "%)"
                    + (mobs > 0 ? " and " + mobs + " kinds of mobs" : "")), false);
            return n;
        }).then(option);
    }

    /** Mobs that are being painted hold still (see ServerLevelMixin). */
    public static boolean isPosing(Entity entity) {
        return paintServer != null && paintServer.isPosing(entity);
    }

    /** A player broke a block. There isn't an event for all of them, see ServerPlayerGameModeMixin. */
    public static void onBlockBroken(ServerPlayer player, BlockState state) {
        if (paintServer != null) paintServer.request(player, PaintKeys.of(state), false);
    }
}
