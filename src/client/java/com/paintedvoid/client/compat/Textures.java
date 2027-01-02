package com.paintedvoid.client.compat;

import com.mojang.blaze3d.platform.NativeImage;
//? if >=1.21.5
import com.mojang.blaze3d.systems.RenderSystem;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.mixin.SpriteContentsAccessor;
//? if <1.21.5
/*import com.paintedvoid.client.mixin.TextureAtlasAccessor;*/
import net.minecraft.client.Minecraft;
//? if >=26.4 {
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
import net.minecraft.client.renderer.texture.MipmapGenerator;
//? if >=1.21.11
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
//? if <1.21.2
/*import net.minecraft.core.registries.BuiltInRegistries;*/
//? if >=1.21.9
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
//? if <1.21.9
/*import net.minecraft.server.packs.resources.ResourceMetadata;*/

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Pictures that the graphics card can use. */
public final class Textures {
    private Textures() {}

    // ------------------------------------------------------------------ files of the game

    //? if >=26.1 {
    public static final Identifier SHIELD = Identifier.withDefaultNamespace("textures/entity/shield/shield_base_nopattern.png");
    //?} else
    /*public static final Identifier SHIELD = Identifier.withDefaultNamespace("textures/entity/shield_base_nopattern.png");*/

    /** @param set like "minecraft:iron" */
    public static Identifier armor(Identifier set, boolean leggings) {
        //? if >=1.21.2 {
        return set.withPath(name -> "textures/entity/equipment/" + (leggings ? "humanoid_leggings/" : "humanoid/") + name + ".png");
        //?} else {
        /*// see PaintCompat.armor
        var material = BuiltInRegistries.ARMOR_MATERIAL.get(set.equals(Identifier.withDefaultNamespace("turtle_scute")) ? Identifier.withDefaultNamespace("turtle") : set);
        return material == null || material.layers().isEmpty() ? set : material.layers().getFirst().texture(leggings);
        *///?}
    }

    // ------------------------------------------------------------------ textures of our own

    //? if >=26.4 {
    private static final Map<Identifier, TextureResources> OWN = new HashMap<>();
    //?} else {
    /*private static final Map<Identifier, DynamicTexture> OWN = new HashMap<>();
    *///?}

    /** From now on, the game can draw the image as a texture with this name. It replaces the one that had the name before, and closes the image. */
    public static synchronized void add(Identifier id, NativeImage img) {
        remove(id);
        //? if >=26.4 {
        try (img) {
            TextureResources texture = TextureResources.from2dImage(id::toString, img);
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
            OWN.put(id, texture);
        }
        //?} else {
        /*//? if >=1.21.5 {
        DynamicTexture texture = new DynamicTexture(id::toString, img);
        //?} else {
        /^DynamicTexture texture = new DynamicTexture(img);
        ^///?}
        Minecraft.getInstance().getTextureManager().register(id, texture);
        OWN.put(id, texture);
        *///?}
    }

    public static synchronized void remove(Identifier id) {
        var texture = OWN.remove(id);
        if (texture == null) return;
        Minecraft.getInstance().getTextureManager().release(id);
        texture.close();
    }

    // ------------------------------------------------------------------ the textures of blocks and items

    public static TextureAtlas blocks() {
        //? if >=1.21.9 {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        //?} else {
        /*return Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        *///?}
    }

    /** Where the normal textures of items are. */
    public static TextureAtlas items() {
        //? if >=1.21.11 {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS);
        //?} else {
        /*return blocks();
        *///?}
    }

    /** The first frame of a texture. */
    public static NativeImage image(TextureAtlasSprite sprite) { return ((SpriteContentsAccessor) sprite.contents()).paintedvoid$getImage(); }

    public static SpriteContents sprite(Identifier name, int width, int height, NativeImage img) {
        //? if >=1.21.9 {
        return new SpriteContents(name, new FrameSize(width, height), img);
        //?} else {
        /*return new SpriteContents(name, new FrameSize(width, height), img, ResourceMetadata.EMPTY);
        *///?}
    }

