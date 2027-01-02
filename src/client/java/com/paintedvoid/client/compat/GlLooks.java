package com.paintedvoid.client.compat;

//? if <26.3 {
/*//? if >=1.21.5
import com.mojang.blaze3d.opengl.GlTexture;
import com.paintedvoid.client.LookData;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryStack;
*///?}

/** Hands the looks to OpenGL itself, for programs that weren't made by the game: all of them before 26.2, and the ones of shader packs on 26.2. */
public final class GlLooks {
    private GlLooks() {}

    //? if <26.3 {
    /*/^* These are far behind the ones that the game and other mods use, so what's there stays there. ^/
    private static int buffer, unit;
    private static int looks, onlySky;

    /^* Whoever made a program, whether it's the game, Sodium or Iris: if it has our names in it, it gets our data from now on. ^/
    public static void connect(int program) {
        if (GL33C.glGetProgrami(program, GL33C.GL_LINK_STATUS) == 0) return;
        boolean isFromPack = OldIrisLooks.connect(program);
        //? if >=26.2
        if (!isFromPack) return;
        if (unit == 0) {
            buffer = GL33C.glGetInteger(GL33C.GL_MAX_UNIFORM_BUFFER_BINDINGS) - 1;
            unit = GL33C.glGetInteger(GL33C.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS) - 1;
        }
        int block = GL33C.glGetUniformBlockIndex(program, LookUniforms.UNIFORM), sheet = GL33C.glGetUniformLocation(program, LookUniforms.SAMPLER);
        if (block != GL33C.GL_INVALID_INDEX) GL33C.glUniformBlockBinding(program, block, buffer);
        if (sheet >= 0) set(program, sheet, unit);
    }

    /^* Changes a number in a program, whichever one is used at the moment. ^/
    static void set(int program, int place, int value) {
        int before = GL33C.glGetInteger(GL33C.GL_CURRENT_PROGRAM);
        if (before != 0 && GL33C.glGetProgrami(before, GL33C.GL_DELETE_STATUS) != 0) before = 0; // it's gone as soon as another one is used
        if (before != program) GL33C.glUseProgram(program);
        GL33C.glUniform1i(place, value);
        if (before != program) GL33C.glUseProgram(before);
    }

    /^* Once per frame, before anything that needs it is drawn. ^/
    static void update(LookData.View view) {
        if (unit == 0) return;
        LookData.uploadSheet();
        int before = GL33C.glGetInteger(GL33C.GL_UNIFORM_BUFFER_BINDING), active = GL33C.glGetInteger(GL33C.GL_ACTIVE_TEXTURE);
        looks = write(looks, view, false);
        onlySky = write(onlySky, view, true);
        GL33C.glBindBufferBase(GL33C.GL_UNIFORM_BUFFER, buffer, looks);
        GL33C.glBindBuffer(GL33C.GL_UNIFORM_BUFFER, before);
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0 + unit);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, sheet());
        for (int filter : new int[]{GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_TEXTURE_MAG_FILTER}) GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, filter, GL33C.GL_NEAREST);
        GL33C.glActiveTexture(active);
    }

    private static int write(int id, LookData.View view, boolean onlySky) {
        if (id == 0) id = GL33C.glGenBuffers();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = stack.malloc(LookData.SIZE);
            LookData.write(data, view, onlySky);
            GL33C.glBindBuffer(GL33C.GL_UNIFORM_BUFFER, id);
            GL33C.glBufferData(GL33C.GL_UNIFORM_BUFFER, data.flip(), GL33C.GL_DYNAMIC_DRAW);
        }
        return id;
    }

    private static int sheet() {
        var texture = Minecraft.getInstance().getTextureManager().getTexture(LookData.SHEET);
        //? if >=1.21.5 {
        return ((GlTexture) texture.getTexture()).glId();
        //?} else {
        /^return texture.getId();
        ^///?}
    }

    static void use(boolean onlySky) {
        if (unit == 0) return;
        int before = GL33C.glGetInteger(GL33C.GL_UNIFORM_BUFFER_BINDING);
        GL33C.glBindBufferBase(GL33C.GL_UNIFORM_BUFFER, buffer, onlySky ? GlLooks.onlySky : looks);
        GL33C.glBindBuffer(GL33C.GL_UNIFORM_BUFFER, before);
    }
    *///?}
}
