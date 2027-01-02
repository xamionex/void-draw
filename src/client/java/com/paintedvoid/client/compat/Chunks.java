package com.paintedvoid.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;

/** The chunks around the player. */
public final class Chunks {
    private Chunks() {}

    /** Gives all of them their current look where they are. Reloading them instead would make the whole world fade in again. */
    public static void update(Minecraft client) {
        //? if >=26.2 {
        SectionPos center = SectionPos.of(client.gameRenderer.mainCamera().position());
        //?} else if >=1.21.11 {
        /*SectionPos center = SectionPos.of(client.gameRenderer.getMainCamera().position());
        *///?} else {
        /*SectionPos center = SectionPos.of(client.gameRenderer.getMainCamera().getPosition());
        *///?}
        int distance = client.options.getEffectiveRenderDistance();
        int x1 = center.x() - distance, z1 = center.z() - distance, x2 = center.x() + distance, z2 = center.z() + distance;
        //? if >=26.2 {
        client.levelExtractor.setSectionRangeDirty(x1, client.level.getMinSectionY(), z1, x2, client.level.getMaxSectionY(), z2);
        //?} else if >=1.21.2 {
        /*client.levelRenderer.setSectionRangeDirty(x1, client.level.getMinSectionY(), z1, x2, client.level.getMaxSectionY(), z2);
        *///?} else {
        /*for (int z = z1; z <= z2; z++)
            for (int x = x1; x <= x2; x++)
                for (int y = client.level.getMinSection(); y < client.level.getMaxSection(); y++) client.levelRenderer.setSectionDirty(x, y, z);
        *///?}
    }
}
