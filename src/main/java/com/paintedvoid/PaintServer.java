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
import net.minecraft.util.Util;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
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

/** Server side: who paints what, saving paintings, and telling everyone about them. */
public final class PaintServer {
    /** After closing the painter without finishing, inventory pickups won't re-open it for this long. */
    private static final long SNOOZE_MS = 60_000;
    /** How long a player can't paint what they left to someone else. */
    private static final long PASS_MS = 120_000;

    private final MinecraftServer server;
    private final Path dir;
    private final Map<Identifier, int[]> paints = new LinkedHashMap<>();
    private final Map<Identifier, String> painters = new HashMap<>();
    /** Who has the painter open for something right now. What's only queued isn't reserved, so anyone else can paint it. */
    private final Map<Identifier, UUID> reservedBy = new HashMap<>();
    private final Map<UUID, Deque<Identifier>> queues = new HashMap<>();
    private final Map<UUID, Identifier> active = new HashMap<>();
    /** Players who have the screen open right now. Active ones can still be waiting for another screen to close. */
    private final Set<UUID> busy = new HashSet<>();
    /** Things a player skipped (Esc / Later): picked-up items won't ask again until this time. */
    private final Map<UUID, Map<Identifier, Long>> snoozedUntil = new HashMap<>();
    /** Things a player left to someone else, and until when. */
    private final Map<UUID, Map<Identifier, Long>> passedUntil = new HashMap<>();
    /** Liquids a player skipped while standing in them: asks again once they've got out and back in. */
    private final Map<UUID, Set<Identifier>> skippedLiquids = new HashMap<>();
    private Set<Identifier> validKeys;
    /** How wide the paintings of mobs are. */
    private final Map<Identifier, Integer> mobWidths = new HashMap<>();
    private final EnumSet<PaintOption> options = EnumSet.noneOf(PaintOption.class);
    /** Of the options that are percentages and on. */
    private final Map<PaintOption, Integer> percentages = new EnumMap<>(PaintOption.class);
    /** The mob that made the painter open, or will once it's next in the queue. */
    private final Map<UUID, Map<Identifier, Entity>> models = new HashMap<>();
    /** Mobs that hold still because someone is painting them. */
    private final Map<UUID, Model> posing = new HashMap<>();
    /** Mobs that a player's game can't show in the painter, for example because another mod draws them in its own way. */
    private final Map<UUID, Set<Identifier>> impossible = new HashMap<>();

    /** What the mob wears, from players whose painting of its body is still on its way. */
    private final Map<UUID, Map<Identifier, PaintFiles.Painting>> layers = new HashMap<>();

    /** The effects of paintings that are still on their way, too. */
    private final Map<UUID, byte[]> effects = new HashMap<>();

    private static final int IMPORTS_PER_TICK = 20;
    private boolean importing;
    /** Paintings that were read already and still have to be brought in. */
    private RunningImport imports;

    private static final class RunningImport {
        final UUID player;
        final Path folder;
        final Deque<Map.Entry<Identifier, PaintFiles.Painting>> left;
        final List<String> broken;
        int count;

        RunningImport(UUID player, Path folder, Deque<Map.Entry<Identifier, PaintFiles.Painting>> left, List<String> broken) {
            this.player = player;
            this.folder = folder;
            this.left = left;
            this.broken = broken;
        }
    }

    /** @param movement how the mob was moving before, because others can push it around while it holds still */
    private record Model(Entity mob, Vec3 movement) {}

    public PaintServer(MinecraftServer server) {
        this.server = server;
        this.dir = server.getWorldPath(LevelResource.ROOT).resolve("paintedvoid");
        loadOptions();
        load();
    }

    // ---------------------------------------------------------------- options

