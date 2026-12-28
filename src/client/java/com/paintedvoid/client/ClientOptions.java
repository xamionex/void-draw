package com.paintedvoid.client;

import com.paintedvoid.PaintOption;
import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.server.permissions.Permissions;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

/** The options that the host of this world chose. Chunks read them on other threads, so the set is replaced and never changed. */
public final class ClientOptions {
    private static volatile EnumSet<PaintOption> on = untilJoined();
    /** By name. Version 2.0.0 of the server never sends any. */
    private static Map<String, Integer> percentages = Map.of();
    private static boolean editable;

    private ClientOptions() {}

    /** What counts until the server sends its options, which it does before anything else. */
    private static EnumSet<PaintOption> untilJoined() {
        EnumSet<PaintOption> set = EnumSet.noneOf(PaintOption.class);
        for (PaintOption o : PaintOption.values()) if (o.byDefault) set.add(o);
        // servers without the mod never send any options, and nobody could paint the mobs there
        set.remove(PaintOption.DRAW_MOBS);
        return set;
    }

    public static boolean is(PaintOption option) { return on.contains(option); }

    /** 0 when it's off. */
    static int percentage(PaintOption option) { return is(option) ? percentages.getOrDefault(option.id(), PaintOption.USUAL_PERCENT) : 0; }

    /** Servers with version 2.0.0 can only turn them on and off. */
    static boolean hasPercentages() { return ClientPlayNetworking.canSend(Payloads.SetPercentage.ID); }

    /** Servers with a version before 2.0.0 don't know the newest options. */
    static boolean isKnown(PaintOption option) {
        return option.ordinal() < PaintOption.MATCH_COLORS.ordinal() || ClientPlayNetworking.canSend(Payloads.SetNamedOption.ID);
    }

    /** Players can become operators after they joined, which the game itself keeps track of. */
    public static boolean editable() {
        var player = Minecraft.getInstance().player;
        return editable || player != null && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    static void accept(Payloads.Percentages p) { percentages = p.values(); }

    static void accept(Payloads.Options options) {
        editable = options.editable();
        set(options.on());
    }

    /** Shows it straight away, because the host may only hear about it once the game isn't paused any more. */
    static void change(PaintOption option, boolean value) {
        if (ClientPlayNetworking.canSend(Payloads.SetNamedOption.ID)) ClientPlayNetworking.send(new Payloads.SetNamedOption(option.id(), value));
        else ClientPlayNetworking.send(new Payloads.SetOption(option, value));
        show(option, value);
    }

    static void change(PaintOption option, int percentage) {
        ClientPlayNetworking.send(new Payloads.SetPercentage(option.id(), percentage));
        Map<String, Integer> changed = new HashMap<>(percentages);
        changed.put(option.id(), percentage);
        percentages = changed;
        show(option, percentage > 0);
    }

    private static void show(PaintOption option, boolean value) {
        EnumSet<PaintOption> changed = EnumSet.copyOf(on);
        if (value) changed.add(option);
        else changed.remove(option);
        set(changed);
    }

    private static void set(EnumSet<PaintOption> options) {
        boolean hidden = is(PaintOption.HIDE_UNPAINTED_BLOCKS);
        on = options;
        if (hidden != is(PaintOption.HIDE_UNPAINTED_BLOCKS)) ClientPaints.onHidingChanged();
    }

    static void reset() {
        on = untilJoined();
        percentages = Map.of();
        editable = false;
    }
}
