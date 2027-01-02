package com.paintedvoid.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
//? if >=1.21.9
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
//? if <1.21.2
/*import org.apache.commons.lang3.ArrayUtils;*/

//? if <1.21.9 {
/*import java.util.ArrayList;
import java.util.List;
*///?}

/** A model that the game is about to draw, with everything that says where and how it stands. */
public final class PosedModel {
    //? if <1.21.2 {
    /*/^* Here the game draws every part of some models on its own, so each one has to know where it belongs (see ModelMixin). ^/
    public interface Named {
        void paintedvoid$putInto(Named parent, String name);

        String[] paintedvoid$path();
    }
    *///?}

    /** @param path the names of the parts that it's in */
    public interface CubeAction { void accept(String[] path, PoseStack.Pose pose, ModelPart.Cube cube); }

    //? if >=1.21.9 {
    final Model<Object> model;
    final Object state;
    final PoseStack pose;

    @SuppressWarnings("unchecked")
    public <S> PosedModel(Model<? super S> model, S state, PoseStack pose) {
        this.model = (Model<Object>) model;
        this.state = state;
        this.pose = pose;
    }

    /** What it's made of, or the first part if there are several. */
    public ModelPart part() { return model.root(); }

    /** Models are used again and again, so this has to come before anything that looks at their parts. The position stays as it is now. */
    public PosedModel standStill() {
        model.setupAnim(state);
        return new PosedModel(model, state, copy(pose));
    }

    /** Some are drawn in several steps. Here they come in one, and what's drawn after it isn't a part of it. */
    public PosedModel with(PosedModel next) { return this; }

    /** All boxes that show. */
    public void eachCube(CubeAction action) { eachCube(model.root(), pose, action); }
    //?} else {
    /*record Part(ModelPart part, PoseStack pose) {}

    final List<Part> parts = new ArrayList<>();

    public PosedModel(ModelPart part, PoseStack pose) { parts.add(new Part(part, pose)); }

    private PosedModel(List<Part> parts) { this.parts.addAll(parts); }

    /^* What it's made of, or the first part if there are several. ^/
    public ModelPart part() { return parts.getFirst().part; }

    /^* The position stays as it is now. ^/
    public PosedModel standStill() { return new PosedModel(parts.stream().map(p -> new Part(p.part, copy(p.pose))).toList()); }

    /^* Some are drawn in several steps. ^/
    public PosedModel with(PosedModel next) {
        PosedModel both = new PosedModel(parts);
        both.parts.addAll(next.parts);
        return both;
    }

    /^* All boxes that show. ^/
    public void eachCube(CubeAction action) { for (Part p : parts) eachCube(p.part, p.pose, action); }
    *///?}

    private static PoseStack copy(PoseStack pose) {
        PoseStack out = new PoseStack();
        out.last().pose().set(pose.last().pose());
        out.last().normal().set(pose.last().normal());
        return out;
    }

    private static void eachCube(ModelPart root, PoseStack pose, CubeAction action) {
        root.visit(pose, (at, path, index, cube) -> {
            String[] names = path.isEmpty() ? new String[0] : path.substring(1).split("/");
            if (!isShown(root, names)) return;
            //? if <1.21.2
            /*names = ArrayUtils.addAll(((Named) (Object) root).paintedvoid$path(), names);*/
            action.accept(names, at, cube);
        });
    }

    private static boolean isShown(ModelPart part, String[] path) {
        if (!part.visible) return false;
        for (String name : path) {
            part = part.getChild(name);
            if (!part.visible) return false;
        }
        return !part.skipDraw;
    }
}
