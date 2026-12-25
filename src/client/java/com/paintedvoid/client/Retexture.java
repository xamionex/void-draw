package com.paintedvoid.client;

import com.mojang.blaze3d.platform.Transparency;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Moves a quad's UVs from its vanilla sprite onto a painted face, and drops biome tinting. */
public final class Retexture {
    private Retexture() {}

    public static BakedQuad quad(BakedQuad q, Material.Baked to) {
        return quad(q, to, uv(q));
    }

    /** The UVs of each corner, from 0 to 1 across the sprite. */
    static float[][] uv(BakedQuad q) {
        TextureAtlasSprite from = q.materialInfo().sprite();
        float du = from.getU1() - from.getU0(), dv = from.getV1() - from.getV0();
        float[][] uv = new float[4][];
        for (int v = 0; v < 4; v++) {
            float u = UVPair.unpackU(q.packedUV(v)), w = UVPair.unpackV(q.packedUV(v));
            uv[v] = new float[]{du == 0 ? 0 : (u - from.getU0()) / du, dv == 0 ? 0 : (w - from.getV0()) / dv};
        }
        return uv;
    }

    /** Same, but with new UVs for each corner. */
    public static BakedQuad quad(BakedQuad q, Material.Baked to, float[][] uv) {
        BakedQuad.MaterialInfo m = q.materialInfo();
        long[] packed = new long[4];
        for (int v = 0; v < 4; v++) packed[v] = UVPair.pack(to.sprite().getU(uv[v][0]), to.sprite().getV(uv[v][1]));
        // painted blocks can have see-through pixels, so they're drawn as cutout (or stay translucent)
        Transparency transparency = m.layer().translucent() ? Transparency.TRANSLUCENT : Transparency.TRANSPARENT;
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), packed[0], packed[1], packed[2], packed[3], q.direction(),
                BakedQuad.MaterialInfo.of(to, transparency, -1, m.shadeDirectionOverride(), m.lightEmission()));
    }

    public static List<BakedQuad> quads(List<BakedQuad> in, Function<BakedQuad, Material.Baked> faceOf) {
        List<BakedQuad> out = new ArrayList<>(in.size());
        for (BakedQuad q : in) out.add(quad(q, faceOf.apply(q)));
        return out;
    }
}
