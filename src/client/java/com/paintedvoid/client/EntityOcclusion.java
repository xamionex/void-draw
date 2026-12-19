package com.paintedvoid.client;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;

/**
 * Clear (unpainted) blocks are invisible, so without this you could see every mob in the caves
 * below you. A mob is drawn only if at least one line from the camera to some part of it would
 * not pass through a solid block in normal Minecraft. Painted blocks are drawn, so they already
 * hide what's behind them the normal way and are skipped here.
 */
public final class EntityOcclusion {
    private EntityOcclusion() {}

    private static final int MAX_STEPS = 1024;
    private static final BlockPos.Mutable POS = new BlockPos.Mutable();

    public static boolean canSee(Entity entity, double camX, double camY, double camZ) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        if (world == null) return true;
        Entity cam = client.getCameraEntity();
        if (cam != null && (entity == cam || entity.hasPassengerDeep(cam) || cam.hasPassengerDeep(entity))) return true;
        if (client.hasOutline(entity)) return true; // glowing mobs show through walls in vanilla too

        Box b = entity.getBoundingBox();
        double cx = (b.minX + b.maxX) / 2, cy = (b.minY + b.maxY) / 2, cz = (b.minZ + b.maxZ) / 2;
        if (clear(world, camX, camY, camZ, cx, cy, cz)) return true;
        if (clear(world, camX, camY, camZ, cx, b.maxY - 0.05, cz)) return true; // head
        double ix = b.getLengthX() * 0.45, iy = b.getLengthY() * 0.45, iz = b.getLengthZ() * 0.45;
        for (int i = 0; i < 8; i++) {
            double px = cx + ((i & 1) == 0 ? -ix : ix);
            double py = cy + ((i & 2) == 0 ? -iy : iy);
            double pz = cz + ((i & 4) == 0 ? -iz : iz);
            if (clear(world, camX, camY, camZ, px, py, pz)) return true;
        }
        return false;
    }

    private static boolean blocks(ClientWorld world, int x, int y, int z) {
        BlockState s = world.getBlockState(POS.set(x, y, z));
        return s.isOpaqueFullCube() && !PaintFlag.painted(s.getBlock());
    }

    /** Walks the blocks on the line between two points (skipping the one the camera is in). */
    private static boolean clear(ClientWorld world, double x0, double y0, double z0, double x1, double y1, double z1) {
        int x = MathHelper.floor(x0), y = MathHelper.floor(y0), z = MathHelper.floor(z0);
        int ex = MathHelper.floor(x1), ey = MathHelper.floor(y1), ez = MathHelper.floor(z1);
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double tdx = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx);
        double tdy = dy == 0 ? Double.MAX_VALUE : Math.abs(1 / dy);
        double tdz = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double tx = dx == 0 ? Double.MAX_VALUE : (dx > 0 ? (x + 1 - x0) : (x0 - x)) * tdx;
        double ty = dy == 0 ? Double.MAX_VALUE : (dy > 0 ? (y + 1 - y0) : (y0 - y)) * tdy;
        double tz = dz == 0 ? Double.MAX_VALUE : (dz > 0 ? (z + 1 - z0) : (z0 - z)) * tdz;
        for (int i = 0; i < MAX_STEPS; i++) {
            if (x == ex && y == ey && z == ez) return true;
            if (tx < ty && tx < tz) { x += sx; tx += tdx; }
            else if (ty < tz) { y += sy; ty += tdy; }
            else { z += sz; tz += tdz; }
            if (x == ex && y == ey && z == ez) return true; // the mob's own block doesn't hide it
            if (blocks(world, x, y, z)) return false;
        }
        return true;
    }
}
