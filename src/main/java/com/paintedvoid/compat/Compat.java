package com.paintedvoid.compat;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.21.11
import net.minecraft.server.permissions.*;
//? if >=26.3
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
//? if <1.21.2
/*import net.minecraft.world.InteractionResultHolder;*/
//? if >=26.1
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.Set;

/**
 * What works differently in other versions of Minecraft. This package and the mixins are the only places that check the version, everything else is written for the newest one.
 * All mods have this same file, and it's copied from minecraft-release.
 */
public final class Compat {
    private Compat() {}

    // ------------------------------------------------------------------ names and registries

    public static Identifier id(ResourceKey<?> key) {
        //? if >=1.21.11 {
        return key.identifier();
        //?} else {
        /*return key.location();
        *///?}
    }

    public static <T> Optional<Holder.Reference<T>> holder(Registry<T> registry, Identifier id) {
        //? if >=1.21.2 {
        return registry.get(id);
        //?} else {
        /*return registry.getHolder(id);
        *///?}
    }

    // ------------------------------------------------------------------ saved data

    /** @return an empty one if there is none */
    public static CompoundTag compound(CompoundTag tag, String name) {
        //? if >=1.21.5 {
        return tag.getCompoundOrEmpty(name);
        //?} else {
        /*return tag.getCompound(name);
        *///?}
    }

    public static Set<String> keys(CompoundTag tag) {
        //? if >=1.21.5 {
        return tag.keySet();
        //?} else {
        /*return tag.getAllKeys();
        *///?}
    }

    // ------------------------------------------------------------------ network

    /** Newer versions of Fabric can split packets. In the older ones they can have up to 2 MB, and it's only unknown packets that the game limits to 32 KB. */
    public static <T extends CustomPacketPayload> void registerLarge(PayloadTypeRegistry<RegistryFriendlyByteBuf> registry, CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, int most) {
        //? if >=1.21.11 {
        registry.registerLarge(type, codec, most);
        //?} else {
        /*registry.register(type, codec);
        *///?}
    }

    // ------------------------------------------------------------------ players

    /** The one who opened the world, and operators. */
    public static boolean isHost(ServerPlayer player, MinecraftServer server) {
        //? if >=1.21.11 {
        return server.isSingleplayerOwner(player.nameAndId()) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        //?} else if >=1.21.9 {
        /*return server.isSingleplayerOwner(player.nameAndId()) || player.hasPermissions(2);
        *///?} else {
        /*return server.isSingleplayerOwner(player.getGameProfile()) || player.hasPermissions(2);
        *///?}
    }

    public static boolean isOperator(CommandSourceStack source) {
        //? if >=1.21.11 {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        //?} else {
        /*return source.hasPermission(2);
        *///?}
    }

    public static CommandSourceStack asOperator(CommandSourceStack source) {
        //? if >=1.21.11 {
        return source.withPermission(LevelBasedPermissionSet.GAMEMASTER);
        //?} else {
        /*return source.withPermission(2);
        *///?}
    }

    /** Above the hotbar. */
    public static void overlay(ServerPlayer player, Component text) {
        //? if >=26.1 {
        player.sendOverlayMessage(text);
        //?} else {
        /*player.displayClientMessage(text, true);
        *///?}
    }

    public static void drop(ServerPlayer player, ItemStack stack) {
        //? if >=26.3 {
        player.drop(stack, false, Prediction.SERVER_ONLY);
        //?} else {
        /*player.drop(stack, false);
        *///?}
    }

    public interface UseItem { void used(Player player, Level level, InteractionHand hand); }

