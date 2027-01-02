package com.paintedvoid.client;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Who is drawing something right now, for the label above their name. */
public final class BusyPlayers {
    public static final Component LABEL = Component.literal("<Drawing>").withStyle(ChatFormatting.YELLOW);

    private static final Set<UUID> BUSY = new HashSet<>();
    /** What the server knows about this player. */
    private static boolean reported;

    private BusyPlayers() {}

    /** @param entity the number that the game gave to a player */
    public static boolean contains(int entity) {
        if (BUSY.isEmpty() || Minecraft.getInstance().level == null) return false;
        Entity player = Minecraft.getInstance().level.getEntity(entity);
        return player != null && BUSY.contains(player.getUUID());
    }

    static void accept(Payloads.PlayerBusy p) {
        if (p.busy()) BUSY.add(p.player());
        else BUSY.remove(p.player());
    }

    static void tick(Minecraft client) {
        boolean busy = ClientCompat.screen() instanceof PaintScreen;
        if (client.player == null || busy == reported || !ClientPlayNetworking.canSend(Payloads.Busy.ID)) return;
        reported = busy;
        ClientPlayNetworking.send(new Payloads.Busy(busy));
    }

    static void clear() {
        BUSY.clear();
        reported = false;
    }
}
