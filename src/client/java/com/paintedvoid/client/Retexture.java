package com.paintedvoid.client;

import com.paintedvoid.client.compat.BakedQuads;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Moves a quad's UVs from its vanilla sprite onto a painted face, and drops biome tinting. */
public final class Retexture {
    private Retexture() {}

    public static BakedQuad quad(BakedQuad q, TextureAtlasSprite to) {
        return quad(q, to, uv(q));
    }

    /** The UVs of each corner, from 0 to 1 across the sprite. */
    static float[][] uv(BakedQuad q) {
        TextureAtlasSprite from = BakedQuads.sprite(q);
        float du = from.getU1() - from.getU0(), dv = from.getV1() - from.getV0();
        float[][] uv = new float[4][];
        for (int i = 0; i < 4; i++) uv[i] = new float[]{du == 0 ? 0 : (BakedQuads.u(q, i) - from.getU0()) / du, dv == 0 ? 0 : (BakedQuads.v(q, i) - from.getV0()) / dv};
        return uv;
    }

    /** Same, but with new UVs for each corner. */
    public static BakedQuad quad(BakedQuad q, TextureAtlasSprite to, float[][] uv) {
        float[][] at = new float[4][];
        for (int i = 0; i < 4; i++) at[i] = new float[]{to.getU(uv[i][0]), to.getV(uv[i][1])};
        return BakedQuads.retexture(q, to, at);
    }

    public static List<BakedQuad> quads(List<BakedQuad> in, Function<BakedQuad, TextureAtlasSprite> faceOf) {
        List<BakedQuad> out = new ArrayList<>(in.size());
        for (BakedQuad q : in) out.add(quad(q, faceOf.apply(q)));
        return out;
    }
}
