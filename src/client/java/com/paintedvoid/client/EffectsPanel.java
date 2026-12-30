package com.paintedvoid.client;

import com.paintedvoid.client.style.Styles;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The effects on what's being edited with their settings, and buttons to add and delete them. Adding one shows all kinds in place of the list. */
final class EffectsPanel {
    /** The painting that they're on. */
    interface Painting {
        /** The ones on what's being edited. */
        List<PaintEffect> effects();
        boolean canAdd();
        void add(PaintEffect effect);
        void change(int index, PaintEffect effect);
        void delete(int index);
        /** Is this mirror on all faces, or only on one of them? Null for anything else, and where there's only one. */
        Boolean isOnAllFaces(int index);
        void setOnAllFaces(int index, boolean value);
        /** Do mirrors on only one face move to the main one? */
        boolean followsFace();
        void setFollowsFace(boolean value);
    }

    static final int WIDTH = 148;
    /** What the painter has to leave free on its right side. */
    static final int SPACE = WIDTH + 12;
    private static final int SLIDER = 17, TITLE = 13, BUTTON = 16, MAX = 16;

    private final List<PaintEffect> effects = new ArrayList<>();
    /** See Painting.isOnAllFaces. */
    private final List<Boolean> onAllFaces = new ArrayList<>();
    private final Painting painting;
    private boolean follows;
    private int selected = -1;
    private boolean picking;
    private double scroll;
    private Button newButton, deleteButton;
    private Rows rows;

    EffectsPanel(Painting painting) {
        this.painting = painting;
    }

    void hide() {
        if (rows != null) scroll = rows.scrollAmount();
        rows = null;
    }

    void show(int x, int y, int width, int bottom, Consumer<AbstractWidget> add) {
        int half = (width - 2) / 2;
        newButton = Button.builder(Component.empty(), b -> pick(!picking)).bounds(x, y, half, BUTTON).build();
        deleteButton = Button.builder(Component.literal(width < WIDTH ? "Delete" : "Delete Effect"), b -> delete()).bounds(x + width - half, y, half, BUTTON).build();
        rows = new Rows(x, y + BUTTON + 2, width, bottom - y - BUTTON - 2);
        add.accept(newButton);
        add.accept(deleteButton);
        add.accept(rows);
        fill();
        rows.setScrollAmount(scroll);
    }

    /** Other sides have other effects, and undo can change them too. */
    void update() {
        if (!read()) return;
        selected = Math.min(selected < 0 ? effects.size() : selected, effects.size() - 1);
        fill();
        if (rows != null) rows.setScrollAmount(rows.scrollAmount());
    }

    /** @return whether anything is different */
    private boolean read() {
        List<PaintEffect> now = painting.effects();
        List<Boolean> all = new ArrayList<>();
        for (int i = 0; i < now.size(); i++) all.add(painting.isOnAllFaces(i));
        if (now.equals(effects) && all.equals(onAllFaces) && follows == painting.followsFace()) return false;
        follows = painting.followsFace();
        effects.clear();
        effects.addAll(now);
        onAllFaces.clear();
        onAllFaces.addAll(all);
        return true;
    }

    boolean contains(double mx, double my) { return rows != null && rows.isMouseOver(mx, my); }

    private void refresh() {
        if (rows == null) return;
        newButton.setMessage(Component.literal(picking ? "Cancel" : rows.getWidth() < WIDTH ? "New" : "New Effect"));
        newButton.active = picking || effects.size() < MAX && painting.canAdd();
        deleteButton.active = !picking && selected >= 0;
    }

    private void fill() {
        if (rows == null) return;
        List<Row> all = new ArrayList<>();
        if (picking) for (PaintEffect.Kind kind : PaintEffect.Kind.values()) all.add(new Row(kind));
        else for (int i = 0; i < effects.size(); i++) all.add(new Row(i));
        rows.fill(all);
        refresh();
    }

    private void pick(boolean value) {
        picking = value;
        fill();
        rows.setScrollAmount(0);
    }

    private void add(PaintEffect.Kind kind) {
        painting.add(PaintEffect.of(kind));
        picking = false;
        read();
        selected = effects.size() - 1;
        fill();
        if (rows != null) rows.setScrollAmount(rows.maxScrollAmount());
    }

    private void delete() {
        painting.delete(selected);
        read();
        // the next one, so that several can be deleted in a row
        selected = Math.min(selected, effects.size() - 1);
        fill();
        rows.setScrollAmount(rows.scrollAmount());
    }

    private void select(int index) {
        selected = index;
        refresh();
    }

    private final class Rows extends ContainerObjectSelectionList<Row> {
        Rows(int x, int y, int width, int height) {
            super(Minecraft.getInstance(), width, height, y, SLIDER);
            setX(x);
            centerListVertically = false;
        }

        void fill(List<Row> all) {
            clearEntries();
            for (Row row : all) addEntry(row, row.height());
        }

