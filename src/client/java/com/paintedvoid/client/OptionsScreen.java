package com.paintedvoid.client;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.PaintOption;
import com.paintedvoid.net.Payloads;
import com.paintedvoid.client.style.StyleScreen;
import com.paintedvoid.client.style.Tutorial;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/** The options of this player, and below them the ones of the world. Everyone can look at those, but only the host and operators can change them. */
public class OptionsScreen extends OptionsSubScreen {
    public OptionsScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("options.paintedvoid.title"));
    }

    @Override
    protected void addOptions() {
        ClientCompat.addHeader(list, Component.translatable("options.paintedvoid.personal"));
        list.addSmall(StyleScreen.styleButton(150), StyleScreen.themeButton(150));
        for (Look.Kind kind : new Look.Kind[]{Look.Kind.ENTITY, Look.Kind.BLOCK, Look.Kind.ITEM}) addLook(kind);
        Button setup = Button.builder(Component.translatable("options.paintedvoid.setup"), b -> ClientCompat.open(new SetupScreen(new OptionsScreen(lastScreen)))).width(150).build();
        setup.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.setup.description")));
        list.addSmall(setup, Tutorial.againButton(150, PersonalOptions.isTutorialDone(), () -> PersonalOptions.setTutorialDone(false)));
        addSwitch("scroll_zooms", PersonalOptions.scrollZooms(), PersonalOptions::setScrollZooms);
        addSwitch("show_original", PersonalOptions.showOriginal(), PersonalOptions::setShowOriginal);
        addSwitch("show_other_side", PersonalOptions.showOtherSide(), PersonalOptions::setShowOtherSide);
        addSwitch("show_second_view", PersonalOptions.showSecondView(), PersonalOptions::setShowSecondView);
        addSwitch("show_second_canvas", PersonalOptions.showSecondCanvas(), PersonalOptions::setShowSecondCanvas);
        addSwitch("view_3d", PersonalOptions.view3d(), PersonalOptions::setView3d);
        addSwitch("separate_faces", PersonalOptions.separateFaces(), PersonalOptions::setSeparateFaces);
        addSwitch("only_selected", PersonalOptions.onlySelected(), PersonalOptions::setOnlySelected);

        boolean inWorld = minecraft.getConnection() != null && ClientPlayNetworking.canSend(Payloads.SetOption.ID);
        boolean editable = inWorld && ClientOptions.editable();
        ClientCompat.addHeader(list, Component.translatable("options.paintedvoid." + (editable ? "everyone" : inWorld ? "host_only" : "no_world")));
        if (!inWorld) return;
        for (PaintOption o : PaintOption.values()) {
            String name = "options.paintedvoid." + o.id();
            AbstractWidget button = o.isPercent && ClientOptions.hasPercentages() ? new PercentSlider(o) : CycleButton.onOffBuilder(ClientOptions.is(o)).create(0, 0, 310, 20, Component.translatable(name),
                    (b, value) -> ClientOptions.change(o, value));
            button.setTooltip(Tooltip.create(Component.translatable(name + ".description")));
            button.active = editable && ClientOptions.isKnown(o);
            ClientCompat.addBig(list, button);
        }
        if (!ClientPlayNetworking.canSend(Payloads.FindImports.ID)) return;
        Button imports = Button.builder(Component.translatable("paintedvoid.import"), b -> ClientCompat.open(new ImportScreen(lastScreen))).width(310).build();
        imports.setTooltip(Tooltip.create(Component.translatable("paintedvoid.import.description")));
        imports.active = editable;
        ClientCompat.addBig(list, imports);
    }

    private void addSwitch(String id, boolean value, Consumer<Boolean> change) {
        String name = "options.paintedvoid." + id;
        CycleButton<Boolean> button = CycleButton.onOffBuilder(value).create(0, 0, 310, 20, Component.translatable(name), (b, now) -> change.accept(now));
        button.setTooltip(Tooltip.create(Component.translatable(name + ".description")));
        ClientCompat.addBig(list, button);
    }

    /** With a button below it to draw the look, if it's one of the player's own. */
    private void addLook(Look.Kind kind) {
        String name = "options.paintedvoid." + kind.id();
        Look now = PersonalOptions.look(kind);
        CycleButton<Look> look = ClientCompat.choice(Look::label, now, List.of(Look.values()), 0, 0, 310, Component.translatable(name), value -> {
            boolean changesButton = PersonalOptions.look(kind).custom() != value.custom();
            PersonalOptions.setLook(kind, value);
            if (changesButton) reopen();
        });
        look.setTooltip(Tooltip.create(Component.translatable(name + ".description")));
        ClientCompat.addBig(list, look);
        if (now.custom() == 0) return;
        Button draw = Button.builder(Component.translatable("options.paintedvoid.draw_look", now.custom()), b -> ClientCompat.open(new PaintScreen(now.custom(), this))).width(310).build();
        draw.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.draw_look.description")));
        ClientCompat.addBig(list, draw);
    }

    /** Other buttons are needed now. The game would keep the old ones if this screen just built them again. */
    private void reopen() {
        OptionsScreen next = new OptionsScreen(lastScreen);
        double scrolled = ClientCompat.scrollAmount(list);
        ClientCompat.open(next);
        next.list.setScrollAmount(scrolled);
    }

    private static class PercentSlider extends AbstractSliderButton {
        private static final int STEP = 5;
        private final PaintOption option;

        PercentSlider(PaintOption option) {
            super(0, 0, 310, 20, Component.empty(), ClientOptions.percentage(option) / 100.0);
            this.option = option;
            updateMessage();
        }

        private int percent() { return (int) Math.round(value * 100 / STEP) * STEP; }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("options.generic_value", Component.translatable("options.paintedvoid." + option.id()),
                    percent() == 0 ? CommonComponents.OPTION_OFF : Component.literal(percent() + "%")));
        }

        @Override
        protected void applyValue() {
            if (percent() != ClientOptions.percentage(option)) ClientOptions.change(option, percent());
        }
    }
}
