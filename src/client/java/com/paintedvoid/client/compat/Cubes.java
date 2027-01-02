package com.paintedvoid.client.compat;

//? if <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
*///?}
import net.minecraft.client.model.geom.ModelPart;

import java.util.ArrayList;
import java.util.List;

/** The boxes that models are made of. */
public final class Cubes {
    private Cubes() {}

    /**
     * One side of a box.
     * @param corners four points, in the same unit as the box
     * @param uv where those are in the texture, from 0 to 1
     */
    public record Side(float[][] corners, float[][] uv, float nx, float ny, float nz) {}

    public static List<Side> sides(ModelPart.Cube cube) {
        List<Side> out = new ArrayList<>();
        //? if >=1.21.2 {
        for (ModelPart.Polygon polygon : cube.polygons) {
            float[][] corners = new float[4][], uv = new float[4][];
            for (int i = 0; i < 4; i++) {
                ModelPart.Vertex v = polygon.vertices()[i];
                //? if >=1.21.9 {
                corners[i] = new float[]{v.x(), v.y(), v.z()};
                //?} else {
                /*corners[i] = new float[]{v.pos().x(), v.pos().y(), v.pos().z()};
                *///?}
                uv[i] = new float[]{v.u(), v.v()};
            }
            out.add(new Side(corners, uv, polygon.normal().x(), polygon.normal().y(), polygon.normal().z()));
        }
        //?} else {
        /*// its sides aren't public here, but it draws them one after the other
        cube.compile(new PoseStack().last(), new VertexConsumer() {
            private float[][] corners = new float[4][], uv = new float[4][];
            private int count;

            @Override
            public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
                corners[count] = new float[]{x * 16, y * 16, z * 16};
                uv[count] = new float[]{u, v};
                if (++count < 4) return;
                out.add(new Side(corners, uv, nx, ny, nz));
                corners = new float[4][];
                uv = new float[4][];
                count = 0;
            }

            @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
            @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
            @Override public VertexConsumer setUv(float u, float v) { return this; }
            @Override public VertexConsumer setUv1(int u, int v) { return this; }
            @Override public VertexConsumer setUv2(int u, int v) { return this; }
            @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        }, 0, 0, -1);
        *///?}
        return out;
    }
}
