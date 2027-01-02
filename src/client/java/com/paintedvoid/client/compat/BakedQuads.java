package com.paintedvoid.client.compat;

//? if >=26.1
import com.mojang.blaze3d.platform.Transparency;
//? if >=1.21.11
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
//? if >=26.1
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
//? if >=26.1
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** What the sides of block and item models consist of. */
public final class BakedQuads {
    private BakedQuads() {}

    public static TextureAtlasSprite sprite(BakedQuad q) {
        //? if >=26.1 {
        return q.materialInfo().sprite();
        //?} elif >=1.21.5 {
        /*return q.sprite();
        *///?} else {
        /*return q.getSprite();
        *///?}
    }

    public static Direction side(BakedQuad q) {
        //? if >=1.21.6 {
        return q.direction();
        //?} else {
        /*Direction side = q./^? if >=1.21.5 {^/direction()/^?} else {^//^¹getDirection()¹^//^?}^/;
        return side.getAxis() == Direction.Axis.X && isPlant(q) ? corner(q, 0).sub(corner(q, 1), new Vector3f()).cross(corner(q, 1).sub(corner(q, 2), new Vector3f())).z() < 0 ? Direction.NORTH : Direction.SOUTH : side;
        *///?}
    }

    //? if <1.21.6 {
    /*/^* Is it one of the crossed planes that plants consist of? They are exactly diagonal, and newer versions say that they face north and south. ^/
    private static boolean isPlant(BakedQuad q) {
        Vector3f across = corner(q, 0).sub(corner(q, 2), new Vector3f());
        return Math.abs(across.x) > 0.6f && Math.abs(Math.abs(across.x) - Math.abs(across.z)) < 0.001f;
    }
    *///?}

    //? if <1.21.11 {
    /*/^* Some plants have sides that nobody can see, as they have no height. ^/
    static boolean hasArea(BakedQuad q) {
        Vector3f corner = new Vector3f(corner(q, 1));
        return new Vector3f(corner(q, 0)).sub(corner).cross(new Vector3f(corner(q, 2)).sub(corner)).length() > 1e-5f;
    }
    *///?}

    /** @return which color the game adds, or -1 for none */
    public static int tintIndex(BakedQuad q) {
        //? if >=26.1 {
        return q.materialInfo().tintIndex();
        //?} elif >=1.21.5 {
        /*return q.tintIndex();
        *///?} else {
        /*return q.getTintIndex();
        *///?}
    }

    public static Vector3fc corner(BakedQuad q, int i) {
        //? if >=1.21.11 {
        return q.position(i);
        //?} else {
        /*int[] v = vertices(q);
        int at = i * v.length / 4;
        return new Vector3f(Float.intBitsToFloat(v[at]), Float.intBitsToFloat(v[at + 1]), Float.intBitsToFloat(v[at + 2]));
        *///?}
    }

    /** Is it where the block ends? */
    public static boolean isOutside(BakedQuad q) {
        Direction d = side(q);
        float at = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        for (int i = 0; i < 4; i++) if (Math.abs(corner(q, i).get(d.getAxis().ordinal()) - at) > 0.001f) return false;
        return true;
    }

    /** Where a corner is in the atlas. */
    public static float u(BakedQuad q, int i) {
        //? if >=1.21.11 {
        return UVPair.unpackU(q.packedUV(i));
        //?} else {
        /*int[] v = vertices(q);
        return Float.intBitsToFloat(v[i * v.length / 4 + UV]);
        *///?}
    }

    public static float v(BakedQuad q, int i) {
        //? if >=1.21.11 {
        return UVPair.unpackV(q.packedUV(i));
        //?} else {
        /*int[] v = vertices(q);
        return Float.intBitsToFloat(v[i * v.length / 4 + UV + 1]);
        *///?}
    }

