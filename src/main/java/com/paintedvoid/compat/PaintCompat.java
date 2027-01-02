package com.paintedvoid.compat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
//? if >=1.21.2
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fish.TropicalFish;
//? if >=1.21.2
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
//? if <1.21.2 {
/*import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.ArmorItem;
*///?}
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** The same as Compat, for what only matters for painting. */
public final class PaintCompat {
    private PaintCompat() {}

    // ------------------------------------------------------------------ blocks and items

    /** Air if there is none. */
    public static Block block(Identifier id) {
        //? if >=1.21.2 {
        return BuiltInRegistries.BLOCK.getValue(id);
        //?} else {
        /*return BuiltInRegistries.BLOCK.get(id);
        *///?}
    }

    /** Not the name of a stack: that calls potions without an effect "Uncraftable Potion". */
    public static Component itemName(Identifier id) {
        //? if >=1.21.2 {
        return BuiltInRegistries.ITEM.getValue(id).components().getOrDefault(DataComponents.ITEM_NAME, CommonComponents.EMPTY);
        //?} else {
        /*return BuiltInRegistries.ITEM.get(id).getDescription();
        *///?}
    }

    /** What a player wears on their body. @param set like "minecraft:iron" */
    public record Armor(Identifier set, EquipmentSlot slot) {}

    /** @return null for anything that isn't a helmet, chestplate, leggings or boots */
    public static @Nullable Armor armor(ItemStack stack) {
        //? if >=1.21.2 {
        var eq = stack.get(DataComponents.EQUIPPABLE);
        if (eq == null || eq.slot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR) return null;
        if (stack.has(DataComponents.GLIDER)) return null; // elytra aren't body armour
        //?}
        //? if >=1.21.4 {
        return eq.assetId().isEmpty() ? null : new Armor(Compat.id(eq.assetId().get()), eq.slot());
        //?} else if >=1.21.2 {
        /*return eq.model().isEmpty() ? null : new Armor(eq.model().get(), eq.slot());
        *///?} else {
        /*if (!(stack.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR) return null;
        var material = armor.getMaterial().unwrapKey();
        if (material.isEmpty()) return null; // some mods don't register it
        Identifier set = material.get().location();
        // it got another name later, and worlds can be opened in newer versions
        return new Armor(set.equals(Identifier.withDefaultNamespace("turtle")) ? Identifier.withDefaultNamespace("turtle_scute") : set, armor.getEquipmentSlot());
        *///?}
    }

    // ------------------------------------------------------------------ mobs and boats

    public static boolean isBoat(Entity entity) {
        //? if >=1.21.2 {
        return entity instanceof AbstractBoat;
        //?} else {
        /*return entity instanceof Boat;
        *///?}
    }

    /** What kind of mob or boat it is. All boats are the same kind for the game before 1.21.2, but they have the names of the newer ones here. */
    public static Identifier kind(Entity entity) {
        //? if <1.21.2 {
        /*if (entity instanceof Boat boat) {
            boolean raft = boat.getVariant() == Boat.Type.BAMBOO;
            return Identifier.withDefaultNamespace(boat.getVariant().getName() + (boat instanceof ChestBoat ? "_chest" : "") + (raft ? "_raft" : "_boat"));
        }
        *///?}
        return EntityType.getKey(entity.getType());
    }

    /** @return empty if this version or the mods of this world don't have it */
    public static Optional<EntityType<?>> type(Identifier kind) {
        //? if <1.21.2 {
        /*boolean vanilla = kind.getNamespace().equals("minecraft");
        for (Boat.Type wood : Boat.Type.values()) {
            String end = wood == Boat.Type.BAMBOO ? "raft" : "boat";
            if (vanilla && kind.getPath().equals(wood.getName() + "_" + end)) return Optional.of(EntityType.BOAT);
            if (vanilla && kind.getPath().equals(wood.getName() + "_chest_" + end)) return Optional.of(EntityType.CHEST_BOAT);
        }
        *///?}
        return BuiltInRegistries.ENTITY_TYPE.getOptional(kind);
    }

    /** @return null if that doesn't work */
    public static @Nullable Entity create(Identifier kind, Level level) {
        EntityType<?> type = type(kind).orElse(null);
        if (type == null) return null;
        //? if >=1.21.2 {
        return type.create(level, EntitySpawnReason.LOAD);
        //?} else {
        /*Entity entity = type.create(level);
        if (entity instanceof Boat boat) {
            for (Boat.Type wood : Boat.Type.values()) {
                boat.setVariant(wood);
                if (kind(boat).equals(kind)) break;
            }
        }
        return entity;
        *///?}
    }

    public static Component kindName(Identifier kind) {
        //? if <1.21.2 {
        /*Optional<Item> boat = BuiltInRegistries.ITEM.getOptional(kind);
        if (boat.isPresent() && (kind.getPath().endsWith("_boat") || kind.getPath().endsWith("_raft"))) return boat.get().getDescription();
        *///?}
        return type(kind).map(EntityType::getDescription).orElse(CommonComponents.EMPTY);
    }

    public static TropicalFish.Pattern pattern(TropicalFish fish) {
        //? if >=1.21.5 {
        return fish.getPattern();
        //?} else {
        /*return fish.getVariant();
        *///?}
    }

    /** Is it one that wears something over its body, which only exists in some versions? */
    public static boolean hasClothes(Mob mob) {
        //? if >=26.4
        if (mob.getType() == EntityTypes.FROSTBITE) return !mob.isBaby();
        return mob.getType() == EntityTypes.DROWNED || mob.getType() == EntityTypes.STRAY || mob.getType() == EntityTypes.BOGGED;
    }
}
