package com.paintedvoid.client;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.client.compat.Graphics;
import com.paintedvoid.client.compat.ModList;
import com.paintedvoid.client.compat.ModRow;
import com.paintedvoid.client.compat.ModScreen;
import com.paintedvoid.client.style.StyleScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Opens once when the game starts, to choose what unpainted things look like, and then a style. */
public class SetupScreen extends ModScreen {
    /** For automated tests and the like. */
    static final boolean SKIP = Arrays.asList(FabricLoader.getInstance().getLaunchArguments(false)).contains("--skip-onboarding");
    private static final Look.Kind[] KINDS = {Look.Kind.ENTITY, Look.Kind.BLOCK, Look.Kind.ITEM};
    private static final int GAP = 12, MIN_COLUMN = 120, MAX_COLUMN = 160, MIN_PREVIEW = 60;
    /** The name, both buttons, and the space between them. */
    private static final int BESIDE_PREVIEW = 9 + 20 + 20 + 3 * 4;

    private final Screen parent;
    private double scrolled;
    private Panels scrolling;

    SetupScreen(Screen parent) {
        super(Component.translatable("paintedvoid.setup"));
        this.parent = parent;
    }

    /** Every tick. Other mods can have something like this too, so it waits until nothing else covers the title screen. */
    static void openOnce(Minecraft client) {
        if (SKIP || PersonalOptions.isSetUp() || ClientCompat.isLoading() || !(ClientCompat.screen() instanceof TitleScreen title)) return;
        ClientCompat.open(new SetupScreen(title));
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
        scrolling = null;
        if (fits) {
            LinearLayout all = LinearLayout.horizontal().spacing(GAP);
            for (Look.Kind kind : KINDS) all.addChild(panel(kind, column, preview));
            all.arrangeElements();
            all.setPosition((width - all.getWidth()) / 2, top + (bottom - top - all.getHeight()) / 2);
            all.visitWidgets(this::addRenderableWidget);
        } else {
            scrolling = addRenderableWidget(new Panels(width, bottom - top, top));
            scrolling.setScrollAmount(scrolled);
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
            if (scrolling != null) scrolled = scrolling.scrollAmount();
            ClientCompat.open(new PaintScreen(PersonalOptions.look(kind).custom(), this));
        }).width(width).tooltip(Tooltip.create(Component.translatable("options.paintedvoid.draw_look.description"))).build();
        CycleButton<Look> look = ClientCompat.choice(Look::label, PersonalOptions.look(kind), List.of(Look.values())).displayOnlyValue()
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
        ClientCompat.setVisible(draw, look.custom() > 0);
        draw.setMessage(Component.translatable("options.paintedvoid.draw_look", look.custom()));
    }

    @Override
    public void onClose() {
        ClientCompat.open(new StyleScreen(title, this, () -> {
            PersonalOptions.finishSetup();
            ClientCompat.open(parent);
        }));
    }

    /** All panels below each other, for windows that are too small to have them next to each other. */
    private final class Panels extends ModList<Panel> {
        Panels(int width, int height, int y) {
            super(width, height, y, 100);
            setRows(Arrays.stream(KINDS).map(Panel::new).toList());
        }

        @Override public int getRowWidth() { return MAX_COLUMN; }
        @Override protected int scrollBarX() { return getX() + (getWidth() + MAX_COLUMN) / 2 + 4; }
        @Override protected boolean drawBackground(GuiGraphicsExtractor ctx) { return true; }
    }

    private final class Panel extends ModRow<Panel> {
        private final LinearLayout layout;
        private final List<AbstractWidget> widgets = new ArrayList<>();

        Panel(Look.Kind kind) {
            layout = panel(kind, MAX_COLUMN, 100);
            layout.arrangeElements();
            layout.visitWidgets(widgets::add);
        }

        @Override protected int height() { return layout.getHeight() + GAP; }

        @Override
        protected void draw(Graphics ctx, boolean hovered) {
            layout.setPosition(getX(), getY());
            widgets.forEach(ctx::widget);
        }

        @Override public List<AbstractWidget> children() { return widgets; }
        @Override public List<AbstractWidget> narratables() { return widgets; }
    }
}