    /**
     * The same side with another texture, which can have see-through pixels, and without the color of the biome.
     *
     * @param uv where each corner is in the atlas
     */
    public static BakedQuad retexture(BakedQuad q, TextureAtlasSprite to, float[][] uv) {
        //? if >=1.21.11
        long[] packed = pack(uv);
        //? if >=26.1 {
        BakedQuad.MaterialInfo m = q.materialInfo();
        Transparency transparency = m.layer().translucent() ? Transparency.TRANSLUCENT : Transparency.TRANSPARENT;
        //? if >=26.3 {
        var material = BakedQuad.MaterialInfo.of(new Material.Baked(to, false), transparency, -1, m.shadeDirectionOverride(), m.lightEmission());
        //?} else {
        /*var material = BakedQuad.MaterialInfo.of(new Material.Baked(to, false), transparency, -1, m.shade(), m.lightEmission());
        *///?}
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), packed[0], packed[1], packed[2], packed[3], q.direction(), material);
        //?} elif >=1.21.11 {
        /*return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), packed[0], packed[1], packed[2], packed[3], -1, q.direction(), to, q.shade(), q.lightEmission());
        *///?} else {
        /*int[] v = vertices(q).clone();
        for (int i = 0; i < 4; i++) {
            v[i * v.length / 4 + UV] = Float.floatToRawIntBits(uv[i][0]);
            v[i * v.length / 4 + UV + 1] = Float.floatToRawIntBits(uv[i][1]);
        }
        *///?}
        //? if >=1.21.5 && <1.21.11
        /*return new BakedQuad(v, -1, q.direction(), to, q.shade(), q.lightEmission());*/
        //? if >=1.21.2 && <1.21.5
        /*return new BakedQuad(v, -1, q.getDirection(), to, q.isShade(), q.getLightEmission());*/
        //? if <1.21.2
        /*return new BakedQuad(v, -1, q.getDirection(), to, q.isShade());*/
    }

    /** An item with the look of unpainted ones. Before 26.1 the whole item has one, see ItemLooks. */
    public static BakedQuad withItemLook(BakedQuad q, float[][] uv) {
        TextureAtlasSprite sprite = sprite(q);
        //? if >=26.1 {
        long[] packed = pack(uv);
        Identifier atlas = sprite.atlasLocation();
        //? if >=26.3 {
        var look = new BakedQuad.MaterialInfo(sprite, q.materialInfo().layer(), LookTypes.item(atlas), LookTypes.item(atlas), LookTypes.itemGlintSpecial(atlas), -1, null, 0);
        //?} else {
        /*var look = new BakedQuad.MaterialInfo(sprite, q.materialInfo().layer(), LookTypes.item(atlas), -1, true, 0);
        *///?}
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), packed[0], packed[1], packed[2], packed[3], q.direction(), look);
        //?} else {
        /*return retexture(q, sprite, uv);
        *///?}
    }

    /** A new side with a single color. @param corners counterclockwise as seen from the outside */
    public static BakedQuad create(Vector3f[] corners, float u, float v, Direction side, TextureAtlasSprite sprite) {
        //? if >=1.21.11
        long uv = UVPair.pack(u, v);
        //? if >=26.1 {
        //? if >=26.3 {
        var material = BakedQuad.MaterialInfo.of(new Material.Baked(sprite, false), Transparency.TRANSPARENT, -1, null, 0);
        //?} else {
        /*var material = BakedQuad.MaterialInfo.of(new Material.Baked(sprite, false), Transparency.TRANSPARENT, -1, true, 0);
        *///?}
        return new BakedQuad(corners[0], corners[1], corners[2], corners[3], uv, uv, uv, uv, side, material);
        //?} elif >=1.21.11 {
        /*return new BakedQuad(corners[0], corners[1], corners[2], corners[3], uv, uv, uv, uv, -1, side, sprite, true, 0);
        *///?} else {
        /*int[] out = new int[32];
        for (int i = 0; i < 4; i++) {
            int at = i * 8;
            out[at] = Float.floatToRawIntBits(corners[i].x);
            out[at + 1] = Float.floatToRawIntBits(corners[i].y);
            out[at + 2] = Float.floatToRawIntBits(corners[i].z);
            out[at + 3] = -1;
            out[at + UV] = Float.floatToRawIntBits(u);
            out[at + UV + 1] = Float.floatToRawIntBits(v);
            out[at + 7] = side.getStepX() * 127 & 0xFF | (side.getStepY() * 127 & 0xFF) << 8 | (side.getStepZ() * 127 & 0xFF) << 16;
        }
        *///?}
        //? if >=1.21.2 && <1.21.11
        /*return new BakedQuad(out, -1, side, sprite, true, 0);*/
        //? if <1.21.2
        /*return new BakedQuad(out, -1, side, sprite, true);*/
    }

    //? if >=1.21.11 {
    public static long[] pack(float[][] uv) {
        long[] out = new long[4];
        for (int i = 0; i < 4; i++) out[i] = UVPair.pack(uv[i][0], uv[i][1]);
        return out;
    }
    //?} else {
    /*/^* A corner is its position, color, place in the texture, light and direction. ^/
    private static final int UV = 4;

    private static int[] vertices(BakedQuad q) {
        //? if >=1.21.5 {
        return q.vertices();
        //?} else {
        /^return q.getVertices();
        ^///?}
    }
    *///?}
}
