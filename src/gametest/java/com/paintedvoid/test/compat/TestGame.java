package com.paintedvoid.test.compat;

//? if <1.21.9
/*import com.mojang.blaze3d.opengl.GlStateManager;*/
import com.mojang.blaze3d.platform.InputConstants;
//? if >=1.21.9
import com.paintedvoid.test.mixin.KeyboardHandlerInvoker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
//? if <1.21.11
/*import net.minecraft.client.GraphicsStatus;*/
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
//? if >=1.21.9 {
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
//?}
//? if >=1.21.11
import net.minecraft.client.TextureFilteringMethod;
//? if >=1.21.9
import net.minecraft.client.input.KeyEvent;
//? if >=1.21.2 {
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
//?} else
/*import net.minecraft.client.ParticleStatus;*/
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
//? if >=1.21.2
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
//? if >=26.3 {
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLVideo;
//?} else
/*import org.lwjgl.glfw.GLFW;*/
//? if <1.21.9
/*import org.lwjgl.opengl.GL33C;*/

//? if >=1.21.11
import java.util.Arrays;
import java.util.List;

/** What only these tests need that works differently in other versions. */
public final class TestGame {
    private TestGame() {}

    /** Presses a key together with Ctrl. The newer test tools never send any modifiers. */
    public static void ctrl(ClientGameTestContext context, int key) {
        //? if >=1.21.9 {
        context.runOnClient(client -> {
            //? if >=26.3 {
            int keycode = SDLKeyboard.SDL_GetKeyFromScancode(key, (short) 0, false), control = 64;
            //?} else
            /*int keycode = GLFW.glfwGetKeyScancode(key), control = GLFW.GLFW_MOD_CONTROL;*/
            for (int action : new int[] {InputConstants.PRESS, InputConstants.RELEASE})
                ((KeyboardHandlerInvoker) client.keyboardHandler).invokeKeyPress(client.getWindow().handle(), action, new KeyEvent(key, keycode, control/*? if >=26.4 {*/, false/*?}*/));
        });
        //?} else {
        /*context.getInput().holdControl(); // some keys look at what's held, and the others at what comes with them
        context.runOnClient(client -> {
            for (int action : new int[] {InputConstants.PRESS, InputConstants.RELEASE})
                client.keyboardHandler.keyPress(client.getWindow().getWindow(), key, GLFW.glfwGetKeyScancode(key), action, GLFW.GLFW_MOD_CONTROL);
        });
        context.getInput().releaseControl();
        *///?}
    }

    /** Selects the place of the light texture, as if something with light was drawn last. Since 1.21.9, mods can't get that wrong. */
    public static void selectLightTexture() {
        //? if <1.21.9
        /*GlStateManager._activeTexture(GL33C.GL_TEXTURE2);*/
    }

    /** What's wrong if the game thinks that another place for textures is selected than OpenGL, otherwise nothing. */
    public static String wrongTexturePlace() {
        //? if <1.21.9 {
        /*int game = GlStateManager._getActiveTexture() - GL33C.GL_TEXTURE0, real = GL33C.glGetInteger(GL33C.GL_ACTIVE_TEXTURE) - GL33C.GL_TEXTURE0;
        if (game != real) return game + " instead of " + real;
        *///?}
        return "";
    }

    public static void selectSlot(Minecraft client, int slot) {
        //? if >=1.21.5 {
        client.player.getInventory().setSelectedSlot(slot);
        //?} else
        /*client.player.getInventory().selected = slot;*/
    }

    public static boolean isVisible(AbstractWidget widget) {
        //? if >=26.4 {
        return widget.isVisible();
        //?} else
        /*return widget.visible;*/
    }

    public static void press(AbstractButton button) {
        //? if >=1.21.9 {
        button.onPress(null);
        //?} else {
        /*button.onPress();
        *///?}
    }

    /** With the left mouse button. */
    public static void click(AbstractWidget widget, double x, double y) {
        //? if >=1.21.9 {
        widget.onClick(new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0)), false);
        //?} else {
        /*widget.onClick(x, y);
        *///?}
    }

    /** Builds all chunks again, as after a change of the graphics options. */
    public static void reloadChunks(Minecraft client) {
        //? if >=26.2 {
        client.levelExtractor.allChanged();
        //?} else
        /*client.levelRenderer.allChanged();*/
    }

    /** The ways in which textures can be filtered, which there's only one of before 1.21.11. */
    public static List<String> textureFilterings() {
        //? if >=1.21.11 {
        return Arrays.stream(TextureFilteringMethod.values()).map(Enum::name).toList();
        //?} else
        /*return List.of("NONE");*/
    }

    public static void setTextureFiltering(Minecraft client, String method) {
        //? if >=1.21.11 {
        client.options.textureFiltering().set(TextureFilteringMethod.valueOf(method));
        client.options.maxAnisotropyBit().set(3);
        //?}
    }

    /** Can you look through leaves? */
    public static void setCutoutLeaves(Minecraft client, boolean on) {
        //? if >=1.21.11 {
        client.options.cutoutLeaves().set(on);
        //?} else {
        /*client.options.graphicsMode().set(on ? GraphicsStatus.FANCY : GraphicsStatus.FAST);
        reloadChunks(client);
        *///?}
    }

    /** Draws water, clouds and such things separately and sorts them for every pixel. */
    public static void setImprovedTransparency(Minecraft client, boolean on) {
        //? if >=1.21.11 {
        client.options.improvedTransparency().set(on);
        //?} else {
        /*client.options.graphicsMode().set(on ? GraphicsStatus.FABULOUS : GraphicsStatus.FANCY);
        reloadChunks(client);
        *///?}
    }

    /** What other programs can at least have a copied picture as. */
    public static List<String> clipboardTypes() {
        //? if >=26.3 {
        return List.of("image/png", "image/bmp");
        //?} else
        /*return List.of("image/png");*/
    }

    /** xclip doesn't say how large a big picture is, and Java can't read it then. */
    public static int photoWidth() {
        //? if >=26.3 {
        return 3200;
        //?} else
        /*return 320;*/
    }

    /** What shows the window, like "x11". */
    public static String videoDriver() {
        //? if >=26.3 {
        return SDLVideo.SDL_GetCurrentVideoDriver();
        //?} else
        /*return GLFW.glfwGetPlatform() == GLFW.GLFW_PLATFORM_X11 ? "x11" : "another one";*/
    }

    /** Any kind of entity, or null if it can't be made here. */
    public static Entity create(EntityType<?> type, Level level) { return type.create(level/*? if >=1.21.2 {*/, EntitySpawnReason.LOAD/*?}*/); }

    public static void hurt(Entity entity, DamageSource source, float damage) {
        //? if >=1.21.2 {
        entity.hurtServer((ServerLevel) entity.level(), source, damage);
        //?} else
        /*entity.hurt(source, damage);*/
    }

    public static void fewParticles(Minecraft client) { client.options.particles().set(ParticleStatus.MINIMAL); }
}