        @Override public int getRowLeft() { return getX(); }
        @Override public int getRowWidth() { return getWidth() - 7; }
        @Override protected int scrollBarX() { return getRight() - 6; }
        @Override protected void extractListSeparators(GuiGraphicsExtractor ctx) {}
        @Override protected void extractListBackground(GuiGraphicsExtractor ctx) { ctx.fill(getX(), getY(), getRight(), getBottom(), Styles.panel(0x60000000)); }

        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor ctx) {
            super.extractWidgetRenderState(ctx);
            if (!children().isEmpty()) return;
            Font font = Minecraft.getInstance().font;
            int y = getY() + 5;
            for (var line : font.split(Component.literal("Effects change what you see on the canvas, or only what's selected. You can still change them when you paint this again."), getWidth() - 10)) {
                if (y + 9 > getBottom()) break;
                ctx.text(font, line, getX() + 5, y, 0xFFAAAAAA, false);
                y += 10;
            }
        }
    }

    /** Either an effect with its settings below, or a kind to choose. */
    private final class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final int index;
        private final List<AbstractWidget> widgets = new ArrayList<>();

        Row(PaintEffect.Kind kind) {
            index = -1;
            widgets.add(Button.builder(Component.literal(kind.title), b -> add(kind)).size(rows.getRowWidth() - 2, 16)
                    .tooltip(Tooltip.create(Component.literal(kind.description))).build());
        }

        Row(int index) {
            this.index = index;
            PaintEffect effect = effects.get(index);
            // the painter has dots for a mirror
            if (isMirror() && onAllFaces.get(index) != null) {
                boolean all = onAllFaces.get(index);
                addSwitch("Mirror on all faces", "All faces", all, all ? "The same line is on every face. Turn this off to have it on only one of them."
                        : "The line is only on one face. Drag one of its dots onto another face to move it there.", () -> painting.setOnAllFaces(index, !all));
                if (!all) addSwitch("Always on current face", "Current face", follows, "The mirror moves to the face with the blue outline whenever you select another one. If none is selected, it moves to the one you paint on.",
                        () -> painting.setFollowsFace(!follows));
            }
            for (int i = 0; i < effect.kind().settings.size() && !isMirror(); i++) {
                int setting = i;
                widgets.add(new SettingSlider(rows.getRowWidth() - 8, effect.kind().settings.get(i), effect.values().get(i), value -> {
                    effects.set(index, effects.get(index).with(setting, value));
                    painting.change(index, effects.get(index));
                }));
            }
        }

        private void addSwitch(String name, String shortName, boolean on, String help, Runnable change) {
            int width = rows.getRowWidth() - 8;
            Font font = Minecraft.getInstance().font;
            String state = on ? ": ON" : ": off";
            // without room for the state, it's green while it's on
            Component text = font.width(name + state) + 6 <= width ? Component.literal(name + state)
                    : Component.literal(font.width(name) + 6 <= width ? name : shortName).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.WHITE);
            widgets.add(Button.builder(text, b -> change.run()).size(width, 16).tooltip(Tooltip.create(Component.literal(help))).build());
        }

        private boolean isKind() { return index < 0; }

        private boolean isMirror() { return !isKind() && effects.get(index).kind() == PaintEffect.Kind.MIRROR; }

        int height() { return isKind() ? SLIDER : TITLE + (isMirror() ? 10 : 0) + widgets.size() * SLIDER + 4; }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (!isKind()) select(index);
            return super.mouseClicked(event, doubleClick) || !isKind();
        }

        @Override
        public void extractContent(GuiGraphicsExtractor ctx, boolean hovered) {
            int x = getX() + 1, y = getY();
            if (!isKind()) {
                int color = index == selected ? Styles.mark(0xFFFFFF55) : hovered ? Styles.text(0xFFAAAAAA) : Styles.line(0xFF555555);
                ctx.fill(getX(), y, getX() + getWidth(), y + getHeight() - 1, color);
                ctx.fill(getX() + 1, y + 1, getX() + getWidth() - 1, y + getHeight() - 2, Styles.solid(0xFF20242E));
                ctx.text(Minecraft.getInstance().font, Component.literal(index + 1 + ". " + effects.get(index).kind().title), getX() + 4, y + 3, index == selected ? 0xFFFFFF55 : 0xFFFFFFFF);
                if (isMirror()) ctx.text(Minecraft.getInstance().font, "Drag its dots", getX() + 4, y + TITLE + 1, 0xFFAAAAAA, false);
                x = getX() + 4;
                y += TITLE + (isMirror() ? 11 : 0);
            }
            for (AbstractWidget w : widgets) {
                w.setPosition(x, y);
                w.extractRenderState(ctx);
                y += SLIDER;
            }
        }

        @Override public List<AbstractWidget> children() { return widgets; }
        @Override public List<AbstractWidget> narratables() { return widgets; }
    }

    private static final class SettingSlider extends AbstractSliderButton {
        private final PaintEffect.Setting setting;
        private final Consumer<Integer> change;
        private int current;

        SettingSlider(int width, PaintEffect.Setting setting, int current, Consumer<Integer> change) {
            super(0, 0, width, 16, Component.empty(), (current - setting.min()) / (double) (setting.max() - setting.min()));
            this.setting = setting;
            this.current = current;
            this.change = change;
            updateMessage();
        }

        private int number() { return setting.min() + (int) Math.round(value * (setting.max() - setting.min())); }

        @Override
        protected void updateMessage() { setMessage(Component.literal(setting.label(number()))); }

        @Override
        protected void applyValue() {
            if (number() == current) return;
            current = number();
            change.accept(current);
        }
    }
}
