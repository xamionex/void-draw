package com.paintedvoid.client;

import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Brings over the paintings of another world. */
public class ImportScreen extends Screen {
    private final Screen parent;
    private List<Payloads.Source> sources;
    private Payloads.ImportDone done;
    private int chosen;
    private boolean running;

    /** @param parent where the options go back to */
    ImportScreen(Screen parent) {
        super(Component.translatable("paintedvoid.import"));
        this.parent = parent;
        ClientPlayNetworking.send(new Payloads.FindImports());
    }

    void accept(List<Payloads.Source> found) {
        sources = found;
        chosen = 0;
        rebuildWidgets();
    }

    void accept(Payloads.ImportDone result) {
        done = result;
        running = false;
        rebuildWidgets();
    }

    private Payloads.Source source() { return sources == null || sources.isEmpty() ? null : sources.get(chosen); }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = height / 2 - 50;
        if (source() != null && done == null) {
            CycleButton<Integer> world = addRenderableWidget(CycleButton.<Integer>builder(i -> Component.literal(sources.get(i).world() + (sources.get(i).current() ? " (this world)" : "")), chosen)
                    .withValues(java.util.stream.IntStream.range(0, sources.size()).boxed().toList())
                    .create(x, y, 310, 20, Component.translatable("paintedvoid.import.world"), (b, value) -> {
                        chosen = value;
                        rebuildWidgets();
                    }));
            world.active = !running;
            Button start = addRenderableWidget(Button.builder(Component.translatable("paintedvoid.import.start"), b -> {
                running = true;
                ClientPlayNetworking.send(new Payloads.RunImport(source().world()));
                rebuildWidgets();
            }).bounds(x, height - 28, 153, 20).build());
            start.active = !running && source().missing() > 0;
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(x + 157, height - 28, 153, 20).build());
        } else {
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 100, height - 28, 200, 20).build());
        }
    }

    private Component text() {
        if (done != null) {
            String broken = done.broken().isEmpty() ? "" : "\n\nThese didn't work: " + String.join(", ", done.broken().subList(0, Math.min(8, done.broken().size())))
                    + (done.broken().size() > 8 ? " and " + (done.broken().size() - 8) + " more. The log has all of them." : ".");
            return Component.literal("Imported " + done.paintings() + " paintings. The other world still has them too." + broken);
        }
        if (sources == null) return Component.translatable("paintedvoid.import.looking");
        if (sources.isEmpty()) return Component.translatable("paintedvoid.import.none");
        if (running) return Component.translatable("paintedvoid.import.running");
        Payloads.Source s = source();
        return Component.literal(s.missing() == 0 ? "Everything that these " + s.files() + " paintings are for is painted here already."
                : s.missing() + " of these " + s.files() + " paintings are of things that nobody has painted here yet. Everything that's painted here already stays.");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx) {
        super.extractRenderState(ctx);
        ctx.centeredText(font, title, width / 2, 14, 0xFFFFFFFF);
        int y = height / 2 + 6;
        for (FormattedCharSequence line : font.split(text(), 310)) {
            ctx.centeredText(font, line, width / 2, y, 0xFFCCCCCC);
            y += 11;
        }
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(new OptionsScreen(parent)); }

    /** The host has to keep running to read the files. */
    @Override
    public boolean isPauseScreen() { return false; }
}
