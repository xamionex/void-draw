package com.paintedvoid.client;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What things look like where they have no painting. The order is the same as in look.glsl. */
public enum Look {
    INVISIBLE, SKY, SKY_NIGHT, VOID, END_PORTAL, MISSING, BORDER_BLUE, BORDER_RED, BORDER_GREEN, CUSTOM_1, CUSTOM_2, CUSTOM_3;

    /** What has a look of its own. The order is the same as in look.glsl. */
    public enum Kind {
        BLOCK(MISSING), ENTITY(END_PORTAL), ITEM(BORDER_BLUE);

        final Look byDefault;

        Kind(Look byDefault) { this.byDefault = byDefault; }

        String id() { return "empty_" + name().toLowerCase(Locale.ROOT); }
    }

    static final int CUSTOMS = 3;

    /** 1, 2 or 3 for the ones that the player draws, 0 for all others. */
    int custom() { return Math.max(0, ordinal() - BORDER_GREEN.ordinal()); }

    /** Does it move, or change with the time of the day? */
    public boolean isAnimated() { return this != SKY && this != VOID && this != MISSING && custom() == 0; }

    String id() { return name().toLowerCase(Locale.ROOT); }

    Component label() { return Component.translatable("options.paintedvoid.look." + id()); }

    static Look byId(String id, Look otherwise) {
        for (Look look : values()) if (look.id().equals(id)) return look;
        return otherwise;
    }
}