    public static void onUseItem(UseItem listener) {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            listener.used(player, level, hand);
            //? if >=1.21.2 {
            return InteractionResult.PASS;
            //?} else {
            /*return InteractionResultHolder.pass(player.getItemInHand(hand));
            *///?}
        });
    }

    public interface UseEntity { void used(Player player, Level level, InteractionHand hand, Entity entity); }

    /** Once for every click. */
    public static void onUseEntity(UseEntity listener) {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            // before 26.1 it comes a second time, without the place
            if (/*? if >=26.1 {*/true/*?} else {*//*hit == null*//*?}*/) listener.used(player, level, hand, entity);
            return InteractionResult.PASS;
        });
    }

    // ------------------------------------------------------------------ entities

    /** @return null if it can't be made here */
    public static <T extends Entity> T create(EntityType<T> type, ServerLevel level) {
        //? if >=1.21.2 {
        return type.create(level, EntitySpawnReason.EVENT);
        //?} else {
        /*return type.create(level);
        *///?}
    }

    public static void teleport(Entity entity, ServerLevel level, double x, double y, double z) {
        //? if >=1.21.2 {
        entity.teleportTo(level, x, y, z, Set.of(), entity.getYRot(), entity.getXRot(), true);
        //?} else {
        /*entity.teleportTo(level, x, y, z, Set.of(), entity.getYRot(), entity.getXRot());
        *///?}
    }

    public static boolean isInvulnerable(LivingEntity entity, ServerLevel level, DamageSource source) {
        //? if >=1.21.2 {
        return entity.isInvulnerableTo(level, source);
        //?} else {
        /*return entity.isInvulnerableTo(source);
        *///?}
    }

    public static void hurt(LivingEntity entity, DamageSource source, float amount) {
        //? if >=1.21.2 {
        entity.hurtServer((ServerLevel) entity.level(), source, amount);
        //?} else {
        /*entity.hurt(source, amount);
        *///?}
    }

    public static void kill(Entity entity) {
        //? if >=1.21.2 {
        entity.kill((ServerLevel) entity.level());
        //?} else {
        /*entity.kill();
        *///?}
    }

    /** Counts as killed by this player if they die soon. */
    public static void creditTo(LivingEntity entity, Player player) {
        //? if >=1.21.5 {
        entity.setLastHurtByPlayer(player, 100);
        //?} else {
        /*// older versions take the age of the entity as the time
        int age = entity.tickCount;
        entity.tickCount = 100;
        entity.setLastHurtByPlayer(player);
        entity.tickCount = age;
        *///?}
    }

    // ------------------------------------------------------------------ the world

    /** How long the overworld has existed on its clock, which beds and commands change. */
    public static long time(MinecraftServer server) {
        //? if >=26.1 {
        return server.overworld().getOverworldClockTime();
        //?} else {
        /*return server.overworld().getDayTime();
        *///?}
    }

    public static void setTime(MinecraftServer server, long time) {
        //? if >=26.1 {
        var clock = server.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
        server.overworld().clockManager().setTotalTicks(clock, time);
        //?} else {
        /*for (ServerLevel level : server.getAllLevels()) level.setDayTime(time);
        *///?}
    }

    public static boolean isRaining(MinecraftServer server) {
        //? if >=26.1 {
        return server.getWeatherData().isRaining();
        //?} else {
        /*return server.getWorldData().overworldData().isRaining();
        *///?}
    }

    public static boolean isThundering(MinecraftServer server) {
        //? if >=26.1 {
        return server.getWeatherData().isThundering();
        //?} else {
        /*return server.getWorldData().overworldData().isThundering();
        *///?}
    }

    /** For how many ticks each lasts. */
    public static void setWeather(MinecraftServer server, int clear, int rain, boolean raining, boolean thundering) {
        //? if >=26.1 {
        server.setWeatherParameters(clear, rain, raining, thundering);
        //?} else {
        /*server.overworld().setWeatherParameters(clear, rain, raining, thundering);
        *///?}
    }

    public static DustParticleOptions dust(int color, float size) {
        //? if >=1.21.2 {
        return new DustParticleOptions(color, size);
        //?} else {
        /*return new DustParticleOptions(net.minecraft.world.phys.Vec3.fromRGB24(color).toVector3f(), size);
        *///?}
    }
}
