package com.paintedvoid.client;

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

/** The options of this player, and below them the ones of the world. Everyone can look at those, but only the host and operators can change them. */
public class OptionsScreen extends OptionsSubScreen {
    public OptionsScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("options.paintedvoid.title"));
    }

    @Override
    protected void addOptions() {
        list.addHeader(Component.translatable("options.paintedvoid.personal"));
        list.addSmall(StyleScreen.styleButton(150), StyleScreen.themeButton(150));
        for (Look.Kind kind : new Look.Kind[]{Look.Kind.ENTITY, Look.Kind.BLOCK, Look.Kind.ITEM}) addLook(kind);
        Button setup = Button.builder(Component.translatable("options.paintedvoid.setup"), b -> minecraft.gui.setScreen(new SetupScreen(new OptionsScreen(lastScreen)))).width(150).build();
        setup.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.setup.description")));
        list.addSmall(setup, Tutorial.againButton(150, PersonalOptions.isTutorialDone(), () -> PersonalOptions.setTutorialDone(false)));
        CycleButton<Boolean> scrolling = CycleButton.onOffBuilder(PersonalOptions.scrollZooms()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.scroll_zooms"),
                (b, value) -> PersonalOptions.setScrollZooms(value));
        scrolling.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.scroll_zooms.description")));
        list.addBig(scrolling);
        CycleButton<Boolean> original = CycleButton.onOffBuilder(PersonalOptions.showOriginal()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.show_original"),
                (b, value) -> PersonalOptions.setShowOriginal(value));
        original.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.show_original.description")));
        list.addBig(original);
        CycleButton<Boolean> otherSide = CycleButton.onOffBuilder(PersonalOptions.showOtherSide()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.show_other_side"),
                (b, value) -> PersonalOptions.setShowOtherSide(value));
        otherSide.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.show_other_side.description")));
        list.addBig(otherSide);
        CycleButton<Boolean> second = CycleButton.onOffBuilder(PersonalOptions.showSecondView()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.show_second_view"),
                (b, value) -> PersonalOptions.setShowSecondView(value));
        second.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.show_second_view.description")));
        list.addBig(second);
        CycleButton<Boolean> secondCanvas = CycleButton.onOffBuilder(PersonalOptions.showSecondCanvas()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.show_second_canvas"),
                (b, value) -> PersonalOptions.setShowSecondCanvas(value));
        secondCanvas.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.show_second_canvas.description")));
        list.addBig(secondCanvas);
        CycleButton<Boolean> view3d = CycleButton.onOffBuilder(PersonalOptions.view3d()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.view_3d"),
                (b, value) -> PersonalOptions.setView3d(value));
        view3d.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.view_3d.description")));
        list.addBig(view3d);
        CycleButton<Boolean> separate = CycleButton.onOffBuilder(PersonalOptions.separateFaces()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.separate_faces"),
                (b, value) -> PersonalOptions.setSeparateFaces(value));
        separate.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.separate_faces.description")));
        list.addBig(separate);
        CycleButton<Boolean> onlySelected = CycleButton.onOffBuilder(PersonalOptions.onlySelected()).create(0, 0, 310, 20, Component.translatable("options.paintedvoid.only_selected"),
                (b, value) -> PersonalOptions.setOnlySelected(value));
        onlySelected.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.only_selected.description")));
        list.addBig(onlySelected);

        boolean inWorld = minecraft.getConnection() != null && ClientPlayNetworking.canSend(Payloads.SetOption.ID);
        boolean editable = inWorld && ClientOptions.editable();
        list.addHeader(Component.translatable("options.paintedvoid." + (editable ? "everyone" : inWorld ? "host_only" : "no_world")));
        if (!inWorld) return;
        for (PaintOption o : PaintOption.values()) {
            String name = "options.paintedvoid." + o.id();
            AbstractWidget button = o.isPercent && ClientOptions.hasPercentages() ? new PercentSlider(o) : CycleButton.onOffBuilder(ClientOptions.is(o)).create(0, 0, 310, 20, Component.translatable(name),
                    (b, value) -> ClientOptions.change(o, value));
            button.setTooltip(Tooltip.create(Component.translatable(name + ".description")));
            button.active = editable && ClientOptions.isKnown(o);
            list.addBig(button);
        }
        if (!ClientPlayNetworking.canSend(Payloads.FindImports.ID)) return;
        Button imports = Button.builder(Component.translatable("paintedvoid.import"), b -> minecraft.gui.setScreen(new ImportScreen(lastScreen))).width(310).build();
        imports.setTooltip(Tooltip.create(Component.translatable("paintedvoid.import.description")));
        imports.active = editable;
        list.addBig(imports);
    }

    /** With a button below it to draw the look, if it's one of the player's own. */
    private void addLook(Look.Kind kind) {
        String name = "options.paintedvoid." + kind.id();
        Look now = PersonalOptions.look(kind);
        CycleButton<Look> look = CycleButton.builder(Look::label, now).withValues(Look.values()).create(0, 0, 310, 20, Component.translatable(name), (b, value) -> {
            boolean changesButton = PersonalOptions.look(kind).custom() != value.custom();
            PersonalOptions.setLook(kind, value);
            if (changesButton) reopen();
        });
        look.setTooltip(Tooltip.create(Component.translatable(name + ".description")));
        list.addBig(look);
        if (now.custom() == 0) return;
        Button draw = Button.builder(Component.translatable("options.paintedvoid.draw_look", now.custom()), b -> minecraft.gui.setScreen(new PaintScreen(now.custom(), this))).width(310).build();
        draw.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid.draw_look.description")));
        list.addBig(draw);
    }

    /** Other buttons are needed now. The game would keep the old ones if this screen just built them again. */
    private void reopen() {
        OptionsScreen next = new OptionsScreen(lastScreen);
        double scrolled = list.scrollAmount();
        minecraft.gui.setScreen(next);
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
