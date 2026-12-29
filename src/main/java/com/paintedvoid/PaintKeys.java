package com.paintedvoid;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.*;

/**
 * Every paintable "thing" has a key. Blocks use their own id (wall variants share the id of
 * their item's block, e.g. wall_torch -> torch). Block items share the key of their block, so the
 * texture you paint for a block is also what the item looks like. Other items use "ns:item/path".
 */
public final class PaintKeys {
    public static final int SIZE = 16;
    public static final int PIXELS = SIZE * SIZE;

    private PaintKeys() {}

    public static Identifier of(Block block) {
        Item item = block.asItem();
        if (item instanceof BlockItem bi && bi.getBlock() != block && item != Items.AIR) {
            block = bi.getBlock();
        }
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    /** @return the key, or null for air */
    public static Identifier of(Item item) {
        if (item == Items.AIR) return null;
        if (item instanceof BlockItem bi) return of(bi.getBlock());
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        return Identifier.fromNamespaceAndPath(id.getNamespace(), "item/" + id.getPath());
    }

    // ---------------------------------------------------------------- blocks with two halves

    /**
     * Doors and tall plants have a painting for each half. The bottom has the key of the block, and the top has one of its own.
     * Worlds from before 2.3.0 only have the first one, so it's on both halves until someone paints the top.
     */
    private static final String TOP = "top_half/";

    public static boolean isTopKey(Identifier key) { return key.getPath().startsWith(TOP); }

    /** @return null if this isn't the key of a block with two halves */
    public static Identifier topOf(Identifier key) {
        if (isItemKey(key) || isTopKey(key) || !block(key).defaultBlockState().hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return null;
        return key.withPrefix(TOP);
    }

    /** The key of the bottom for the top, and the other way round. Null for everything without two halves. */
    public static Identifier otherHalf(Identifier key) {
        return isTopKey(key) ? key.withPath(path -> path.substring(TOP.length())) : topOf(key);
    }

    /** The half of a block that a player broke or looks at. */
    public static Identifier of(BlockState state) {
        Identifier key = of(state.getBlock());
        if (state.getValueOrElse(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER) == DoubleBlockHalf.LOWER) return key;
        Identifier top = topOf(key);
        return top == null ? key : top;
    }

    /** The block with this key, which is air if there is none. */
    public static Block block(Identifier key) {
        return BuiltInRegistries.BLOCK.getValue(isTopKey(key) ? otherHalf(key) : key);
    }

    /** Face order matches Direction: down, up, north, south, west, east. */
    public static final String[] FACE_NAMES = {"Bottom", "Top", "North", "South", "West", "East"};

    public static final Identifier SHIELD = Identifier.fromNamespaceAndPath("minecraft", "item/shield");

    /** Biggest painting there is (a 64x64 shape texture); used to cap network messages. */
    public static final int MAX_PIXELS = 64 * 64;

    /**
     * Things that aren't a plain cube or flat item (worn armour, the shield) are painted in 3D, straight
     * onto their real shape. Their painting is a whole 64x64 texture laid out the way the game's model uses it.
     */
    public static boolean isShapeKey(Identifier key) {
        return isArmorKey(key) || SHIELD.equals(key) || isBedKey(key);
    }

    /** Beds are painted on their real shape (mattress, pillow end and legs), not as a cube. */
    public static boolean isBedKey(Identifier key) {
        return !isItemKey(key) && !isArmorKey(key) && BuiltInRegistries.BLOCK.getValue(key) instanceof BedBlock;
    }

    /** Worn armour, e.g. "minecraft:armor/iron" for a whole set. Before 2.4.0 there was only this, so it's on every piece that has no painting of its own. */
    public static Identifier armor(ResourceKey<EquipmentAsset> asset) {
        return Identifier.fromNamespaceAndPath(asset.identifier().getNamespace(), ARMOR + asset.identifier().getPath());
    }

    public static boolean isArmorKey(Identifier key) {
        return isArmorSet(key) || isArmorPiece(key);
    }

    private static final String ARMOR = "armor/", ARMOR_PIECE = "armor_piece/";

    /** The parts of a set that are painted separately, e.g. "minecraft:armor_piece/helmet/iron". */
    public enum ArmorPiece {
        HELMET(EquipmentSlot.HEAD), CHESTPLATE(EquipmentSlot.CHEST), LEGGINGS(EquipmentSlot.LEGS), BOOTS(EquipmentSlot.FEET);

        private final EquipmentSlot slot;

        ArmorPiece(EquipmentSlot slot) { this.slot = slot; }

        private String prefix() { return ARMOR_PIECE + name().toLowerCase(Locale.ROOT) + "/"; }
    }

    public static boolean isArmorSet(Identifier key) { return key.getPath().startsWith(ARMOR); }

    public static boolean isArmorPiece(Identifier key) { return armorPiece(key) != null; }

    /** @return null if this isn't the key of a single piece */
    public static ArmorPiece armorPiece(Identifier key) {
        if (key.getPath().startsWith(ARMOR_PIECE))
            for (ArmorPiece piece : ArmorPiece.values()) if (key.getPath().startsWith(piece.prefix())) return piece;
        return null;
    }

    /** The key of the whole set. */
    public static Identifier armorSet(Identifier key) {
        ArmorPiece piece = armorPiece(key);
        return piece == null ? key : key.withPath(path -> ARMOR + path.substring(piece.prefix().length()));
    }

    /** The key of a worn helmet, chestplate, leggings or boots, or null for anything else. */
    public static Identifier armorOf(ItemStack stack) {
        var eq = stack.get(DataComponents.EQUIPPABLE);
        if (eq == null || eq.assetId().isEmpty()) return null;
        if (eq.slot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR) return null;
        if (stack.has(DataComponents.GLIDER)) return null; // elytra aren't body armour
        for (ArmorPiece piece : ArmorPiece.values())
            if (piece.slot == eq.slot()) return armor(eq.assetId().get()).withPath(path -> piece.prefix() + path.substring(ARMOR.length()));
        return null;
    }

    /** The largest side of a mob texture. Warden and sniffer textures are bigger than 64x64. */
    public static final int MAX_MOB_SIDE = 256;
    private static final String MOB = "mob/", BABY = "mob_baby/";

    /**
     * The key of a kind of mob or boat. Babies have one of their own, because their textures are laid out differently.
     * @return null for everything else, and for the ender dragon, which isn't drawn like other mobs
     */
    public static Identifier of(Entity entity) {
        if (!isMobOrBoat(entity) || entity instanceof EnderDragon) return null;
        Identifier id = EntityType.getKey(entity.getType());
        return Identifier.fromNamespaceAndPath(id.getNamespace(), (entity instanceof Mob mob && mob.isBaby() ? BABY : MOB) + id.getPath());
    }

    /** Boats are painted in the same way as mobs. */
    public static boolean isMobOrBoat(Entity entity) {
        return entity instanceof Mob || entity instanceof AbstractBoat;
    }

    public static boolean isMobKey(Identifier key) {
        return key.getPath().startsWith(MOB) || key.getPath().startsWith(BABY) || isMobLayer(key);
    }

    public static boolean isBabyKey(Identifier key) {
        return key.getPath().startsWith(BABY) || key.getPath().startsWith(BABY_LAYER);
    }

    private static final String LAYER = "mob_layer_", BABY_LAYER = "mob_baby_layer_";

    /**
     * What some mobs wear on top of their body, with a texture of its own. It's painted together with the body, but saved separately,
     * e.g. "minecraft:mob_layer_wool/sheep". Versions before 2.8.0 don't know these.
     */
    public enum MobLayer {
        WOOL("Wool"), OUTSIDE("Outside"), CLOTHES("Clothes"), SMALL_PATTERN("Pattern"), LARGE_PATTERN("Pattern"), MARKINGS("Markings"), COLLAR("Collar");

        public final String label;

        MobLayer(String label) { this.label = label; }

        /** Is it only a drawing on the body, and not around it? */
        public boolean isFlat() { return this == MARKINGS || this == COLLAR; }

        /** @param body the key of the mob */
        public Identifier of(Identifier body) {
            return body.withPath(path -> (isBabyKey(body) ? BABY_LAYER : LAYER) + name().toLowerCase(Locale.ROOT) + path.substring(path.indexOf('/')));
        }
    }

    /** @return null if this isn't the key of a layer */
    public static MobLayer mobLayer(Identifier key) {
        String path = key.getPath();
        if (!path.startsWith(LAYER) && !path.startsWith(BABY_LAYER) || path.indexOf('/') < 0) return null;
        String name = path.substring((path.startsWith(LAYER) ? LAYER : BABY_LAYER).length(), path.indexOf('/'));
        for (MobLayer layer : MobLayer.values()) if (layer.name().toLowerCase(Locale.ROOT).equals(name)) return layer;
        return null;
    }

    public static boolean isMobLayer(Identifier key) { return mobLayer(key) != null; }

    /** The key of the mob that a layer belongs to. */
    public static Identifier bodyOf(Identifier layer) {
        return layer.withPath(path -> (isBabyKey(layer) ? BABY : MOB) + path.substring(path.indexOf('/') + 1));
    }

    /** What this mob wears right now. Sheep lose their wool, for example. */
    public static List<MobLayer> layersOf(Entity entity) {
        return switch (entity) {
            case Sheep sheep when !sheep.isSheared() -> List.of(MobLayer.WOOL);
            case TropicalFish fish -> List.of(fish.getPattern().base() == TropicalFish.Base.SMALL ? MobLayer.SMALL_PATTERN : MobLayer.LARGE_PATTERN);
            case Horse horse when horse.getMarkings() != Markings.NONE -> List.of(MobLayer.MARKINGS);
            case Wolf wolf when wolf.isTame() -> List.of(MobLayer.COLLAR);
            case Cat cat when cat.isTame() -> List.of(MobLayer.COLLAR);
            case Entity e when e.getType() == EntityTypes.SLIME -> List.of(MobLayer.OUTSIDE);
            case Entity e when e.getType() == EntityTypes.DROWNED || e.getType() == EntityTypes.STRAY || e.getType() == EntityTypes.BOGGED -> List.of(MobLayer.CLOTHES);
            case Mob mob when mob.getType() == EntityTypes.FROSTBITE && !mob.isBaby() -> List.of(MobLayer.CLOTHES);
            default -> List.of();
        };
    }

    public static EntityType<?> mobType(Identifier key) {
        String path = key.getPath().substring(key.getPath().indexOf('/') + 1);
        return BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath(key.getNamespace(), path));
    }

    /** Mob paintings are as large as the texture of the mob, which only clients know. All others have a fixed size. */
    public static boolean isRightSize(Identifier key, int pixels, int width) {
        if (!isMobKey(key)) return pixels == pixels(key);
        return width > 0 && width <= MAX_MOB_SIDE && pixels > 0 && pixels % width == 0 && pixels / width <= MAX_MOB_SIDE;
    }

    /** Blocks get one painting per face; items and fluids get a single painting. */
    public static int faces(Identifier key) {
        if (isShapeKey(key) || isMobKey(key)) return 1;
        if (isItemKey(key)) return 1;
        if (isLiquid(key)) return 1;
        return 6;
    }

    /** Water, lava and any modded liquid block. */
    public static boolean isLiquid(Identifier key) {
        return !isItemKey(key) && BuiltInRegistries.BLOCK.getValue(key) instanceof LiquidBlock;
    }

    public static int pixels(Identifier key) {
        if (isShapeKey(key)) return MAX_PIXELS;
        return faces(key) * PIXELS;
    }

    /** Six faces are stored as a 3x2 grid of 16x16 tiles (in saved PNGs). */
    public static int imageWidth(Identifier key) { return isShapeKey(key) ? 64 : faces(key) == 1 ? SIZE : SIZE * 3; }
    public static int imageHeight(Identifier key) { return isShapeKey(key) ? 64 : faces(key) == 1 ? SIZE : SIZE * 2; }

    public static int tileX(int face) { return (face % 3) * SIZE; }
    public static int tileY(int face) { return (face / 3) * SIZE; }

    /** Face-major pixel array (face * 256 + y * 16 + x) -> row-major image of imageWidth x imageHeight. */
    public static int[] toImage(Identifier key, int[] px) {
        if (isShapeKey(key)) return px.clone();
        int w = imageWidth(key), h = imageHeight(key);
        int[] img = new int[w * h];
        for (int f = 0; f < faces(key); f++)
            for (int y = 0; y < SIZE; y++)
                for (int x = 0; x < SIZE; x++)
                    img[(tileY(f) + y) * w + tileX(f) + x] = px[f * PIXELS + y * SIZE + x];
        return img;
    }

    public static int[] fromImage(Identifier key, int[] img) {
        if (isShapeKey(key)) return img.clone();
        int w = imageWidth(key);
        int[] px = new int[pixels(key)];
        for (int f = 0; f < faces(key); f++)
            for (int y = 0; y < SIZE; y++)
                for (int x = 0; x < SIZE; x++)
                    px[f * PIXELS + y * SIZE + x] = img[(tileY(f) + y) * w + tileX(f) + x];
        return px;
    }

    public static boolean isItemKey(Identifier key) {
        return key.getPath().startsWith("item/");
    }

    /** Every block and item. These have their painting in the block atlas, apart from shields (see ShapeTextures). */
    public static Set<Identifier> blockAndItemKeys() {
        Set<Identifier> keys = new LinkedHashSet<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b.defaultBlockState().isAir()) continue;
            Identifier key = of(b), top = topOf(key);
            keys.add(key);
            if (top != null) keys.add(top);
        }
        for (Item i : BuiltInRegistries.ITEM) {
            Identifier k = of(i);
            if (k != null) keys.add(k);
        }
        return keys;
    }

    /** All keys that can ever be painted, in a stable order. Only works once a world is loaded, items don't know their armour before that. */
    public static Set<Identifier> allKeys() {
        Set<Identifier> keys = blockAndItemKeys();
        for (Item i : BuiltInRegistries.ITEM) {
            Identifier k = armorOf(i.getDefaultInstance());
            if (k == null) continue;
            keys.add(k);
            keys.add(armorSet(k));
        }
        return keys;
    }

    /** Human readable name for the paint screen. */
    public static Component displayName(Identifier key) {
        if (isArmorKey(key)) {
            StringBuilder b = new StringBuilder();
            for (String w : armorSet(key).getPath().substring(ARMOR.length()).split("_"))
                if (!w.isEmpty()) b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' ');
            ArmorPiece piece = armorPiece(key);
            String name = piece == null ? "Armour" : piece.name().charAt(0) + piece.name().substring(1).toLowerCase(Locale.ROOT);
            return Component.literal(b + name + " (worn)");
        }
        if (isMobKey(key)) {
            Component name = mobType(key).getDescription();
            if (isBabyKey(key)) name = Component.literal("Baby ").append(name);
            MobLayer layer = mobLayer(key);
            return layer == null ? name : Component.empty().append(name).append(" " + layer.label);
        }
        if (isItemKey(key)) {
            Identifier itemId = Identifier.fromNamespaceAndPath(key.getNamespace(), key.getPath().substring(5));
            // not the name of a stack: that calls potions without an effect "Uncraftable Potion"
            return BuiltInRegistries.ITEM.getValue(itemId).components().getOrDefault(DataComponents.ITEM_NAME, CommonComponents.EMPTY);
        }
        Component name = block(key).getName();
        return isTopKey(key) ? Component.empty().append(name).append(" (top)") : name;
    }
}