    /** With its mipmaps, which the game would have to work out otherwise. */
    public static SpriteContents sprite(Identifier name, int width, int height, NativeImage[] levels) {
        SpriteContents contents = sprite(name, width, height, levels[0]);
        ((SpriteContentsAccessor) contents).paintedvoid$setMipmaps(levels);
        return contents;
    }

    /** Leaves out the smallest ones if there are more than this. */
    public static void cutMipmaps(SpriteContents contents, int levels) {
        NativeImage[] all = ((SpriteContentsAccessor) contents).paintedvoid$getMipmaps();
        if (all.length <= levels) return;
        for (int i = levels; i < all.length; i++) all[i].close();
        ((SpriteContentsAccessor) contents).paintedvoid$setMipmaps(Arrays.copyOf(all, levels));
    }

    /** A place in the atlas that isn't a sprite for the game. */
    public static class Tile extends TextureAtlasSprite {
        /** @param x where it is with its border */
        protected Tile(TextureAtlasSprite in, SpriteContents contents, int atlasWidth, int atlasHeight, int x, int y, int border) {
            //? if >=1.21.11 {
            super(in.atlasLocation(), contents, atlasWidth, atlasHeight, x, y, border);
            //?} else {
            /*super(in.atlasLocation(), contents, atlasWidth, atlasHeight, x + border, y + border);
            *///?}
        }
    }

    /** How many pixels around a normal sprite belong to it. */
    public static int border(TextureAtlasSprite sprite, int atlasWidth) {
        //? if >=1.21.11 {
        return Math.round(sprite.getU0() * atlasWidth) - sprite.getX();
        //?} else {
        /*return 0;
        *///?}
    }

    public static NativeImage[] mipmaps(NativeImage img, int levels) {
        Identifier name = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "painting");
        //? if >=26.1 {
        return MipmapGenerator.generateMipLevels(name, new NativeImage[]{img}, levels - 1, MipmapStrategy.AUTO, 0f, img.computeTransparency());
        //?} elif >=1.21.11 {
        /*return MipmapGenerator.generateMipLevels(name, new NativeImage[]{img}, levels - 1, MipmapStrategy.AUTO, 0f);
        *///?} else {
        /*return MipmapGenerator.generateMipLevels(new NativeImage[]{img}, levels - 1);
        *///?}
    }

    /** How many sizes of the atlas there are. */
    public static int mipLevels(TextureAtlas atlas) {
        //? if >=26.4 {
        return atlas.getTexture().texture().getMipLevels();
        //?} elif >=1.21.5 {
        /*return atlas.getTexture().getMipLevels();
        *///?} else {
        /*return ((TextureAtlasAccessor) atlas).paintedvoid$getMipLevel() + 1;
        *///?}
    }

    /** Replaces a part of the atlas. @param levels the same picture in all sizes, which are closed */
    public static void upload(TextureAtlas atlas, NativeImage[] levels, int x, int y) {
        //? if >=1.21.5
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        //? if <1.21.5
        /*atlas.bind();*/
        for (int i = 0; i < levels.length; i++) {
            int atX = x >> i, atY = y >> i;
            //? if >=26.4 {
            levels[i].writeToGpuTexture(encoder, atlas.getTexture().texture(), i, 0, atX, atY);
            //?} elif >=26.2 {
            /*encoder.writeToTexture(atlas.getTexture(), levels[i], i, 0, atX, atY);
            *///?} elif >=1.21.6 {
            /*encoder.writeToTexture(atlas.getTexture(), levels[i], i, 0, atX, atY, levels[i].getWidth(), levels[i].getHeight(), 0, 0);
            *///?} elif >=1.21.5 {
            /*encoder.writeToTexture(atlas.getTexture(), levels[i], i, atX, atY, levels[i].getWidth(), levels[i].getHeight(), 0, 0);
            *///?} elif >=1.21.4 {
            /*levels[i].upload(i, atX, atY, 0, 0, levels[i].getWidth(), levels[i].getHeight(), false);
            *///?} else {
            /*levels[i].upload(i, atX, atY, 0, 0, levels[i].getWidth(), levels[i].getHeight(), levels.length > 1, false);
            *///?}
            levels[i].close();
        }
    }
}
