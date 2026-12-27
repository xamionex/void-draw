package com.paintedvoid.client;

import com.paintedvoid.PaintOption;
import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/** The options of the world, opened from the pause menu or Mod Menu. Everyone can look at them, but only the host and operators can change them. */
public class OptionsScreen extends OptionsSubScreen {
    public OptionsScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("options.paintedvoid.title"));
    }

    @Override
    protected void addOptions() {
        boolean inWorld = minecraft.getConnection() != null && ClientPlayNetworking.canSend(Payloads.SetOption.ID);
        boolean editable = inWorld && ClientOptions.editable();
        list.addHeader(Component.translatable("options.paintedvoid." + (editable ? "everyone" : inWorld ? "host_only" : "no_world")));
        if (!inWorld) return;
        for (PaintOption o : PaintOption.values()) {
            String name = "options.paintedvoid." + o.id();
            CycleButton<Boolean> button = CycleButton.onOffBuilder(ClientOptions.is(o)).create(0, 0, 310, 20, Component.translatable(name),
                    (b, value) -> ClientOptions.change(o, value));
            button.setTooltip(Tooltip.create(Component.translatable(name + ".description")));
            button.active = editable;
            list.addBig(button);
        }
        if (!ClientPlayNetworking.canSend(Payloads.FindImports.ID)) return;
        Button imports = Button.builder(Component.translatable("paintedvoid.import"), b -> minecraft.gui.setScreen(new ImportScreen(lastScreen))).width(310).build();
        imports.setTooltip(Tooltip.create(Component.translatable("paintedvoid.import.description")));
        imports.active = editable;
        list.addBig(imports);
    }
}
