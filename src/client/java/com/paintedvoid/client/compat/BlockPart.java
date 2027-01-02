package com.paintedvoid.client.compat;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import java.util.ArrayList;
import java.util.List;

/**
 * A part of the normal model of a block.
 *
 * @param general the sides that aren't hidden by a neighbor
 * @param outside the ones on the outside of the block, which can be
 * @param particle the texture of its particles
 */
public record BlockPart(List<BakedQuad> general, List<BakedQuad> outside, TextureAtlasSprite particle) {
    public List<BakedQuad> quads() { return join(general, outside); }

    public List<BakedQuad> quadsOutsideFirst() { return join(outside, general); }

    private static List<BakedQuad> join(List<BakedQuad> first, List<BakedQuad> second) {
        List<BakedQuad> out = new ArrayList<>(first);
        out.addAll(second);
        return out;
    }
}
