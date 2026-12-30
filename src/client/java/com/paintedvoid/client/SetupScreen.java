package com.paintedvoid.client;

import com.paintedvoid.client.style.StyleScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import java.util.Arrays;

/** Opens once when the game starts, to choose what unpainted things look like, and then a style. */
public class SetupScreen extends Screen {
    /** For automated tests and the like. */
    static final boolean SKIP = Arrays.asList(FabricLoader.getInstance().getLaunchArguments(false)).contains("--skip-onboarding");
    private static final Look.Kind[] KINDS = {Look.Kind.ENTITY, Look.Kind.BLOCK, Look.Kind.ITEM};
    private static final int GAP = 12, MIN_COLUMN = 120, MAX_COLUMN = 160, MIN_PREVIEW = 60;
    /** The name, both buttons, and the space between them. */
    private static final int BESIDE_PREVIEW = 9 + 20 + 20 + 3 * 4;

    private final Screen parent;
    private double scrolled;
    private ScrollableLayout scrolling;

    SetupScreen(Screen parent) {
        super(Component.translatable("paintedvoid.setup"));
        this.parent = parent;
    }

    /** Every tick. Other mods can have something like this too, so it waits until nothing else covers the title screen. */
    static void openOnce(Minecraft client) {
        if (SKIP || PersonalOptions.isSetUp() || client.gui.overlay() != null || !(client.gui.screen() instanceof TitleScreen title)) return;
        client.gui.setScreen(new SetupScreen(title));
    }

    @Override
    protected void init() {
        StringWidget heading = addRenderableWidget(new StringWidget(title, font));
        heading.setPosition((width - heading.getWidth()) / 2, 10);
        MultiLineTextWidget text = addRenderableWidget(new MultiLineTextWidget(Component.translatable("paintedvoid.setup.description"), font).setMaxWidth(width - 20).setCentered(true));
        text.setPosition((width - text.getWidth()) / 2, 24);

        int top = text.getY() + text.getHeight() + 8, bottom = height - 34;
        int column = Math.min(MAX_COLUMN, (width - 20 - 2 * GAP) / 3), preview = Math.min(column, bottom - top - BESIDE_PREVIEW);
        boolean fits = column >= MIN_COLUMN && preview >= MIN_PREVIEW;
        LinearLayout all = (fits ? LinearLayout.horizontal() : LinearLayout.vertical()).spacing(GAP);
        for (Look.Kind kind : KINDS) all.addChild(panel(kind, fits ? column : MAX_COLUMN, fits ? preview : 100));
        scrolling = null;
        if (fits) {
            all.arrangeElements();
            all.setPosition((width - all.getWidth()) / 2, top + (bottom - top - all.getHeight()) / 2);
            all.visitWidgets(this::addRenderableWidget);
        } else {
            scrolling = new ScrollableLayout(minecraft, all, bottom - top);
            scrolling.arrangeElements();
            scrolling.setMaxHeight(bottom - top);
            scrolling.setPosition((width - scrolling.getWidth()) / 2, top);
            scrolling.setScrollAmount(scrolled);
            scrolling.visitWidgets(this::addRenderableWidget);
        }
        addRenderableWidget(Button.builder(Component.translatable("paintedvoid.setup.next"), b -> onClose()).bounds(width / 2 - 100, height - 27, 200, 20).build());
    }

    private LinearLayout panel(Look.Kind kind, int width, int previewHeight) {
        Component name = Component.translatable("paintedvoid.setup." + kind.name().toLowerCase(java.util.Locale.ROOT));
        LinearLayout panel = LinearLayout.vertical().spacing(4);
        panel.defaultCellSetting().alignHorizontallyCenter();
        panel.addChild(new StringWidget(name, font));
        panel.addChild(new LookPreview(kind, width, previewHeight, name));
        Button draw = Button.builder(Component.empty(), b -> {
            if (scrolling != null) scrolled = scrolling.getScrollAmount();
            minecraft.gui.setScreen(new PaintScreen(PersonalOptions.look(kind).custom(), this));
        }).width(width).tooltip(Tooltip.create(Component.translatable("options.paintedvoid.draw_look.description"))).build();
        CycleButton<Look> look = CycleButton.builder(Look::label, PersonalOptions.look(kind)).withValues(Look.values()).displayOnlyValue()
                .create(0, 0, width, 20, name, (b, value) -> {
                    PersonalOptions.setLook(kind, value);
                    refresh(draw, value);
                });
        look.setTooltip(Tooltip.create(Component.translatable("options.paintedvoid." + kind.id() + ".description")));
        panel.addChild(look);
        panel.addChild(draw);
        refresh(draw, PersonalOptions.look(kind));
        return panel;
    }

    private static void refresh(Button draw, Look look) {
        draw.setVisible(look.custom() > 0);
        draw.setMessage(Component.translatable("options.paintedvoid.draw_look", look.custom()));
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(new StyleScreen(title, this, () -> {
            PersonalOptions.finishSetup();
            minecraft.gui.setScreen(parent);
        }));
    }
}
