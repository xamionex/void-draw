package com.paintedvoid.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
//? if >=26.3
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.OptionsList;
//? if <1.21.11
/*import net.minecraft.client.gui.components.StringWidget;*/
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
//? if >=1.21.11
import net.minecraft.server.permissions.Permissions;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** The same as Compat, for what only exists in the game of a player. */
public final class ClientCompat {
    private ClientCompat() {}

    // ------------------------------------------------------------------ screens

    /** @return null while playing */
    public static Screen screen() {
        //? if >=26.2 {
        return Minecraft.getInstance().gui.screen();
        //?} else {
        /*return Minecraft.getInstance().screen;
        *///?}
    }

    public static void open(Screen screen) {
        //? if >=26.2 {
        Minecraft.getInstance().gui.setScreen(screen);
        //?} else {
        /*Minecraft.getInstance().setScreen(screen);
        *///?}
    }

    /** Does the picture with the name of Mojang, or something like it, cover everything? */
    public static boolean isLoading() {
        //? if >=26.2 {
        return Minecraft.getInstance().gui.overlay() != null;
        //?} else {
        /*return Minecraft.getInstance().getOverlay() != null;
        *///?}
    }

    /** All buttons and so on of a screen of the game, where more can be added. */
    public static List<AbstractWidget> widgets(Screen screen) {
        //? if >=26.1 {
        return Screens.getWidgets(screen);
        //?} else {
        /*return Screens.getButtons(screen);
        *///?}
    }

    // ------------------------------------------------------------------ players and keys

    public static boolean isOperator(LocalPlayer player) {
        //? if >=1.21.11 {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        //?} else {
        /*return player.hasPermissions(2);
        *///?}
    }

    /** Is their arm moving, because they hit or used something? */
    public static boolean isSwinging(LocalPlayer player) {
        //? if >=26.3 {
        return player.getCurrentSwing() != null;
        //?} else {
        /*return player.swinging;
        *///?}
    }

    /** Above the hotbar. */
    public static void overlay(Component text) {
        //? if >=26.2 {
        Minecraft.getInstance().gui.hud.setOverlayMessage(text, false);
        //?} else {
        /*Minecraft.getInstance().gui.setOverlayMessage(text, false);
        *///?}
    }

    /** @param category the name of it is in key.category.(mod).(name) */
    public static KeyMapping registerKey(String name, int key, Identifier category) {
        //? if >=26.3 {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYBOARD, key, KeyMapping.Category.register(category)), KeyMappingContext.IN_GAME);
        //?} else if >=1.21.9 {
        /*return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYBOARD, key, KeyMapping.Category.register(category)));
        *///?} else {
        /*return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYBOARD, key, category.toLanguageKey("key.category")));
        *///?}
    }

    // ------------------------------------------------------------------ widgets

    public static boolean isVisible(AbstractWidget widget) {
        //? if >=26.4 {
        return widget.isVisible();
        //?} else {
        /*return widget.visible;
        *///?}
    }

    public static void setVisible(AbstractWidget widget, boolean visible) {
        //? if >=26.4 {
        widget.setVisible(visible);
        //?} else {
        /*widget.visible = visible;
        *///?}
    }

    /** A button that goes through these values. */
    public static <T> CycleButton<T> choice(Function<T, Component> label, T value, List<T> all, int x, int y, int width, Component name, Consumer<T> changed) {
        return choice(label, value, all).create(x, y, width, 20, name, (button, now) -> changed.accept(now));
    }

    /** The same, for everything else that it can do. */
    public static <T> CycleButton.Builder<T> choice(Function<T, Component> label, T value, List<T> all) {
        //? if >=1.21.11 {
        return CycleButton.builder(label, value).withValues(all);
        //?} else {
        /*return CycleButton.builder(label).withValues(all).withInitialValue(value);
        *///?}
    }

    /** A text field with several lines. */
    public static MultiLineEditBox textArea(Font font, int x, int y, int width, int height, Component name) {
        //? if >=1.21.6 {
        return MultiLineEditBox.builder().setX(x).setY(y).build(font, width, height, name);
        //?} else {
        /*return new MultiLineEditBox(font, x, y, width, height, Component.empty(), name);
        *///?}
    }

    public static void addHeader(OptionsList list, Component text) {
        //? if >=1.21.11 {
        list.addHeader(text);
        //?} else {
        /*list.addSmall(new StringWidget(310, 20, text, Minecraft.getInstance().font), null);
        *///?}
    }

    /** As wide as the whole list. */
    public static void addBig(OptionsList list, AbstractWidget widget) {
        //? if >=26.2 {
        list.addBig(widget);
        //?} else {
        /*list.addSmall(widget, null);
        *///?}
    }

    public static double scrollAmount(OptionsList list) {
        //? if >=1.21.4 {
        return list.scrollAmount();
        //?} else
        /*return list.getScrollAmount();*/
    }

    /** Runs it on the render thread, but never right away. */
    public static void later(Runnable task) {
        //? if >=1.21.2 {
        Minecraft.getInstance().schedule(task);
        //?} else
        /*Minecraft.getInstance().tell(task);*/
    }
}
