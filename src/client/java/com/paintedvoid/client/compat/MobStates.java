package com.paintedvoid.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintKeys.MobLayer;
//? if <1.21.2
/*import com.paintedvoid.compat.PaintCompat;*/
import net.minecraft.client.Minecraft;
//? if <1.21.9
/*import net.minecraft.client.renderer.LightTexture;*/
//? if >=1.21.9
import net.minecraft.client.renderer.SubmitNodeStorage;
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
//?} else
/*import net.minecraft.client.renderer.entity.BoatRenderer;*/
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.*;
//? if >=1.21.2
import net.minecraft.client.renderer.entity.state.*;
//? if >=1.21.9
import net.minecraft.client.renderer.state.level.CameraRenderState;
//? if <1.21.2
/*import net.minecraft.nbt.CompoundTag;*/
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
//? if <1.21.2
/*import net.minecraft.world.entity.LivingEntity;*/
import net.minecraft.world.entity.Pose;
//? if <1.21.2 {
/*import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.horse.Horse;
*///?}
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.fish.TropicalFish;
//? if <1.21.2
/*import net.minecraft.world.entity.vehicle.Boat;*/
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/** What the game keeps of a mob to draw it. Before 1.21.2 that's the mob itself, so everything here takes any object. */
public final class MobStates {
    private MobStates() {}

    /** What EntityRenderStateMixin adds to all of them. */
    public interface HasKey {
        @Nullable Identifier paintedvoid$getKey();
        void paintedvoid$setKey(@Nullable Identifier key);
    }

    //? if >=1.21.2
    public static void rememberKey(EntityRenderState state, @Nullable Identifier key) { ((HasKey) state).paintedvoid$setKey(key); }

    /** The key of the mob. */
    public static @Nullable Identifier key(Object state) { return state instanceof Entity entity ? PaintKeys.of(entity) : ((HasKey) state).paintedvoid$getKey(); }

    //? if >=1.21.2 {
    public static boolean isInvisible(Object state) { return state instanceof Entity entity ? entity.isInvisible() : ((EntityRenderState) state).isInvisible; }
    //?} else
    /*public static boolean isInvisible(Object state) { return ((Entity) state).isInvisible(); }*/

    /** White wool isn't quite white in the game, but it should have the colors of the painting. */
    public static boolean isDyed(Object state) {
        //? if >=1.21.9 {
        return state instanceof SheepRenderState sheep && (sheep.isJebSheep || sheep.woolColor != DyeColor.WHITE);
        //?} else if >=1.21.5 {
        /*return state instanceof SheepRenderState sheep && (sheep.isJebSheep() || sheep.woolColor != DyeColor.WHITE);
        *///?} else if >=1.21.2 {
        /*return state instanceof SheepRenderState sheep && (sheep.customName != null && "jeb_".equals(sheep.customName.getString()) || sheep.woolColor != DyeColor.WHITE);
        *///?} else {
        /*return state instanceof Sheep sheep && (sheep.hasCustomName() && "jeb_".equals(sheep.getName().getString()) || sheep.getColor() != DyeColor.WHITE);
        *///?}
    }

    // ------------------------------------------------------------------ what mobs wear

    //? if >=1.21.2 {
    private static boolean isSmall(TropicalFishRenderState fish) {
        //? if >=1.21.5 {
        return fish.pattern.base() == TropicalFish.Base.SMALL;
        //?} else
        /*return fish.variant.base() == TropicalFish.Base.SMALL;*/
    }

    private static void setSmall(TropicalFishRenderState fish, boolean small) {
        if (isSmall(fish) == small) return;
        TropicalFish.Pattern pattern = small ? TropicalFish.Pattern.KOB : TropicalFish.Pattern.FLOPPER;
        //? if >=1.21.5 {
        fish.pattern = pattern;
        //?} else
        /*fish.variant = pattern;*/
    }
    //?} else
    /*private static boolean isSmall(TropicalFish fish) { return fish.getVariant().base() == TropicalFish.Base.SMALL; }*/

    /** @return null if it can't be painted on its own */
    public static @Nullable MobLayer layerOf(RenderLayer<?, ?> layer, Object state) {
        if (layer instanceof SheepWoolLayer) return MobLayer.WOOL;
        if (layer instanceof SlimeOuterLayer) return MobLayer.OUTSIDE;
        if (layer instanceof DrownedOuterLayer || layer instanceof SkeletonClothingLayer<?, ?>) return MobLayer.CLOTHES;
        //? if >=26.4
        if (layer instanceof FrostbiteOuterLayer) return MobLayer.CLOTHES;
        if (layer instanceof HorseMarkingLayer) return MobLayer.MARKINGS;
        if (layer instanceof WolfCollarLayer || layer instanceof CatCollarLayer) return MobLayer.COLLAR;
        if (layer instanceof TropicalFishPatternLayer && state instanceof /*? if >=1.21.2 {*/TropicalFishRenderState/*?} else {*//*TropicalFish*//*?}*/ fish) return isSmall(fish) ? MobLayer.SMALL_PATTERN : MobLayer.LARGE_PATTERN;
        return null;
    }