    /** Added to the name of an option in the file. */
    private static final String PERCENT = "_percent";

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
        for (PaintOption o : PaintOption.values()) {
            if (!Boolean.parseBoolean(saved.getProperty(o.id(), String.valueOf(o.byDefault)))) continue;
            options.add(o);
            if (o.isPercent) percentages.put(o, readPercentage(saved.getProperty(o.id() + PERCENT)));
        }
    }

    private static int readPercentage(String saved) {
        try {
            return Math.clamp(Integer.parseInt(saved), 1, 100);
        } catch (NumberFormatException e) {
            return PaintOption.USUAL_PERCENT; // also for null, from version 2.0.0
        }
    }

    public boolean is(PaintOption option) { return options.contains(option); }

    /** 0 when it's off. */
    public int percentage(PaintOption option) { return percentages.getOrDefault(option, 0); }

    public void setPercentage(PaintOption option, int value) {
        value = Math.clamp(value, 0, 100);
        if (!option.isPercent || percentage(option) == value) return;
        if (value == 0) percentages.remove(option);
        else percentages.put(option, value);
        change(option, value > 0);
    }

    public void setOption(PaintOption option, boolean value) {
        if (is(option) == value) return;
        if (option.isPercent) setPercentage(option, value ? PaintOption.USUAL_PERCENT : 0);
        else change(option, value);
    }

    private void change(PaintOption option, boolean value) {
        if (value) options.add(option);
        else options.remove(option);
        Properties saved = new Properties();
        for (PaintOption o : PaintOption.values()) saved.setProperty(o.id(), String.valueOf(is(o)));
        percentages.forEach((o, percent) -> saved.setProperty(o.id() + PERCENT, String.valueOf(percent)));
        try {
            Files.createDirectories(dir);
            try (var out = Files.newBufferedWriter(dir.resolve("options.properties"))) {
                saved.store(out, "Void Paint options of this world");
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
        if (ServerPlayNetworking.canSend(player, Payloads.Percentages.ID)) {
            Map<String, Integer> named = new HashMap<>();
            percentages.forEach((o, percent) -> named.put(o.id(), percent));
            ServerPlayNetworking.send(player, new Payloads.Percentages(named));
        }
        if (hasMod(player)) ServerPlayNetworking.send(player, new Payloads.Options(EnumSet.copyOf(options), canChangeOptions(player)));
    }

    // ---------------------------------------------------------------- storage

    private void load() {
        PaintFiles.read(dir, PaintFiles.list(dir), new ArrayList<>()).forEach(this::put);
        PaintedVoid.LOGGER.info("Void Paint: loaded {} paintings", paints.size());
    }

    private void put(Identifier key, PaintFiles.Painting p) {
        paints.remove(key); // so that it's the last one again
        paints.put(key, p.pixels());
        if (PaintKeys.isMobKey(key)) mobWidths.put(key, p.width());
        painters.put(key, p.painter());
    }

    private void save(Identifier key, int[] px, String painter) {
        try {
            Files.createDirectories(dir);
            boolean mob = PaintKeys.isMobKey(key);
            int w = mob ? mobWidths.get(key) : PaintKeys.imageWidth(key), h = mob ? px.length / w : PaintKeys.imageHeight(key);
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, w, h, mob ? px : PaintKeys.toImage(key, px), 0, w);
            ImageIO.write(img, "png", dir.resolve(PaintFiles.fileName(key)).toFile());
            Files.writeString(dir.resolve(PaintFiles.PAINTERS), key + "\t" + painter + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not save painting {}", key, e);
        }
    }

    /** Empty if there are none. */
    private static byte[] loadEffects(Path dir, Identifier key) {
        Path file = PaintFiles.effects(dir, key);
        try {
            if (Files.exists(file) && Files.size(file) <= Payloads.MAX_EFFECT_BYTES) return Files.readAllBytes(file);
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", file, e);
        }
        return new byte[0];
    }

    private void saveEffects(Identifier key, byte[] data) {
        Path file = PaintFiles.effects(dir, key);
        try {
            if (data.length == 0) Files.deleteIfExists(file);
            else {
                Files.createDirectories(file.getParent());
                Files.write(file, data);
            }
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not save {}", file, e);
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

    /** Older versions of the mod only know one painting for both halves of a block. */
    private static boolean knowsHalves(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, Payloads.Halves.ID);
    }

    /** Before 2.4.0 there was only one painting for a whole set of armour. */
    private static boolean knowsArmorPieces(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, Payloads.ArmorPieces.ID);
    }

    /** Before 2.8.0, what mobs wear on top of their body couldn't be painted. */
    private static boolean knowsMobLayers(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, Payloads.MobLayers.ID);
    }

    /** Is there nothing left to paint? For mobs that includes what the one in front of the player wears. */
    private boolean isDone(ServerPlayer player, Identifier key) {
        if (!isPainted(key)) return false;
        Entity mob = models.getOrDefault(player.getUUID(), Map.of()).get(key);
        return mob == null || !knowsMobLayers(player) || PaintKeys.layersOf(mob).stream().allMatch(layer -> isPainted(layer.of(key)));
    }

    private static void sendPainting(ServerPlayer player, Payloads.SyncPaint painting) {
        if (!hasMod(player) || PaintKeys.isTopKey(painting.key()) && !knowsHalves(player)) return;
        if (PaintKeys.isArmorPiece(painting.key()) && !knowsArmorPieces(player)) return;
        if (PaintKeys.isMobLayer(painting.key()) && !knowsMobLayers(player)) return;
        ServerPlayNetworking.send(player, painting);
    }

    /** A player opened or closed the painter. */
    public void onBusy(ServerPlayer player, boolean isBusy) { setBusy(player.getUUID(), isBusy); }

    private void setBusy(UUID id, boolean isBusy) {
        if (isBusy ? !busy.add(id) : !busy.remove(id)) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendBusy(p, id, isBusy);
    }

    /** Older versions of the mod don't know this message. */
    private static void sendBusy(ServerPlayer to, UUID id, boolean isBusy) {
        if (ServerPlayNetworking.canSend(to, Payloads.PlayerBusy.ID)) ServerPlayNetworking.send(to, new Payloads.PlayerBusy(id, isBusy));
    }

    public void onJoin(ServerPlayer player) {
        if (!hasMod(player)) return;
        for (UUID id : busy) sendBusy(player, id, true);
        sendOptions(player);
        for (var e : paints.entrySet()) {
            sendPainting(player, new Payloads.SyncPaint(e.getKey(), mobWidths.getOrDefault(e.getKey(), 0), e.getValue(),
                    painters.getOrDefault(e.getKey(), "")));
        }
    }

    public void onLeave(ServerPlayer player) {
        setBusy(player.getUUID(), false);
        UUID id = player.getUUID();
        reservedBy.values().removeIf(id::equals);
        queues.remove(id);
        stopPainting(id);
        models.remove(id);
        impossible.remove(id);
        snoozedUntil.remove(id);
        passedUntil.remove(id);
        skippedLiquids.remove(id);
    }

    /**
     * Ask this player to paint the given key (if nobody has yet).
     * For new blocks with two halves, the other half comes next. In older worlds the bottom is painted already, so the top is only asked for by itself.
     */
    public void request(ServerPlayer player, Identifier key, boolean fromPickup) {
        if (key == null) return;
        Identifier other = PaintKeys.otherHalf(key);
        if (other != null && !knowsHalves(player)) {
            key = PaintKeys.isTopKey(key) ? other : key;
            other = null;
        }
        boolean both = other != null && !isPainted(PaintKeys.isTopKey(key) ? other : key);
        request(player, key, fromPickup, false);
        // whoever left it to someone else was told so already
        if (both && !hasPassed(player, key, false)) request(player, other, fromPickup, false);
    }

    private void request(ServerPlayer player, Identifier key, boolean fromPickup, boolean fromTouch) {
        if (key == null || isDone(player, key) || !(PaintKeys.isMobKey(key) || isValid(key)) || !hasMod(player)) return;
        UUID id = player.getUUID();
        if (hasPassed(player, key, !fromPickup)) return;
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
        if (hasPassed(player, key, true)) return;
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
        Entity mob = PaintKeys.isMobKey(key) ? models.getOrDefault(id, Map.of()).get(key) : null;
        // a boat that someone sits in keeps going
        if (mob != null && mob.isAlive() && (mob instanceof Mob || !mob.hasPassenger(e -> e instanceof Player))) {
            posing.put(id, new Model(mob, mob.getDeltaMovement()));
            if (mob instanceof Creeper creeper) creeper.setSwellDir(-1); // or it keeps swelling on everyone's screen
        }
        if (ServerPlayNetworking.canSend(player, Payloads.SyncEffects.ID)) ServerPlayNetworking.send(player, new Payloads.SyncEffects(key, loadEffects(dir, key)));
        ServerPlayNetworking.send(player, new Payloads.OpenPainter(key, mob == null ? -1 : mob.getId()));
    }

    private void stopPainting(UUID id) {
        active.remove(id);
        layers.remove(id);
        effects.remove(id);
        Model model = posing.remove(id);
        if (model != null) model.mob.setDeltaMovement(model.movement);
    }

    // ---------------------------------------------------------------- import

    private Importer importer() {
        if (validKeys == null) validKeys = PaintKeys.allKeys();
        return new Importer(server.getWorldPath(LevelResource.ROOT), !server.isDedicatedServer(), validKeys, Set.copyOf(paints.keySet()));
    }

    /** The files are read on another thread, because there can be hundreds of them. */
    public void onFindImports(ServerPlayer player) {
        if (!canChangeOptions(player)) return;
        Importer importer = importer();
        Util.ioPool().execute(() -> {
            List<Payloads.Source> sources = importer.sources();
            server.execute(() -> ServerPlayNetworking.send(player, new Payloads.Imports(sources)));
        });
    }

    public void onImport(ServerPlayer player, String world) {
        if (!canChangeOptions(player) || importing) return;
        importing = true;
        Importer importer = importer();
        Util.ioPool().execute(() -> {
            Importer.Result result = new Importer.Result(null, new LinkedHashMap<>(), new ArrayList<>());
            try {
                result = importer.read(world);
            } catch (RuntimeException e) {
                PaintedVoid.LOGGER.error("Could not import the paintings of {}", world, e);
            }
            Importer.Result done = result;
            server.execute(() -> imports = new RunningImport(player.getUUID(), done.folder(), new ArrayDeque<>(done.paintings().entrySet()), done.broken()));
        });
    }

    /** Called every tick: brings in a few paintings at a time, or saving hundreds of them would freeze the game. */
    public void continueImport() {
        if (imports == null) return;
        for (int i = 0; i < IMPORTS_PER_TICK && !imports.left.isEmpty(); i++) {
            var next = imports.left.poll();
            // someone may have painted it in the meantime, and those always stay
            if (isPainted(next.getKey())) continue;
            finish(next.getKey(), next.getValue());
            saveEffects(next.getKey(), loadEffects(imports.folder, next.getKey()));
            imports.count++;
        }
        if (!imports.left.isEmpty()) return;
        ServerPlayer player = server.getPlayerList().getPlayer(imports.player);
        if (player != null) ServerPlayNetworking.send(player, new Payloads.ImportDone(imports.count, imports.broken));
        imports = null;
        importing = false;
    }

    // ---------------------------------------------------------------- mobs

    /** Asks to paint this mob if nobody has yet. With the re-paint key it opens for painted ones too. */
    private void requestMob(ServerPlayer player, Entity mob, boolean byKey) {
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
        Entity mob = player.level().getEntity(entity);
        if (mob != null && PaintKeys.isMobOrBoat(mob) && mob.isAlive() && player.isWithinEntityInteractionRange(mob, 3))
            requestMob(player, mob, !automatic);
    }

    /** @return whether the attack counts. For mobs, onDamage decides that. */
    public boolean onAttack(ServerPlayer player, Entity target) {
        if (PaintKeys.isMobOrBoat(target)) requestMob(player, target, false);
        return !(target instanceof AbstractBoat && is(PaintOption.INVULNERABLE_MOBS) && isPosing(target));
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
            if (isDone(player, next) || reservedBy.containsKey(next)) continue;
            // mobs were turned off in the meantime
            if (PaintKeys.isMobKey(next) && !is(PaintOption.DRAW_MOBS)) continue;
            open(player, next);
            return;
        }
        stopPainting(id);
        models.remove(id);
    }

    /** Saves a new painting and shows it to everyone. */
    private void finish(Identifier key, PaintFiles.Painting painting) {
        put(key, painting);
        save(key, painting.pixels(), painting.painter());
        Payloads.SyncPaint msg = new Payloads.SyncPaint(key, painting.width(), painting.pixels(), painting.painter());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendPainting(p, msg);
    }

    private void finishChanged(Identifier key, PaintFiles.Painting painting) {
        if (!isPainted(key) || mobWidths.get(key) != painting.width() || !Arrays.equals(paints.get(key), painting.pixels())) finish(key, painting);
    }

    /** Kept until the body arrives too, see onSubmit. */
    public void onSubmitLayer(ServerPlayer player, Identifier key, int width, int[] px) {
        UUID id = player.getUUID();
        if (!PaintKeys.isMobLayer(key) || !PaintKeys.bodyOf(key).equals(active.get(id)) || !PaintKeys.isRightSize(key, px.length, width)) return;
        layers.computeIfAbsent(id, k -> new LinkedHashMap<>()).put(key, new PaintFiles.Painting(px.clone(), width, player.getName().getString()));
    }

    /** The same for the effects. */
    public void onSubmitEffects(ServerPlayer player, Identifier key, byte[] data) {
        if (key.equals(active.get(player.getUUID()))) effects.put(player.getUUID(), data);
    }

    public void onSubmit(ServerPlayer player, Identifier key, int width, int[] px) {
        UUID id = player.getUUID();
        if (!key.equals(active.get(id))) return; // not yours to paint
        Map<Identifier, PaintFiles.Painting> worn = layers.getOrDefault(id, Map.of());
        byte[] changeable = effects.getOrDefault(id, new byte[0]);
        stopPainting(id);
        reservedBy.remove(key);
        if (PaintKeys.isRightSize(key, px.length, width)) {
            String name = player.getName().getString();
            saveEffects(key, changeable);
            worn.forEach(this::finishChanged);
            // whoever only painted the wool didn't paint the sheep
            if (worn.isEmpty()) finish(key, new PaintFiles.Painting(px.clone(), width, name));
            else finishChanged(key, new PaintFiles.Painting(px.clone(), width, name));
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

    /** Lets someone else paint this. Unlike with onCancel, everything else that's queued for this player still opens. */
    public void onPass(ServerPlayer player, Identifier key) {
        UUID id = player.getUUID();
        if (!key.equals(active.get(id))) return;
        Map<Identifier, Long> passed = passedUntil.computeIfAbsent(id, k -> new HashMap<>());
        long until = System.currentTimeMillis() + PASS_MS;
        passed.put(key, until);
        Identifier other = PaintKeys.otherHalf(key);
        if (other != null) {
            passed.put(other, until);
            Deque<Identifier> q = queues.get(id);
            if (q != null) q.remove(other);
        }
        reservedBy.remove(key);
        openNext(player);
    }

    /** Did this player leave it to someone else a moment ago? */
    private boolean hasPassed(ServerPlayer player, Identifier key, boolean tell) {
        long left = passedUntil.getOrDefault(player.getUUID(), Map.of()).getOrDefault(key, 0L) - System.currentTimeMillis();
        if (left <= 0) return false;
        if (tell) {
            long seconds = left / 1000 + 1;
            player.sendOverlayMessage(Component.literal("You let someone else paint ").append(PaintKeys.displayName(key))
                    .append(String.format(". You can again in %d:%02d.", seconds / 60, seconds % 60)).withStyle(ChatFormatting.GRAY));
        }
        return true;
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
                Identifier key = PaintKeys.armorOf(p.getItemBySlot(slot));
                request(p, key == null || knowsArmorPieces(p) ? key : PaintKeys.armorSet(key), true);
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

    /** Without mobs, because there's no list of all the ones that can be painted, and without whole sets of armour, which are only left from older versions. */
    public int count() { return (int) paints.keySet().stream().filter(key -> !PaintKeys.isMobKey(key) && !PaintKeys.isArmorSet(key)).count(); }

    public int mobCount() { return (int) mobWidths.keySet().stream().filter(key -> !PaintKeys.isMobLayer(key)).count(); }

    public int total() {
        if (validKeys == null) validKeys = PaintKeys.allKeys();
        return (int) validKeys.stream().filter(key -> !PaintKeys.isArmorSet(key)).count();
    }
}
