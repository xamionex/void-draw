package com.paintedvoid;

import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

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
    /** How wide the paintings of mobs are. */
    private final Map<Identifier, Integer> mobWidths = new HashMap<>();
    private final EnumSet<PaintOption> options = EnumSet.noneOf(PaintOption.class);
    /** The mob that made the painter open, or will once it's next in the queue. */
    private final Map<UUID, Map<Identifier, Mob>> models = new HashMap<>();
    /** Mobs that hold still because someone is painting them. */
    private final Map<UUID, Model> posing = new HashMap<>();
    /** Mobs that a player's game can't show in the painter, for example because another mod draws them in its own way. */
    private final Map<UUID, Set<Identifier>> impossible = new HashMap<>();

    /** @param movement how the mob was moving before, because others can push it around while it holds still */
    private record Model(Mob mob, Vec3 movement) {}

    public PaintServer(MinecraftServer server) {
        this.server = server;
        this.dir = server.getWorldPath(LevelResource.ROOT).resolve("paintedvoid");
        loadOptions();
        load();
    }

    // ---------------------------------------------------------------- options

    private void loadOptions() {
        Properties saved = new Properties();
        Path file = dir.resolve("options.properties");
        if (Files.exists(file)) {
            try (var in = Files.newBufferedReader(file)) {
                saved.load(in);
            } catch (IOException | IllegalArgumentException e) {
                PaintedVoid.LOGGER.warn("Could not read {}", file, e);
            }
        }
        for (PaintOption o : PaintOption.values())
            if (Boolean.parseBoolean(saved.getProperty(o.id(), String.valueOf(o.byDefault)))) options.add(o);
    }

    public boolean is(PaintOption option) { return options.contains(option); }

    public void setOption(PaintOption option, boolean value) {
        if (is(option) == value) return;
        if (value) options.add(option);
        else options.remove(option);
        Properties saved = new Properties();
        for (PaintOption o : PaintOption.values()) saved.setProperty(o.id(), String.valueOf(is(o)));
        try {
            Files.createDirectories(dir);
            try (var out = Files.newBufferedWriter(dir.resolve("options.properties"))) {
                saved.store(out, "Void Draw options of this world");
            }
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not save the options", e);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendOptions(p);
    }

    /** Only the host of a world and operators can change the options. */
    public boolean canChangeOptions(ServerPlayer player) {
        return server.isSingleplayerOwner(player.nameAndId()) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public void sendOptions(ServerPlayer player) {
        if (hasMod(player)) ServerPlayNetworking.send(player, new Payloads.Options(EnumSet.copyOf(options), canChangeOptions(player)));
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
                    if (PaintKeys.isMobKey(key)) {
                        int mw = img.getWidth(), mh = img.getHeight();
                        if (!PaintKeys.isRightSize(key, mw * mh, mw)) continue;
                        paints.put(key, img.getRGB(0, 0, mw, mh, null, 0, mw));
                        mobWidths.put(key, mw);
                        continue;
                    }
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
                        if (k == null) continue;
                        painters.put(k, line.substring(t + 1));
                        // the file has them in the order they were painted, unlike the folder
                        int[] px = paints.remove(k);
                        if (px != null) paints.put(k, px);
                    }
                }
            }
        } catch (IOException ignored) {}
        PaintedVoid.LOGGER.info("Void Draw: loaded {} paintings", paints.size());
    }

    private void save(Identifier key, int[] px, String painter) {
        try {
            Files.createDirectories(dir);
            boolean mob = PaintKeys.isMobKey(key);
            int w = mob ? mobWidths.get(key) : PaintKeys.imageWidth(key), h = mob ? px.length / w : PaintKeys.imageHeight(key);
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, w, h, mob ? px : PaintKeys.toImage(key, px), 0, w);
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
        sendOptions(player);
        for (var e : paints.entrySet()) {
            ServerPlayNetworking.send(player, new Payloads.SyncPaint(e.getKey(), mobWidths.getOrDefault(e.getKey(), 0), e.getValue(),
                    painters.getOrDefault(e.getKey(), "")));
        }
    }

    public void onLeave(ServerPlayer player) {
        UUID id = player.getUUID();
        reservedBy.values().removeIf(id::equals);
        queues.remove(id);
        stopPainting(id);
        models.remove(id);
        impossible.remove(id);
        snoozedUntil.remove(id);
        skippedLiquids.remove(id);
    }

    /** Ask this player to paint the given key (if nobody has yet). */
    public void request(ServerPlayer player, Identifier key, boolean fromPickup) {
        request(player, key, fromPickup, false);
    }

    private void request(ServerPlayer player, Identifier key, boolean fromPickup, boolean fromTouch) {
        if (key == null || isPainted(key) || !(PaintKeys.isMobKey(key) || isValid(key)) || !hasMod(player)) return;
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
        if (key == null || !(PaintKeys.isMobKey(key) || isValid(key)) || !hasMod(player)) return;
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
        open(player, key);
    }

    private void open(ServerPlayer player, Identifier key) {
        UUID id = player.getUUID();
        stopPainting(id);
        reservedBy.put(key, id);
        active.put(id, key);
        Mob mob = PaintKeys.isMobKey(key) ? models.getOrDefault(id, Map.of()).get(key) : null;
        if (mob != null && mob.isAlive()) {
            posing.put(id, new Model(mob, mob.getDeltaMovement()));
            if (mob instanceof Creeper creeper) creeper.setSwellDir(-1); // or it keeps swelling on everyone's screen
        }
        ServerPlayNetworking.send(player, new Payloads.OpenPainter(key, mob == null ? -1 : mob.getId()));
    }

    private void stopPainting(UUID id) {
        active.remove(id);
        Model model = posing.remove(id);
        if (model != null) model.mob.setDeltaMovement(model.movement);
    }

    // ---------------------------------------------------------------- mobs

    /** Asks to paint this mob if nobody has yet. With the re-paint key it opens for painted ones too. */
    private void requestMob(ServerPlayer player, Mob mob, boolean byKey) {
        if (!is(PaintOption.DRAW_MOBS) || player.isSpectator()) return;
        Identifier key = PaintKeys.of(mob);
        UUID id = player.getUUID();
        if (key == null || impossible.getOrDefault(id, Set.of()).contains(key)) return;
        if (!key.equals(active.get(id))) models.computeIfAbsent(id, k -> new HashMap<>()).put(key, mob);
        if (byKey) onRepaint(player, key);
        else request(player, key, true);
    }

    /** A player looks at a mob, either for the first time or while pressing the re-paint key. */
    public void onPaintMob(ServerPlayer player, int entity, boolean automatic) {
        // a bit further than anyone can reach, because the mob may have moved since
        if (player.level().getEntity(entity) instanceof Mob mob && mob.isAlive() && player.isWithinEntityInteractionRange(mob, 3))
            requestMob(player, mob, !automatic);
    }

    public void onAttack(ServerPlayer player, Entity target) {
        if (target instanceof Mob mob) requestMob(player, mob, false);
    }

    /** Is someone painting this mob, or one that rides with it? */
    public boolean isPosing(Entity entity) {
        if (posing.isEmpty()) return false;
        for (Model m : posing.values()) if (m.mob.isAlive() && m.mob.getRootVehicle() == entity.getRootVehicle()) return true;
        return false;
    }

    /** Opens the painter when a player and a mob hurt each other. @return whether the damage counts */
    public boolean onDamage(LivingEntity victim, DamageSource source) {
        Entity attacker = source.getEntity();
        if (victim instanceof Mob mob && attacker instanceof ServerPlayer player) requestMob(player, mob, false);
        if (victim instanceof ServerPlayer player && attacker instanceof Mob mob) requestMob(player, mob, false);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true; // the void and /kill
        if (attacker instanceof Mob && isPosing(attacker)) return false;
        if (victim instanceof Mob) return !(is(PaintOption.INVULNERABLE_MOBS) && isPosing(victim));
        return !(victim instanceof ServerPlayer && is(PaintOption.INVULNERABLE_WHILE_DRAWING) && active.containsKey(victim.getUUID()));
    }

    // ---------------------------------------------------------------- finishing

    private void openNext(ServerPlayer player) {
        UUID id = player.getUUID();
        Deque<Identifier> q = queues.get(id);
        while (q != null && !q.isEmpty()) {
            Identifier next = q.poll();
            // someone else may have painted it while it was queued, or be painting it right now
            if (isPainted(next) || reservedBy.containsKey(next)) continue;
            // mobs were turned off in the meantime
            if (PaintKeys.isMobKey(next) && !is(PaintOption.DRAW_MOBS)) continue;
            open(player, next);
            return;
        }
        stopPainting(id);
        models.remove(id);
    }

    public void onSubmit(ServerPlayer player, Identifier key, int width, int[] px) {
        UUID id = player.getUUID();
        if (!key.equals(active.get(id))) return; // not yours to paint
        stopPainting(id);
        reservedBy.remove(key);
        if (PaintKeys.isRightSize(key, px.length, width)) {
            int[] copy = px.clone();
            String name = player.getName().getString();
            paints.remove(key); // so that it's the last one again
            paints.put(key, copy);
            if (PaintKeys.isMobKey(key)) mobWidths.put(key, width);
            painters.put(key, name);
            save(key, copy, name);
            Payloads.SyncPaint msg = new Payloads.SyncPaint(key, width, copy, name);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (hasMod(p)) ServerPlayNetworking.send(p, msg);
            }
            server.getPlayerList().broadcastSystemMessage(Component.literal(name + " painted ").withStyle(ChatFormatting.YELLOW)
                    .append(PaintKeys.displayName(key).copy().withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("!").withStyle(ChatFormatting.YELLOW)), false);
        }
        openNext(player);
    }

    public void onCancel(ServerPlayer player, Identifier key, boolean cannotPaint) {
        UUID id = player.getUUID();
        if (!key.equals(active.get(id))) return;
        if (cannotPaint) {
            impossible.computeIfAbsent(id, k -> new HashSet<>()).add(key);
            reservedBy.remove(key);
            openNext(player);
            return;
        }
        // Closing the painter = "later": drop everything queued for this player, and don't ask about
        // those again straight away. Only those things, and only for this player: anything else, or
        // anyone else, can still open the painter. Breaking a block always asks.
        long until = System.currentTimeMillis() + SNOOZE_MS;
        List<Identifier> skipped = new ArrayList<>();
        skipped.add(key);
        Deque<Identifier> q = queues.remove(id);
        if (q != null) skipped.addAll(q);
        stopPainting(id);
        models.remove(id);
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

    /** Without mobs, because there's no list of all the ones that can be painted. */
    public int count() { return paints.size() - mobWidths.size(); }

    public int mobCount() { return mobWidths.size(); }

    public int total() {
        if (validKeys == null) validKeys = PaintKeys.allKeys();
        return validKeys.size();
    }
}
