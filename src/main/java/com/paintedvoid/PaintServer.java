package com.paintedvoid;

import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.LevelResource;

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

    /** Ids that changed since Minecraft 1.21.5, so paintings from older worlds still find their block. */
    private static final Map<Identifier, Identifier> RENAMED = Map.of(
            Identifier.withDefaultNamespace("chain"), Identifier.withDefaultNamespace("iron_chain"));

    private final MinecraftServer server;
    private final Path dir;
    private final Map<Identifier, int[]> paints = new LinkedHashMap<>();
    private final Map<Identifier, String> painters = new HashMap<>();
    /** Who has the painter open for something right now. What's only queued isn't reserved, so anyone else can paint it. */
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
        this.dir = server.getWorldPath(LevelResource.ROOT).resolve("paintedvoid");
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
        return parseKey(base.substring(0, i) + ":" + base.substring(i + 2).replace('~', '/'));
    }

    private static Identifier parseKey(String s) {
        Identifier key = Identifier.tryParse(s);
        return key == null ? null : RENAMED.getOrDefault(key, key);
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
                        Identifier k = parseKey(line.substring(0, t));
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

    /** Players without the mod (and the fake players of other mods) can't paint, so nobody should have to wait for them. */
    private static boolean hasMod(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, Payloads.OpenPainter.ID);
    }

    public void onJoin(ServerPlayer player) {
        if (!hasMod(player)) return;
        for (var e : paints.entrySet()) {
            ServerPlayNetworking.send(player, new Payloads.SyncPaint(e.getKey(), e.getValue(),
                    painters.getOrDefault(e.getKey(), "")));
        }
    }

    public void onLeave(ServerPlayer player) {
        UUID id = player.getUUID();
        reservedBy.values().removeIf(id::equals);
        queues.remove(id);
        active.remove(id);
        snoozedUntil.remove(id);
        skippedLiquids.remove(id);
    }

    /** Ask this player to paint the given key (if nobody has yet). */
    public void request(ServerPlayer player, Identifier key, boolean fromPickup) {
        request(player, key, fromPickup, false);
    }

    private void request(ServerPlayer player, Identifier key, boolean fromPickup, boolean fromTouch) {
        if (key == null || isPainted(key) || !isValid(key) || !hasMod(player)) return;
        UUID id = player.getUUID();
        if (fromTouch) {
            if (skippedLiquids.getOrDefault(id, Set.of()).contains(key)) return;
        } else if (fromPickup) {
            Map<Identifier, Long> sn = snoozedUntil.get(id);
            if (sn != null && sn.getOrDefault(key, 0L) > System.currentTimeMillis()) return;
        }
        UUID owner = reservedBy.get(key);
        if (owner != null) {
            if (!owner.equals(id) && !fromPickup) tellBusy(player, key, owner);
            return;
        }
        Deque<Identifier> q = queues.computeIfAbsent(id, k -> new ArrayDeque<>());
        if (!q.contains(key)) q.add(key);
        if (!active.containsKey(id)) openNext(player);
    }

    private void tellBusy(ServerPlayer player, Identifier key, UUID owner) {
        ServerPlayer other = server.getPlayerList().getPlayer(owner);
        String who = other != null ? other.getName().getString() : "someone";
        player.sendOverlayMessage(Component.literal(who + " is painting ").append(PaintKeys.displayName(key))
                .append(" right now!").withStyle(ChatFormatting.GRAY));
    }

    /** The re-paint key: open the painter for something already painted, or ask to paint it if nobody has yet. */
    public void onRepaint(ServerPlayer player, Identifier key) {
        if (key == null || !isValid(key) || !hasMod(player)) return;
        if (!isPainted(key)) {
            request(player, key, false);
            return;
        }
        UUID id = player.getUUID();
        UUID owner = reservedBy.get(key);
        if (owner != null && !owner.equals(id)) {
            tellBusy(player, key, owner);
            return;
        }
        // only one painter open at a time
        if (active.containsKey(id) && !key.equals(active.get(id))) return;
        reservedBy.put(key, id);
        active.put(id, key);
        ServerPlayNetworking.send(player, new Payloads.OpenPainter(key));
    }

    private void openNext(ServerPlayer player) {
        UUID id = player.getUUID();
        Deque<Identifier> q = queues.get(id);
        while (q != null && !q.isEmpty()) {
            Identifier next = q.poll();
            // someone else may have painted it while it was queued, or be painting it right now
            if (isPainted(next) || reservedBy.containsKey(next)) continue;
            reservedBy.put(next, id);
            active.put(id, next);
            ServerPlayNetworking.send(player, new Payloads.OpenPainter(next));
            return;
        }
        active.remove(id);
    }

    public void onSubmit(ServerPlayer player, Identifier key, int[] px) {
        UUID id = player.getUUID();
        if (!key.equals(active.get(id))) return; // not yours to paint
        active.remove(id);
        reservedBy.remove(key);
        if (px.length == PaintKeys.pixels(key)) {
            int[] copy = px.clone();
            String name = player.getName().getString();
            paints.put(key, copy);
            painters.put(key, name);
            save(key, copy, name);
            Payloads.SyncPaint msg = new Payloads.SyncPaint(key, copy, name);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (hasMod(p)) ServerPlayNetworking.send(p, msg);
            }
            server.getPlayerList().broadcastSystemMessage(Component.literal(name + " painted ").withStyle(ChatFormatting.YELLOW)
                    .append(PaintKeys.displayName(key).copy().withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("!").withStyle(ChatFormatting.YELLOW)), false);
        }
        openNext(player);
    }

    public void onCancel(ServerPlayer player, Identifier key) {
        UUID id = player.getUUID();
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
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.isEmpty()) continue;
                if (s.is(Items.WATER_BUCKET)) request(p, PaintKeys.of(Fluids.WATER.defaultFluidState().createLegacyBlock().getBlock()), true);
                if (s.is(Items.LAVA_BUCKET)) request(p, PaintKeys.of(Fluids.LAVA.defaultFluidState().createLegacyBlock().getBlock()), true);
                request(p, PaintKeys.of(s.getItem()), true);
            }
        }
    }

    /** Called a few times a second: is anyone wearing armour whose worn look nobody has painted yet? */
    public void scanArmor() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            for (EquipmentSlot slot : EquipmentSlot.VALUES) {
                if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
                request(p, PaintKeys.armorOf(p.getItemBySlot(slot)), true);
            }
        }
    }

    /** Called a few times a second: is anyone touching a liquid nobody has painted yet? */
    public void scanLiquids() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            Set<Identifier> touching = new HashSet<>();
            var box = p.getBoundingBox().inflate(0.05);
            var level = p.level();
            for (BlockPos pos : BlockPos.betweenClosed(
                    (int) Math.floor(box.minX), (int) Math.floor(box.minY), (int) Math.floor(box.minZ),
                    (int) Math.floor(box.maxX), (int) Math.floor(box.maxY), (int) Math.floor(box.maxZ))) {
                var fluid = level.getFluidState(pos);
                if (fluid.isEmpty()) continue;
                // only if the liquid actually reaches the player (not just the empty top of a shallow block)
                double top = pos.getY() + fluid.getHeight(level, pos);
                if (top < box.minY) continue;
                Identifier key = PaintKeys.of(fluid.createLegacyBlock().getBlock());
                touching.add(key);
                request(p, key, true, true);
            }
            // got out of a liquid you skipped? next time you touch it, it asks again
            Set<Identifier> skipped = skippedLiquids.get(p.getUUID());
            if (skipped != null) skipped.retainAll(touching);
        }
    }

    public int count() { return paints.size(); }

    public int total() {
        if (validKeys == null) validKeys = PaintKeys.allKeys();
        return validKeys.size();
    }
}