    /** Layers that are part of the normal look of a mob, like wool and glowing eyes. Armour, held items and such aren't. */
    public static boolean isPartOfLook(RenderLayer<?, ?> layer, Object state) {
        //? if >=26.2
        if (layer instanceof SulfurCubeInnerLayer) return !(state instanceof SulfurCubeRenderState cube) || cube.containedBlock.isEmpty();
        //? if >=1.21.5
        if (layer instanceof SheepWoolUndercoatLayer) return true;
        return layer instanceof TropicalFishPatternLayer || layerOf(layer, state) != null || layer instanceof EyesLayer || layer instanceof LivingEntityEmissiveLayer || layer instanceof BreezeEyesLayer
                || layer instanceof BreezeWindLayer || layer instanceof VillagerProfessionLayer || layer instanceof IronGolemCrackinessLayer;
    }

    // ------------------------------------------------------------------ for the painter

    /** Draws a mob that stands still, and wears this if it isn't null. Nothing shows up, MobShape just gets its model. @return false if the mob is drawn in another way */
    //? if >=1.21.2 {
    @SuppressWarnings("unchecked")
    public static <T extends Entity, S extends EntityRenderState> boolean draw(Entity entity, @Nullable MobLayer layer) {
        var renderer = (EntityRenderer<T, S>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if (!(renderer instanceof LivingEntityRenderer<?, ?, ?>) && !(renderer instanceof AbstractBoatRenderer)) return false;
        S state = renderer.createRenderState((T) entity, 1f);
        if (state instanceof LivingEntityRenderState s) {
            s.bodyRot = s.yRot = s.xRot = 0;
            s.walkAnimationPos = s.walkAnimationSpeed = 0;
            s.deathTime = 0;
            s.scale = 1;
            s.pose = Pose.STANDING;
            s.isFullyFrozen = s.isUpsideDown = s.isAutoSpinAttack = false;
        } else if (state instanceof BoatRenderState s) {
            s.yRot = s.hurtTime = s.bubbleAngle = 0;
            s.rowingTimeLeft = s.rowingTimeRight = 0;
        } else return false;
        if (layer != null) wear(state, layer);
        state.isInvisible = false;
        state.nameTag = null;
        //? if >=1.21.6 {
        state.leashStates = null;
        //?} else if >=1.21.2
        /*state.leashState = null;*/
        //? if >=1.21.9 {
        renderer.submit(state, new PoseStack(), new SubmitNodeStorage(), new CameraRenderState());
        //?} else {
        /*renderer.render(state, new PoseStack(), type -> new ModelBuffers.Nothing(), LightTexture.FULL_BRIGHT);
        *///?}
        return true;
    }

    /** Not every mob of this kind has one, but it can be needed without one of those around. */
    private static void wear(EntityRenderState state, MobLayer layer) {
        switch (state) {
            case SheepRenderState s -> s.isSheared = false;
            case HorseRenderState s when s.markings == Markings.NONE -> s.markings = Markings.WHITE;
            case WolfRenderState s when s.collarColor == null -> s.collarColor = DyeColor.RED;
            case CatRenderState s when s.collarColor == null -> s.collarColor = DyeColor.RED;
            case TropicalFishRenderState s -> setSmall(s, layer == MobLayer.SMALL_PATTERN);
            default -> {}
        }
    }
    //?} else {
    /*@SuppressWarnings("unchecked")
    public static <T extends Entity> boolean draw(Entity entity, @Nullable MobLayer layer) {
        var renderer = (EntityRenderer<T>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if (!(renderer instanceof LivingEntityRenderer<?, ?>) && !(renderer instanceof BoatRenderer)) return false;
        // another one that looks the same, because the real one shouldn't change
        Entity still = PaintCompat.create(PaintCompat.kind(entity), entity.level());
        if (still == null) return false;
        still.getEntityData().assignValues(entity.getEntityData().getNonDefaultValues());
        still.setId(entity.getId());
        still.setPose(Pose.STANDING);
        still.setInvisible(false);
        still.setCustomName(null);
        still.setTicksFrozen(0);
        still.setYRot(0);
        still.setXRot(0);
        still.setOldPosAndRot();
        if (still instanceof LivingEntity mob) mob.yBodyRot = mob.yBodyRotO = mob.yHeadRot = mob.yHeadRotO = 0;
        if (still instanceof Boat boat) {
            boat.setHurtTime(0);
            boat.setDamage(0);
        }
        if (layer != null) wear(still, layer);
        renderer.render((T) still, 0, 1, new PoseStack(), type -> new ModelBuffers.Nothing(), LightTexture.FULL_BRIGHT);
        return true;
    }

    /^* Not every mob of this kind has one, but it can be needed without one of those around. ^/
    private static void wear(Entity entity, MobLayer layer) {
        switch (entity) {
            case Sheep sheep -> sheep.setSheared(false);
            case Horse horse when horse.getMarkings() == Markings.NONE -> {
                CompoundTag data = new CompoundTag();
                horse.addAdditionalSaveData(data);
                data.putInt("Variant", data.getInt("Variant") & 0xFF | Markings.WHITE.getId() << 8);
                horse.readAdditionalSaveData(data);
            }
            case TropicalFish fish when isSmall(fish) != (layer == MobLayer.SMALL_PATTERN) -> fish.setVariant(layer == MobLayer.SMALL_PATTERN ? TropicalFish.Pattern.KOB : TropicalFish.Pattern.FLOPPER);
            case TamableAnimal animal -> animal.setTame(true, false); // gives it a collar
            default -> {}
        }
    }
    *///?}
}
