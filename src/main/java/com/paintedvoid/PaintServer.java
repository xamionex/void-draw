package com.paintedvoid;

import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Server side: who paints what, saving paintings, and telling everyone about them. */
public final class PaintServer {
    /** After closing the painter without finishing, inventory pickups won't re-open it for this long. */
    private static final long SNOOZE_MS = 60_000;

    private final MinecraftServer server;
    private final Path dir;
    private final Map<Identifier, int[]> paints = new LinkedHashMap<>();
    private final Map<Identifier, String> painters = new HashMap<>();
    private final Map<Identifier, UUID> reservedBy = new HashMap<>();
    private final Map<UUID, Deque<Identifier>> queues = new HashMap<>();
    private final Map<UUID, Identifier> active = new HashMap<>();
    /** Things a player skipped (Esc / Later): picked-up items won't ask again until this time. */
    private final Map<UUID, Map<Identifier, Long>> snoozedUntil = new HashMap<>();
    /** Liquids a player skipped while standing in them: asks again once they've got out and back in. */
    private final Map<UUID, Set<Identifier>> skippedLiquids = new HashMap<>();
    private Set<Identifier> validKeys;

    public PaintServer(MinecraftServer server) {
        this.server = server;
        this.dir = server.getSavePath(WorldSavePath.ROOT).resolve("paintedvoid");
        load();
    }

    // ---------------------------------------------------------------- storage

    private static String fileName(Identifier key) {
        return key.getNamespace() + "__" + key.getPath().replace('/', '~') + ".png";
    }

    private static Identifier keyFromFile(String name) {
        String base = name.substring(0, name.length() - 4);
        int i = base.indexOf("__");
        if (i < 0) return null;
        return Identifier.tryParse(base.substring(0, i) + ":" + base.substring(i + 2).replace('~', '/'));
    }

    private void load() {
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String n = p.getFileName().toString();
                if (!n.endsWith(".png")) continue;
                Identifier key = keyFromFile(n);
                if (key == null) continue;
                try {
                    BufferedImage img = ImageIO.read(p.toFile());
                    if (img == null) continue;
                    int w = PaintKeys.imageWidth(key), h = PaintKeys.imageHeight(key);
                    int[] px;
                    if (img.getWidth() == w && img.getHeight() == h) {
                        px = PaintKeys.fromImage(key, img.getRGB(0, 0, w, h, null, 0, w));
                    } else if (!PaintKeys.isShapeKey(key) && img.getWidth() == PaintKeys.SIZE && img.getHeight() == PaintKeys.SIZE) {
                        // older single-texture painting: use it on every face
                        int[] one = img.getRGB(0, 0, PaintKeys.SIZE, PaintKeys.SIZE, null, 0, PaintKeys.SIZE);
                        px = new int[PaintKeys.pixels(key)];
                        for (int f = 0; f < PaintKeys.faces(key); f++) System.arraycopy(one, 0, px, f * PaintKeys.PIXELS, PaintKeys.PIXELS);
                    } else {
                        // e.g. armour painted flat in 1.4.0: it gets painted again, in 3D this time
                        PaintedVoid.LOGGER.info("Void Draw: {} was painted in an older format; it can be painted again", key);
                        continue;
                    }
                    paints.put(key, px);
                } catch (IOException e) {
                    PaintedVoid.LOGGER.warn("Could not read painting {}", p, e);
                }
            }
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not list paintings in {}", dir, e);
        }
        try {
            Path meta = dir.resolve("painters.txt");
            if (Files.exists(meta)) {
                for (String line : Files.readAllLines(meta)) {
                    int t = line.indexOf('\t');
                    if (t > 0) {
                        Identifier k = Identifier.tryParse(line.substring(0, t));
                        if (k != null) painters.put(k, line.substring(t + 1));
                    }
                }
            }
        } catch (IOException ignored) {}
        PaintedVoid.LOGGER.info("Void Draw: loaded {} paintings", paints.size());
    }

    private void save(Identifier key, int[] px, String painter) {
        try {
            Files.createDirectories(dir);
            int w = PaintKeys.imageWidth(key), h = PaintKeys.imageHeight(key);
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, w, h, PaintKeys.toImage(key, px), 0, w);
            ImageIO.write(img, "png", dir.resolve(fileName(key)).toFile());
            Files.writeString(dir.resolve("painters.txt"), key + "\t" + painter + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not save painting {}", key, e);
        }
    }

    public boolean isPainted(Identifier key) {
        return paints.containsKey(key);
    }

    private boolean isValid(Identifier key) {
        if (validKeys == null) validKeys = PaintKeys.allKeys();
        return validKeys.contains(key);
    }

    // ---------------------------------------------------------------- flow

    public void onJoin(ServerPlayerEntity player) {
        for (var e : paints.entrySet()) {
            ServerPlayNetworking.send(player, new Payloads.SyncPaint(e.getKey(), e.getValue(),
                    painters.getOrDefault(e.getKey(), "")));
        }
    }

    public void onLeave(ServerPlayerEntity player) {
        UUID id = player.getUuid();
        reservedBy.values().removeIf(id::equals);
        queues.remove(id);
        active.remove(id);
        snoozedUntil.remove(id);
        skippedLiquids.remove(id);
    }

    /** Ask this player to paint the given key (if nobody has yet). */
    public void request(ServerPlayerEntity player, Identifier key, boolean fromPickup) {
        request(player, key, fromPickup, false);
    }

    private void request(ServerPlayerEntity player, Identifier key, boolean fromPickup, boolean fromTouch) {
        if (key == null || isPainted(key) || !isValid(key)) return;
        UUID id = player.getUuid();
        if (fromTouch) {
            if (skippedLiquids.getOrDefault(id, Set.of()).contains(key)) return;
        } else if (fromPickup) {
            Map<Identifier, Long> sn = snoozedUntil.get(id);
            if (sn != null && sn.getOrDefault(key, 0L) > System.currentTimeMillis()) return;
        }
        UUID owner = reservedBy.get(key);
        if (owner != null) {
            if (!owner.equals(id) && !fromPickup) {
                ServerPlayerEntity other = server.getPlayerManager().getPlayer(owner);
                String who = other != null ? other.getName().getString() : "someone";
                player.sendMessage(Text.literal(who + " is painting ").append(PaintKeys.displayName(key))
                        .append(" right now!").formatted(Formatting.GRAY), true);
            }
            return;
        }
        reservedBy.put(key, id);
        queues.computeIfAbsent(id, k -> new ArrayDeque<>()).add(key);
        if (!active.containsKey(id)) openNext(player);
    }

    private void openNext(ServerPlayerEntity player) {
        UUID id = player.getUuid();
        Deque<Identifier> q = queues.get(id);
        while (q != null && !q.isEmpty()) {
            Identifier next = q.poll();
            if (isPainted(next)) { reservedBy.remove(next); continue; }
            active.put(id, next);
            ServerPlayNetworking.send(player, new Payloads.OpenPainter(next));
            return;
        }
        active.remove(id);
    }

    public void onSubmit(ServerPlayerEntity player, Identifier key, int[] px) {
        UUID id = player.getUuid();
        if (!key.equals(active.get(id))) return; // not yours to paint
        active.remove(id);
        reservedBy.remove(key);
        if (px.length == PaintKeys.pixels(key) && !isPainted(key)) {
            int[] copy = px.clone();
            String name = player.getName().getString();
            paints.put(key, copy);
            painters.put(key, name);
            save(key, copy, name);
            Payloads.SyncPaint msg = new Payloads.SyncPaint(key, copy, name);
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                ServerPlayNetworking.send(p, msg);
            }
            server.getPlayerManager().broadcast(Text.literal(name + " painted ").formatted(Formatting.YELLOW)
                    .append(PaintKeys.displayName(key).copy().formatted(Formatting.GOLD))
                    .append(Text.literal("!").formatted(Formatting.YELLOW)), false);
        }
        openNext(player);
    }

    public void onCancel(ServerPlayerEntity player, Identifier key) {
        UUID id = player.getUuid();
        if (!key.equals(active.get(id))) return;
        // Closing the painter = "later": drop everything queued for this player, and don't ask about
        // those again straight away. Only those things, and only for this player: anything else, or
        // anyone else, can still open the painter. Breaking a block always asks.
        long until = System.currentTimeMillis() + SNOOZE_MS;
        List<Identifier> skipped = new ArrayList<>();
        skipped.add(key);
        Deque<Identifier> q = queues.remove(id);
        if (q != null) skipped.addAll(q);
        active.remove(id);
        reservedBy.values().removeIf(id::equals);
        Map<Identifier, Long> sn = snoozedUntil.computeIfAbsent(id, k -> new HashMap<>());
        sn.values().removeIf(t -> t < System.currentTimeMillis());
        for (Identifier k : skipped) {
            sn.put(k, until);
            if (PaintKeys.isLiquid(k)) skippedLiquids.computeIfAbsent(id, x -> new HashSet<>()).add(k);
        }
    }

    /** Called every second: anything new in your inventory that nobody has painted yet? */
    public void scanInventories() {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (p.isSpectator()) continue;
            var inv = p.getInventory();
            for (int i = 0; i < inv.size(); i++) {
                ItemStack s = inv.getStack(i);
                if (s.isEmpty()) continue;
                if (s.isOf(Items.WATER_BUCKET)) request(p, PaintKeys.of(Fluids.WATER.getDefaultState().getBlockState().getBlock()), true);
                if (s.isOf(Items.LAVA_BUCKET)) request(p, PaintKeys.of(Fluids.LAVA.getDefaultState().getBlockState().getBlock()), true);
                request(p, PaintKeys.of(s.getItem()), true);
            }
        }
    }

    /** Called a few times a second: is anyone wearing armour whose worn look nobody has painted yet? */
    public void scanArmor() {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (p.isSpectator()) continue;
            for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) {
                if (slot.getType() != net.minecraft.entity.EquipmentSlot.Type.HUMANOID_ARMOR) continue;
                request(p, PaintKeys.armorOf(p.getEquippedStack(slot)), true);
            }
        }
    }

    /** Called a few times a second: is anyone touching a liquid nobody has painted yet? */
    public void scanLiquids() {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (p.isSpectator()) continue;
            Set<Identifier> touching = new HashSet<>();
            var box = p.getBoundingBox().expand(0.05);
            var world = p.getServerWorld();
            for (net.minecraft.util.math.BlockPos pos : net.minecraft.util.math.BlockPos.iterate(
                    (int) Math.floor(box.minX), (int) Math.floor(box.minY), (int) Math.floor(box.minZ),
                    (int) Math.floor(box.maxX), (int) Math.floor(box.maxY), (int) Math.floor(box.maxZ))) {
                var fluid = world.getFluidState(pos);
                if (fluid.isEmpty()) continue;
                // only if the liquid actually reaches the player (not just the empty top of a shallow block)
                double top = pos.getY() + fluid.getHeight(world, pos);
                if (top < box.minY) continue;
                Identifier key = PaintKeys.of(fluid.getBlockState().getBlock());
                touching.add(key);
                request(p, key, true, true);
            }
            // got out of a liquid you skipped? next time you touch it, it asks again
            Set<Identifier> skipped = skippedLiquids.get(p.getUuid());
            if (skipped != null) skipped.retainAll(touching);
        }
    }

    public int count() { return paints.size(); }

    public int total() {
        if (validKeys == null) validKeys = PaintKeys.allKeys();
        return validKeys.size();
    }
}
