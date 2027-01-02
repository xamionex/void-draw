package com.paintedvoid.client;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.client.compat.Graphics;
import com.paintedvoid.client.compat.Input;
import com.paintedvoid.client.compat.ModButton;
import com.paintedvoid.client.compat.ModScreen;
import com.paintedvoid.client.compat.SystemClipboard;
import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import com.paintedvoid.client.style.Styles;
import com.paintedvoid.client.style.Tutorial;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The pixel editor that opens when you break something nobody has painted yet.
 * Blocks have six faces, each painted separately (or all at once), on their 3D shape or on a flat canvas with a 3D preview you can spin.
 */
public class PaintScreen extends ModScreen {
    private static final int N = PaintKeys.SIZE;
    private static final int P = PaintKeys.PIXELS;
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFC8C8C8, 0xFF8A8A8A, 0xFF4A4A4A, 0xFF1C1C1C, 0xFF000000, 0xFF6B3E1E, 0xFF9C6A3C,
            0xFFE23B3B, 0xFFF08A24, 0xFFF5D33A, 0xFF7BC43B, 0xFF2E8B3A, 0xFF35B5C9, 0xFF2F5FD0, 0xFF7A3FC9,
            0xFFE87BC2, 0xFFF3C9A0, 0xFFC2A15A, 0xFF5C7A2E, 0xFF1E4D5C, 0xFF9AD8F0, 0xFFB01E1E, 0xFF3A2416,
    };
    /** Tab order for the face buttons (Direction ordinals): top, bottom, north, south, west, east. */
    private static final int[] TAB_FACES = {1, 0, 2, 3, 4, 5};
    private static final String[] MID = {"Bot", "Top", "N", "S", "W", "E"};
    private static final String[] TINY = {"B", "T", "N", "S", "W", "E"};
    /** Same shading Minecraft uses on each side of a block. */
    private static final float[] SHADE = {0.5f, 1f, 0.8f, 0.8f, 0.6f, 0.6f};
    static final float[][] NORMALS = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
    /** The outlines of the main face and of the others that are selected. */
    private static final int BLUE = 0xFF55DDFF, GREEN = 0xFF55FF55;
    private static final List<Integer> RECENT = new ArrayList<>();

    private enum Tool {
        BRUSH("Brush [B]", "Brush"), SOFT("Soft [G]", "Soft"), SPRAY("Spray [R]", "Spray"), ERASER("Eraser [E]", "Erase"), FILL("Fill [F]", "Fill"),
        PICKER("Picker [Q]", "Pick"), SELECT("Select [S]", "Select");

        /** The short one is for two buttons next to each other. */
        final String label, shortLabel;
        /** How different the pixels can be from the color. Every tool keeps its own while the game runs, like the settings below. */
        float variation;

        Tool(String label, String shortLabel) {
            this.label = label;
            this.shortLabel = shortLabel;
        }

        boolean paints() { return this == BRUSH || this == SOFT || this == SPRAY || this == FILL; }

        boolean drags() { return this == BRUSH || this == SOFT || this == ERASER; }

        static { SPRAY.variation = 0.2f; }
    }

    private static final int MAX_BRUSH = 16, MAX_CLICKED = 8;
    /** How different the colors can be that the fill tool goes over, how much the soft brush covers, and how many pixels the spray hits. */
    private static float spread, cover = 1, amount = 0.25f;
    private static int spraySize = 5;
    /** How strongly the normal texture shows while tracing. Stays the same for the next painting. */
    private static float traceOpacity = 0.5f;

    /** Copied pixels. They stay after the painter closes, so they can go on something else. */
    private static Picture clipboard;
    /** What was copied last in the painter. */
    private static Picture copied;
    /** Can other programs see it too? Then what's in the clipboard of the computer is never older. */
    private static boolean shared = true;

    /** Selected pixels of the whole painting, from (x1, y1) up to but not including (x2, y2). On 3D shapes they're on one side, otherwise that's null. */
    private record Selection(int x1, int y1, int x2, int y2, ShapeModel.Face side) {}

    private final Identifier key;
    /** 1, 2 or 3 for a look of the player, 0 for a painting. */
    private int custom;
    /** What the mob consists of, or null for anything else. */
    private final MobShape.Result mob;
    /** What the mob wears that doesn't show next to everything else, so that what's below it can be painted. */
    private final boolean[] hidden;
    /** The same for the second view. */
    private final boolean[] hidden2;
    private final List<Button> wornButtons = new ArrayList<>(), wornButtons2 = new ArrayList<>();
    /** Where it goes back to, or null for the game. */
    private Screen parent;
    private final int faces;
    /** What's painted straight onto its 3D shape instead of a flat canvas. Blocks with several faces can switch between both. */
    private ShapeModel shape;
    /** The same for the second view. Blocks can be flat in one of them and 3D in the other. */
    private ShapeModel shape2;
    /** The 3D shape of a block with several faces, or null. */
    private final ShapeModel cube;
    /** How to paint this block, or null for anything else. */
    private final BlockShape block;
    /** One canvas that goes on every side, like for flowers. */
    private final boolean flat;
    /** Several faces to choose from. */
    private final boolean tabbed;
    private int piece = -1; // shape piece being shown (-1 = all)
    private float sYaw = 25f, sPitch = 12f;
    /** How the second view is turned. It starts on the other side. */
    private float sYaw2, sPitch2;
    private int viewX, viewY, viewSize, secondY;
    /** Is the mouse in the second view, or was it there more recently than in the first one? Then the tools and keys are for that one. */
    private boolean inSecond;
    private final List<Button> pieceTabs = new ArrayList<>();
    private final int[] pixels;
    private final int[] reference; // vanilla texture(s) for tracing, may be null
    /** The same, laid out for the 3D shape of the block if it has one. */
    private final int[] original;
    /** Null without a normal texture, because then there is nothing to match. */
    private final Match match;
    private record State(PaintLayers layers, int[] rendered) {}

    private final Deque<State> undo = new ArrayDeque<>();

    private Tool tool = Tool.BRUSH;
    private boolean trace, submitted;
    /** Faces painted together: whatever you paint on one of them goes on all of them. If there are none, each is painted on its own. */
    private final boolean[] linked = {true, true, true, true, true, true};
    private int face = 1; // the main one, which is on the canvas (Direction ordinal)
    private int brushSize = 1;
    private Stroke stroke;
    /** Is there only room for two tools next to each other? */
    private boolean compact;
    private double scrolled;
    private Selection selection;
    private int selectX, selectY; // where the selection started
    /** What was pasted and can still be moved, or null. */
    private FloatingPicture floating;
    private double lastMouseX, lastMouseY;
    private float hue = 0.33f, sat = 0.6f, val = 0.7f;
    private int color = 0xFF000000;
    private final boolean liquid;
    private float opacity = 1f; // liquids only: how see-through the brush paints
    private float yaw = -35f, pitch = 28f;

    private final HistoryPanel history = new HistoryPanel(e -> copy(new Picture(e.w(), e.h(), e.px())));
    private final EffectsPanel effects = new EffectsPanel(new EffectsPanel.Painting() {
        @Override public List<PaintEffect> effects() { return shownEffects().stream().map(i -> effectAt(i).effect()).toList(); }
        @Override public boolean canAdd() { return layers.layers().stream().filter(l -> l instanceof PaintLayers.Effect).count() < PaintLayers.MAX_EFFECTS; }
        @Override public void add(PaintEffect effect) { addEffect(effect); }
        @Override public void change(int index, PaintEffect effect) { changeEffect(shownEffects().get(index), effect); }
        @Override public void delete(int index) { deleteEffect(shownEffects().get(index)); }

        @Override
        public Boolean isOnAllFaces(int index) {
            PaintLayers.Effect e = effectAt(shownEffects().get(index));
            return tabbed && e.isMirror() ? e.areas().size() > 1 : null;
        }

        @Override public void setOnAllFaces(int index, boolean value) { setMirrorAll(shownEffects().get(index), value); }
        @Override public boolean followsFace() { return PersonalOptions.mirrorFollows(); }

        @Override
        public void setFollowsFace(boolean value) {
            PersonalOptions.setMirrorFollows(value);
            followMirrors();
        }
    });
    private final ColorPanel colors = new ColorPanel(() -> color, rgb -> setColor(0xFF000000 | rgb));
    /** Is there no room for the saved colors? Then a button shows them in place of the palette. */
    private boolean foldsColors;
    private static boolean colorsOpen;
    private Button colorsBtn;
    private int recentY, savedY;
    /** Is there room for the effects next to everything else? Otherwise they take the place of the preview while they're open. */
    private boolean roomyEffects;
    private static boolean effectsOpen;
    /** The painting with effects that can still be changed, and what it looks like. What's painted after that is only in the pixels until takeOver. */
    private PaintLayers layers;
    private int[] rendered;
    /** The effect with a slider that's moving, so that undo takes all of that back at once, or -1. */
    private int tweaking = -1;
    /** Is there room for the history next to the tools? In narrow windows it takes their place while it's open. */
    private boolean roomy, historyOpen;

    // layout
    /** For the canvas or the 3D shape, the second view of it, the preview or the other side, and the original. */
    private final Zoom zoom = new Zoom(), zoom2 = new Zoom(), previewZoom = new Zoom(), originalZoom = new Zoom();
    /** Only the first time, or null. */
    private Tutorial tutorial;
    private Button historyBtn, effectsBtn;
    /** What the middle mouse button is moving. */
    private ZoomedView moving;
    /** The part of it that stays under the mouse. */
    private double movingX, movingY;
    private int middle, cell, canvasX, canvasY, pickX, pickY, pickSize, hueY, palY, prevX, prevY, prevSize, tabY;
    /** The view of the original, and where the preview column ends above the buttons. */
    private int originalY, textY, statusY;
    /** Which matches the host wants. */
    private boolean matchColors, matchOutlines;
    private boolean resizing;
    private int dragging; // 0 none, 1 canvas, 2 sv, 3 hue, 4 preview, 5 opacity, 6 spin, 7 selection, 8 nothing until the button is released, 9 pasted picture, 10 moving an enlarged view, 11 a mirror's dot
    private int alphaY, extra;
    private double pressX, pressY;
    private boolean previewMoved;

    private final List<Button> toolButtons = new ArrayList<>();
    private final Button[] tabs = new Button[6];
    private Button viewBtn, traceBtn, originalBtn, otherSideBtn, secondBtn, second3dBtn, copyBtn, deselectBtn, sizeBtn, doneBtn, allBtn, fillBtn;
    private Slider spreadSlider, varySlider, coverSlider, amountSlider;
    private EditBox hexField;
    private boolean updatingHex;

    /** Draws a look for unpainted things (see Look) instead of a painting. The server has nothing to do with it. */
    PaintScreen(int custom, Screen parent) {
        this(Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "item/custom_" + custom), null);
        this.custom = custom;
        this.parent = parent;
        System.arraycopy(CustomLooks.get(custom), 0, pixels, 0, pixels.length);
        loadEffects(CustomLooks.effects(custom));
    }

    /** @param mob the shape of the mob to paint, or null for anything else */
    public PaintScreen(Identifier key, MobShape.Result mob) {
        super(Component.literal("Paint"));
        this.key = key;
        this.block = PaintKeys.faces(key) == 6 ? BlockShape.of(key) : null;
        this.mob = mob;
        this.hidden = new boolean[mob == null ? 0 : mob.model().pieces.length];
        // plain mobs of the same kind don't have these, so their body has to be painted below them
        if (mob != null) for (int i = 1; i < mob.parts().size(); i++) hidden[hidden.length - mob.parts().size() + i] = PaintKeys.mobLayer(mob.parts().get(i).key()).isFlat();
        this.hidden2 = hidden.clone();
        this.shape = mob != null ? mob.model() : isSolid() ? block.model : ShapeModel.of(key);
        this.faces = shape != null ? 1 : PaintKeys.faces(key);
        this.cube = faces > 1 ? ShapeModel.sixFaces(block.model) : null;
        this.flat = block != null && block.kind == BlockShape.Kind.FLAT;
        this.tabbed = faces > 1 && !flat;
        this.pixels = new int[shape != null ? shape.texW * shape.texH : PaintKeys.pixels(key)];
        // re-painting something that's already painted: start from the painting it has now
        if (mob != null) mob.load(pixels);
        int[] painted = mob != null ? null : ClientPaints.get(key);
        if (painted != null && isSolid()) painted = PaintKeys.toImage(key, painted);
        if (painted != null && painted.length == pixels.length) System.arraycopy(painted, 0, pixels, 0, pixels.length);
        if (painted == null && PaintKeys.isArmorPiece(key)) startFromSet();
        if (faces == 1) face = 0;
        else if (block.model != null) face = block.mainFace;
        this.liquid = PaintKeys.isLiquid(key);
        if (liquid) opacity = 0.6f;
        if (mob != null) this.reference = mob.reference();
        else if (isSolid()) {
            int[] normal = OriginalTexture.of(key, 6);
            this.reference = normal == null ? null : PaintKeys.toImage(key, normal);
        } else this.reference = shape != null ? OriginalTexture.ofShape(key) : OriginalTexture.of(key, faces);
        this.original = reference != null && shape == null && block != null && block.model != null ? PaintKeys.toImage(key, reference) : reference;
        this.match = createMatch();
        if (tabbed && PersonalOptions.separateFaces()) separateFaces();
        if (faces > 1) {
            // the front is north
            sYaw = tabbed && !linked[2] ? 145 : -35;
            sPitch = 28;
            // flowers are easier to paint on their canvas
            if (tabbed && PersonalOptions.view3d()) shape = cube;
        }
        shape2 = faces == 1 ? shape : PersonalOptions.secondView3d() ? cube : null;
        sYaw2 = sYaw + 180;
        sPitch2 = sPitch;
        setColorFromHsv();
        colors.onResize(this::placeColors);
        loadEffects(PaintLayers.take(key));
    }

    private void loadEffects(byte[] data) {
        rendered = pixels.clone();
        layers = PaintLayers.read(data, imageWidth(), rendered);
    }

    /** In worlds from before 2.4.0, the piece looks like the painting of the whole set so far. */
    private void startFromSet() {
        int[] set = ClientPaints.get(PaintKeys.armorSet(key));
        if (set == null || set.length != pixels.length) return;
        boolean[] used = shape.used(-1);
        for (int i = 0; i < used.length; i++) if (used[i]) pixels[i] = set[i];
    }

    /** Is this a block that could also be painted on a flat canvas? Its pixels and faces are the same in both. */
    private boolean in3d() { return shape != null && faces > 1; }

    private void setView3d(boolean on) {
        endStroke();
        settle();
        selection = null;
        shape = on ? cube : null;
        if (tabbed) PersonalOptions.setView3d(on);
        rebuildWidgets();
    }

    private void setSecondView3d(boolean on) {
        endStroke();
        settle();
        selection = null;
        shape2 = on ? cube : null;
        PersonalOptions.setSecondView3d(on);
        rebuildWidgets();
    }

    private boolean usesSecond() { return inSecond && showsSecond(); }

    /** The shape in the view that's used, or null if that's a canvas. */
    private ShapeModel current() { return usesSecond() ? shape2 : shape; }

    /** @param at see pixelAt */
    private ShapeModel.Face side(int[] at) { return at == null || at[2] < 0 ? null : current().faces.get(at[2]); }

    /** Turns the block if this face can't be seen. */
    private void turnTo(int f) {
        boolean second = !in3d();
        if (cube == null || second && (!showsSecond() || shape2 == null)) return;
        View view = second ? secondView() : firstView();
        for (ShapeModel.Face side : cube.faces) if (side.vMin() / N == f && facing(view, side)) return;
        float yaw = f < 2 ? view.yaw : new int[]{180, 0, 90, -90}[f - 2] - 35, pitch = f == 0 ? -28 : f == 1 ? 28 : Math.clamp(view.pitch, -45, 45);
        if (second) {
            sYaw2 = yaw;
            sPitch2 = pitch;
        } else {
            sYaw = yaw;
            sPitch = pitch;
        }
    }

    /** Starts with only the sides if the top or the front looks different from them, normally or in the painting so far. */
    private void separateFaces() {
        for (int[] look : new int[][]{reference, pixels}) {
            if (look == null) continue;
            // the front is north, so it only counts as the look of the sides if nothing else does
            int side = -1, most = 0;
            for (int f : new int[]{3, 5, 4, 2}) {
                if (!linked[f] || !isUsed(f)) continue;
                int same = 0;
                for (int other = 2; other < 6; other++) if (linked[other] && isUsed(other) && looksSame(look, f, other)) same++;
                if (same <= most) continue;
                most = same;
                side = f;
            }
            if (side < 0) return;
            // on chests, no side is exactly like another one, but they still belong together
            boolean mixed = look == reference && most == 1 && side != 2;
            for (int f = 0; f < 6; f++) if (isUsed(f) && !looksSame(look, side, f) && !(mixed && f > 2)) linked[f] = false;
            if (!allFaces()) face = side;
        }
    }

    /** Does any pixel of this face show? */
    private boolean isUsed(int f) {
        for (int i = 0; i < P; i++) if (block.uses(f, i % N, i / N)) return true;
        return false;
    }

    private static boolean looksSame(int[] look, int a, int b) {
        return Arrays.equals(look, a * P, (a + 1) * P, look, b * P, (b + 1) * P);
    }

    private Match createMatch() {
        if (reference == null) return null;
        if (shape != null) return new Match(shape.texW, reference, shape.used(-1), shape.faces.stream().map(f -> new Match.Area(f.uMin(), f.vMin(), f.uMax(), f.vMax())).toList());
        if (block == null || block.kind == BlockShape.Kind.CUBE) return new Match(N, reference, null, Match.faces(faces, N));
        boolean[] used = new boolean[reference.length];
        for (int i = 0; i < used.length; i++) used[i] = block.uses(i / P, i % N, i % P / N);
        // flowers have the same canvas on every side
        return new Match(N, reference, used, flat ? List.of(new Match.Area(0, face * N, N, (face + 1) * N)) : Match.faces(faces, N));
    }

    /** Blocks that are painted on their 3D shape. Their pixels are laid out like PaintKeys.toImage while they're in here. */
    private boolean isSolid() {
        return block != null && block.kind == BlockShape.Kind.SOLID;
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        toolButtons.clear();
        pieceTabs.clear();
        boolean block = tabbed;
        boolean shapeTabs = shape != null && shape.pieces.length > 1;
        tabY = 30;
        canvasY = block || shapeTabs ? 50 : 30;
        // there's a button below them, both views are equally large, and the keys are at the bottom
        int space = showsSecond() ? (height - canvasY - 36) / 2 : height - canvasY - 30;
        cell = Math.max(4, Math.min(14, Math.min(space / N, (width - 316) / N)));
        int besideHistory = (width - HistoryPanel.SPACE - 316) / N;
        roomy = besideHistory >= Math.min(cell, 10);
        if (roomy) cell = Math.min(cell, besideHistory);
        // the buttons at the bottom are wider than the preview
        int besideBoth = (width - HistoryPanel.SPACE - EffectsPanel.SPACE - 350) / N;
        roomyEffects = roomy && besideBoth >= Math.min(cell, 10);
        if (roomyEffects) cell = Math.min(cell, besideBoth);
        int canvasW = cell * N;
        int total = 70 + 8 + canvasW + 10 + 104 + 12 + 100;
        int left = Math.max(roomy ? HistoryPanel.SPACE + 2 : 2, Math.min((width - total) / 2, roomyEffects ? width - EffectsPanel.SPACE - total - 34 : width));
        middle = roomy ? left + total / 2 : width / 2;
        canvasX = left + 78;
        viewX = canvasX;
        viewY = canvasY;
        viewSize = canvasW;
        secondY = canvasY + canvasW + 20;
        pickX = canvasX + canvasW + 10;
        pickY = canvasY;
        pickSize = 76;
        hueY = pickY + pickSize + 4;
        prevX = pickX + 104 + 12;
        int previewY = Math.max(canvasY, roomyEffects ? 0 : tabY + 17); // the button for the effects comes first
        prevY = previewY + (shape == null ? 12 : 17); // below the title, or the button for the other side
        // Done / Later sit at the bottom of the preview column
        int doneY = height - 48;
        matchColors = ClientOptions.is(PaintOption.MATCH_COLORS);
        matchOutlines = ClientOptions.is(PaintOption.MATCH_OUTLINES);
        statusY = doneY - 3 - (match == null ? 0 : (matchColors ? 10 : 0) + (matchOutlines ? 10 : 0));
        int previewSpace = statusY - prevY - 18; // without the button for the original
        prevSize = showsOriginal() && showsPreview() ? Math.clamp((previewSpace - 14) / 2, 36, 100) : Math.clamp(previewSpace - 26, 50, 100);
        // the flat preview has nine tiles with whole pixels
        if (shape == null && faces == 1) prevSize = 3 * N * (prevSize >= 90 ? 2 : 1);
        int toggleY = showsPreview() ? prevY + prevSize + 3 : prevY;
        originalY = toggleY + 17;
        textY = showsOriginal() ? originalY + prevSize + 3 : originalY;

        // In low windows the buttons start above the canvas, or "All faces" would be cut off
        Tool[] tools = Tool.values();
        boolean deselects = block && PersonalOptions.onlySelected();
        // the button for copying has two lines if there's room for that
        int copyRows = 2, rows = tools.length + (faces > 1 ? 7 : 6) + (block ? 1 + copyRows : 0) + (deselects ? 1 : 0) + (trace ? 1 : 0) + (roomy ? 0 : 1), gaps = faces > 1 ? 12 : 6;
        compact = (height - 32 - gaps) / rows - 2 < 14;
        int toolRows = compact ? (tools.length + 1) / 2 : tools.length;
        rows += toolRows - tools.length;
        if (compact && block) rows -= --copyRows;
        int bh = Math.min(18, (height - 32 - gaps) / rows - 2);
        int columnH = rows * (bh + 2) + gaps - 2;
        int bx = left, by = Math.clamp(height - columnH - 12, 28, canvasY), bw = 70;
        int historyY = by;
        if (!roomy) by += bh + 2; // below the button for the history
        for (int i = 0; i < tools.length; i++) {
            Tool t = tools[i];
            Button.Builder b = Button.builder(Component.empty(), btn -> { setTool(t); refreshButtons(); });
            if (compact) b.bounds(bx + i % 2 * bw / 2, by + i / 2 * (bh + 2), bw / 2, bh).tooltip(Tooltip.create(Component.literal(t.label)));
            else b.bounds(bx, by + i * (bh + 2), bw, bh);
            toolButtons.add(addRenderableWidget(b.build()));
        }
        by += toolRows * (bh + 2) + 6;
        // three rows for the settings of the tool, which only show if it has them
        sizeBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { nextSize(); refreshButtons(); })
                .bounds(bx, by, bw, bh).tooltip(Tooltip.create(Component.literal("Click for up to " + MAX_CLICKED + ", or scroll over the canvas for up to " + MAX_BRUSH))).build());
        spreadSlider = addRenderableWidget(new Slider(bx, by, bw, bh, "Spread: ", "How different the colors can be that this goes over", () -> spread, v -> spread = v));
        by += bh + 2;
        varySlider = addRenderableWidget(new Slider(bx, by, bw, bh, "Vary: ", "Random color variation. Every pixel gets a slightly different color.", () -> tool.variation, v -> tool.variation = v));
        by += bh + 2;
        coverSlider = addRenderableWidget(new Slider(bx, by, bw, bh, "Cover: ", "How much of the color goes on. With a low one, dark and light colors add shading to what's already painted.", () -> cover, v -> cover = v));
        amountSlider = addRenderableWidget(new Slider(bx, by, bw, bh, "Amount: ", "How many pixels it sprays", () -> amount, v -> amount = v));
        traceBtn = addRenderableWidget(Button.builder(Component.empty(), b -> toggleTrace())
                .bounds(bx, by + (bh + 2), bw, bh).build());
        traceBtn.active = reference != null;
        otherSideBtn = null;
        if (shape != null) otherSideBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            PersonalOptions.setShowOtherSide(!PersonalOptions.showOtherSide());
            rebuildWidgets();
        }).bounds(prevX, previewY, 100, 14).build());
        second3dBtn = null;
        boolean both = showsSecond() && faces > 1;
        secondBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            if (hasOneCanvas()) PersonalOptions.setShowSecondCanvas(!showsSecond());
            else PersonalOptions.setShowSecondView(!showsSecond());
            rebuildWidgets();
        }).bounds(canvasX, canvasY + canvasW + 3, both ? canvasW / 2 - 1 : canvasW, 14).tooltip(Tooltip.create(Component.literal(hasOneCanvas() ? "Another view that you can enlarge and paint on" : "Another view that you can turn, enlarge and paint on"))).build());
        if (both) second3dBtn = addRenderableWidget(Button.builder(Component.empty(), b -> setSecondView3d(shape2 == null))
                .bounds(canvasX + canvasW / 2 + 1, canvasY + canvasW + 3, canvasW - canvasW / 2 - 1, 14).tooltip(Tooltip.create(Component.literal("Is the 2nd view in 3D, or a flat canvas?"))).build());
        originalBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            PersonalOptions.setShowOriginal(!PersonalOptions.showOriginal());
            rebuildWidgets();
        }).bounds(prevX, toggleY, 100, 14).build());
        originalBtn.active = reference != null;
        originalBtn.setTooltip(Tooltip.create(Component.literal(reference == null ? "This has no normal texture" : "Right-click a pixel of it to pick its colour")));
        if (trace) {
            addRenderableWidget(new Slider(bx, by + 2 * (bh + 2), bw, bh, "", "How strongly the normal texture shows", () -> traceOpacity, v -> traceOpacity = v));
            by += bh + 2; // everything below moves down
        }
        addRenderableWidget(Button.builder(Component.literal("Undo [^Z]"), b -> undo())
                .bounds(bx, by + 2 * (bh + 2), bw, bh).build());
        fillBtn = addRenderableWidget(Button.builder(Component.empty(), b -> fillFace())
                .bounds(bx, by + 3 * (bh + 2), bw, bh).build());
        by += 4 * (bh + 2) + 6;

        viewBtn = null;
        if (faces > 1) viewBtn = addRenderableWidget(Button.builder(Component.empty(), b -> setView3d(!in3d()))
                .bounds(bx, by + (block ? 1 + copyRows + (deselects ? 1 : 0) : 0) * (bh + 2), bw, bh).tooltip(Tooltip.create(Component.literal("Paint on the block itself or on a flat canvas [V]"))).build());
        deselectBtn = null;
        if (block) {
            if (deselects) {
                deselectBtn = addRenderableWidget(Button.builder(Component.literal("Deselect"), b -> deselect())
                        .bounds(bx, by, bw, bh).tooltip(Tooltip.create(Component.literal("With no face selected, you can draw on all of them, each on its own"))).build());
                by += bh + 2;
            }
            allBtn = addRenderableWidget(Button.builder(Component.empty(), b -> setAllFaces(!allFaces()))
                    .bounds(bx, by, bw, bh).build());
            copyBtn = addRenderableWidget(new WrappedButton(bx, by + bh + 2, bw, copyRows * (bh + 2) - 2, this::copyFace));
            copyBtn.setMessage(Component.literal(compact ? "Copy blue" : "Copy from blue to selected"));
            int tw = (canvasW - 5 * 2) / 6;
            for (int i = 0; i < 6; i++) {
                int f = TAB_FACES[i];
                String label = tw >= 38 ? PaintKeys.FACE_NAMES[f] : tw >= 22 ? MID[f] : TINY[f];
                tabs[i] = addRenderableWidget(Button.builder(Component.literal(label), b -> selectFace(f))
                        .bounds(canvasX + i * (tw + 2), tabY, tw, 16).build());
                tabs[i].setTooltip(Tooltip.create(faceHelp(f)));
            }
        }
        history.hide();
        if (roomy) history.show(font, 8, tabY, 18, height - 8, this::addRenderableWidget);
        else {
            if (historyOpen) {
                for (var child : children()) if (child instanceof AbstractWidget w && w.getX() >= bx && w.getX() < bx + bw) ClientCompat.setVisible(w, false);
                history.show(font, bx, historyY + bh + 2, bh, height - 8, this::addRenderableWidget);
            }
            historyBtn = addRenderableWidget(Button.builder(Component.literal(historyOpen ? "< Tools" : "History"), b -> toggleHistory())
                    .bounds(bx, historyY, bw, bh).build());
        }
        if (shapeTabs) {
            int n = shape.pieces.length + 1;
            int tw = (canvasW - (n - 1) * 2) / n;
            for (int i = 0; i < n; i++) {
                int pc = i - 1;
                String label = pc < 0 ? "All" : shape.pieces[pc];
                if (tw < 38) label = label.substring(0, Math.min(label.length(), tw < 20 ? 1 : tw < 28 ? 3 : 4));
                pieceTabs.add(addRenderableWidget(Button.builder(Component.literal(label), b -> selectPiece(pc))
                        .bounds(canvasX + i * (tw + 2), tabY, tw, 16).build()));
            }
        }

        addWornButtons(wornButtons, hidden, viewY);
        if (showsSecond()) addWornButtons(wornButtons2, hidden2, secondY);
        else wornButtons2.clear();

        alphaY = hueY + 12;
        extra = liquid ? 12 : 0;
        hexField = new EditBox(font, pickX + 26, hueY + 14 + extra, pickSize - 26, 14, Component.literal("hex"));
        hexField.setMaxLength(7);
        hexField.setResponder(this::onHexTyped);
        addRenderableWidget(hexField);
        palY = hueY + 34 + extra;
        colorsBtn = null;
        placeColors();
        if (foldsColors) colorsBtn = addRenderableWidget(Button.builder(Component.literal(colorsOpen ? "< Palette" : "My Colors"), b -> {
            colorsOpen = !colorsOpen;
            rebuildWidgets();
        }).bounds(pickX, palY + 4 * ColorPanel.CELL, ColorPanel.WIDTH, 11).build());

        // versions before 2.4.0 don't know what to do with the last button
        boolean canPass = custom == 0 && ClientPlayNetworking.canSend(Payloads.PassPaint.ID);
        // in narrow windows this column is cut off, but these have to stay in reach
        int buttonX = Math.min(prevX, Math.max(pickX + 80, width - 102));
        int buttonW = Math.clamp(width - buttonX - 2, 50, canPass ? 134 : 100), half = canPass ? (buttonW - 2) / 2 : buttonW;
        doneBtn = addRenderableWidget(Button.builder(Component.empty(), b -> done())
                .bounds(buttonX, doneY, half, 20).build());
        addRenderableWidget(Button.builder(Component.literal(custom == 0 ? "Later" : "Cancel"), b -> onClose())
                .bounds(buttonX + buttonW - half, canPass ? doneY : doneY + 22, half, 20).build());
        if (canPass) addRenderableWidget(Button.builder(Component.literal("Let someone else do this"), b -> pass())
                .bounds(buttonX, doneY + 22, buttonW, 20).tooltip(Tooltip.create(Component.literal("You can't paint this for 2 minutes"))).build());
        effects.hide();
        if (roomyEffects) effects.show(width - EffectsPanel.WIDTH - 8, tabY, EffectsPanel.WIDTH, height - 8, this::addRenderableWidget);
        else {
            boolean open = effectsOpen;
            effectsBtn = addRenderableWidget(Button.builder(Component.literal(open ? "< Preview" : "Effects"), b -> {
                effectsOpen = !open;
                rebuildWidgets();
            }).bounds(buttonX, tabY, Math.min(buttonW, 100), 14).build());
            if (open) {
                ClientCompat.setVisible(originalBtn, false);
                if (otherSideBtn != null) ClientCompat.setVisible(otherSideBtn, false);
                effects.show(buttonX, tabY + 17, buttonW, statusY - 1, this::addRenderableWidget);
            }
        }
        refreshButtons();
        updateHexField();
        if (tutorial == null && custom == 0 && !SetupScreen.SKIP && !PersonalOptions.isTutorialDone()) tutorial = createTutorial();
    }

    /** Below the colors that were used last, or in place of the palette if there's not enough room. */
    private void placeColors() {
        recentY = palY + 4 * ColorPanel.CELL + 12;
        savedY = recentY + 2 * ColorPanel.CELL + 12;
        int room = (height - 14 - savedY) / ColorPanel.CELL;
        foldsColors = room < 2;
        colors.hide();
        if (!foldsColors) colors.show(pickX, savedY, room);
        else if (colorsOpen) colors.show(pickX, palY, 4);
    }

    /** Not in low windows, where even the first row would be cut off. */
    private boolean showsRecent() { return recentY + ColorPanel.CELL - 1 <= height; }

    private boolean showsPalette() { return !foldsColors || !colorsOpen; }

    /** It only has steps for what can be done with this block, item or mob. */
    private Tutorial createTutorial() {
        boolean shapeTabs = !pieceTabs.isEmpty();
        Tutorial t = new Tutorial(this, font, () -> PersonalOptions.setTutorialDone(true));
        t.add(shape != null ? "shape" : "canvas", () -> new ScreenRectangle(canvasX, canvasY, cell * N, cell * N));
        t.add("tools", () -> around(toolButtons));
        t.add("colors", () -> new ScreenRectangle(pickX, pickY, 6 * 13 - 1, palY + 4 * 13 - 1 - pickY));
        t.add("saved_colors", () -> colorsBtn != null && !colorsOpen ? colorsBtn.getRectangle() : colors.area());
        t.add(PersonalOptions.scrollZooms() ? "zoom_swapped" : "zoom", () -> new ScreenRectangle(canvasX, canvasY, cell * N, cell * N));
        if (tabbed) {
            t.add(deselectBtn != null ? "faces" : "faces_any", () -> around(Arrays.asList(tabs)));
            if (deselectBtn != null) t.add("deselect", () -> deselectBtn.getRectangle());
            t.add("copy_face", () -> around(List.of(allBtn, copyBtn)));
        }
        else if (shapeTabs) t.add("pieces", () -> around(pieceTabs));
        t.add(hasOneCanvas() ? "second_canvas" : "second_view", () -> secondBtn.getRectangle());
        if (reference != null) t.add("original", () -> showsOriginal() ? new ScreenRectangle(prevX, originalY - 17, Math.max(100, prevSize), prevSize + 17) : ClientCompat.isVisible(originalBtn) ? originalBtn.getRectangle() : null);
        t.add("select", () -> toolButtons.get(Tool.SELECT.ordinal()).getRectangle());
        t.add("history", () -> roomy ? new ScreenRectangle(8, tabY, HistoryPanel.WIDTH, height - 8 - tabY) : historyBtn.getRectangle());
        t.add("effects", () -> roomyEffects ? new ScreenRectangle(width - EffectsPanel.WIDTH - 8, tabY, EffectsPanel.WIDTH, height - 8 - tabY) : effectsBtn.getRectangle());
        return t.add("done", () -> new ScreenRectangle(doneBtn.getX(), doneBtn.getY(), Math.clamp(width - doneBtn.getX() - 2, 50, 134), 42));
    }

    private static ScreenRectangle around(Iterable<? extends AbstractWidget> widgets) {
        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = 0, bottom = 0;
        for (AbstractWidget w : widgets) {
            left = Math.min(left, w.getX());
            top = Math.min(top, w.getY());
            right = Math.max(right, w.getRight());
            bottom = Math.max(bottom, w.getBottom());
        }
        return new ScreenRectangle(left, top, right - left, bottom - top);
    }

    /** On top of one of the views. */
    private void addWornButtons(List<Button> buttons, boolean[] hidden, int top) {
        buttons.clear();
        for (int i = 0, y = top + 3; i < hidden.length; i++) {
            if (!mob.isWorn(i)) continue;
            int pc = i;
            buttons.add(addWidget(Button.builder(Component.empty(), b -> {
                settle();
                selection = null;
                hidden[pc] = !hidden[pc];
                refreshButtons();
            }).bounds(viewX + 3, y, Math.min(80, viewSize - 6), 14).tooltip(Tooltip.create(Component.literal("Shows or hides it here, so that you can paint what's below it"))).build()));
            y += 16;
        }
    }

    private void refreshWornButtons(List<Button> buttons, boolean[] hidden) {
        for (int i = 0; i < buttons.size(); i++) {
            int pc = hidden.length - buttons.size() + i;
            ClientCompat.setVisible(buttons.get(i), piece < 0);
            buttons.get(i).setMessage(Component.literal(shape.pieces[pc] + ": " + (hidden[pc] ? "off" : "ON")));
        }
    }

    private boolean showsColumn() { return roomyEffects || !effectsOpen; }

    /** For 3D shapes it's only the other side, because the canvas is a preview already. */
    private boolean showsPreview() { return showsColumn() && (shape == null || PersonalOptions.showOtherSide()); }

    /** Items and liquids can't be turned, so they have their own option for the second view. */
    private boolean hasOneCanvas() { return shape == null && faces == 1; }

    private boolean showsSecond() { return hasOneCanvas() ? PersonalOptions.showSecondCanvas() : PersonalOptions.showSecondView(); }

    private boolean showsOriginal() { return showsColumn() && reference != null && PersonalOptions.showOriginal(); }

    @Override
    public void tick() {
        super.tick();
        if (dragging == 1 && tool == Tool.SPRAY && stroke != null) {
            int[] at = pixelAt(lastMouseX, lastMouseY);
            if (at != null) applyTool(at, lastMouseX, lastMouseY, false, false);
        }
        // the host can change these at any time
        if (matchColors != ClientOptions.is(PaintOption.MATCH_COLORS) || matchOutlines != ClientOptions.is(PaintOption.MATCH_OUTLINES)) rebuildWidgets();
    }

    private boolean isGoodEnough() {
        if (match == null || !matchColors && !matchOutlines) return true;
        Match.Score score = match.of(pixels);
        return score.colors() >= ClientOptions.percentage(PaintOption.MATCH_COLORS) && score.outlines() >= ClientOptions.percentage(PaintOption.MATCH_OUTLINES);
    }

    private void drawMatch(Graphics ctx) {
        boolean enough = isGoodEnough();
        if (doneBtn.active != enough) {
            doneBtn.active = enough;
            doneBtn.setTooltip(enough ? null : Tooltip.create(Component.literal("The host wants paintings that look more like the original.")));
        }
        if (match == null) return;
        int y = statusY;
        if (matchColors) {
            drawMatch(ctx, "Colors", match.of(pixels).colors(), ClientOptions.percentage(PaintOption.MATCH_COLORS), y);
            y += 10;
        }
        if (matchOutlines) drawMatch(ctx, "Outlines", match.of(pixels).outlines(), ClientOptions.percentage(PaintOption.MATCH_OUTLINES), y);
    }

    private void drawMatch(Graphics ctx, String name, int percent, int needed, int y) {
        ctx.text(font, name + ": " + percent + "/" + needed + "%", prevX, y, percent >= needed ? 0xFF55FF55 : 0xFFFF7777, false);
    }

    private void toggleTrace() {
        trace = reference != null && !trace;
        rebuildWidgets(); // makes room for the slider
    }

    private void toggleHistory() {
        historyOpen = !historyOpen;
        rebuildWidgets();
    }

    /** From 0 to 100%. */
    private static class Slider extends AbstractSliderButton {
        private final String label;
        private final Supplier<Float> get;
        private final Consumer<Float> set;

        Slider(int x, int y, int width, int height, String label, String tooltip, Supplier<Float> get, Consumer<Float> set) {
            super(x, y, width, height, Component.empty(), get.get());
            this.label = label;
            this.get = get;
            this.set = set;
            setTooltip(Tooltip.create(Component.literal(tooltip)));
            updateMessage();
        }

        /** The value can be another one after changing the tool. */
        void refresh(boolean show) {
            ClientCompat.setVisible(this, show);
            value = get.get();
            updateMessage();
        }

        @Override
        protected void updateMessage() { setMessage(Component.literal(label + Math.round(value * 100) + "%")); }

        @Override
        protected void applyValue() { set.accept((float) value); }
    }

    /** Goes on in the next line if the text is too long. */
    private static class WrappedButton extends ModButton {
        private final Runnable onPress;

        WrappedButton(int x, int y, int width, int height, Runnable onPress) {
            super(x, y, width, height, Component.empty());
            this.onPress = onPress;
        }

        @Override
        protected void pressed() { onPress.run(); }

        @Override
        protected void draw(Graphics ctx) {
            drawBox(ctx);
            var font = Minecraft.getInstance().font;
            var lines = font.split(getMessage(), getWidth() - 4);
            int y = getY() + (getHeight() - lines.size() * 9 + 1) / 2;
            for (var line : lines) {
                ctx.centeredText(font, line, getX() + getWidth() / 2, y, active ? 0xFFFFFFFF : 0xFFA0A0A0);
                y += 9;
            }
        }
    }

    /** A pixel of the normal texture, as see-through as the slider says. */
    private static int traced(int color) {
        return (color & 0xFFFFFF) | Math.round(traceOpacity * 255) << 24;
    }

    private void refreshButtons() {
        for (int i = 0; i < toolButtons.size(); i++) {
            Tool t = Tool.values()[i];
            toolButtons.get(i).setMessage(compact ? Component.literal(t.shortLabel).withStyle(t == tool ? ChatFormatting.YELLOW : ChatFormatting.WHITE)
                    : Component.literal(t == tool ? "> " + t.label : t.label));
        }
        boolean shown = roomy || !historyOpen;
        ClientCompat.setVisible(sizeBtn, shown && tool != Tool.FILL);
        spreadSlider.refresh(shown && tool == Tool.FILL);
        varySlider.refresh(shown && tool.paints());
        coverSlider.refresh(shown && tool == Tool.SOFT);
        amountSlider.refresh(shown && tool == Tool.SPRAY);
        sizeBtn.setMessage(Component.literal("Size: " + (tool == Tool.SPRAY ? spraySize : brushSize)));
        traceBtn.setMessage(Component.literal("Trace: " + (trace ? "ON" : "off")));
        if (otherSideBtn != null) otherSideBtn.setMessage(Component.literal("Other side: " + (showsPreview() ? "on" : "off")));
        originalBtn.setMessage(Component.literal("Original: " + (showsOriginal() ? "on" : "off")));
        fillBtn.setMessage(Component.literal(isSheet() ? (piece < 0 ? isAnythingHidden() ? "Fill shown" : "Fill all" : "Fill " + shape.pieces[piece])
                : tabbed && !allFaces() && linkedCount() > 0 ? (linkedCount() > 1 ? "Fill faces" : "Fill face") : "Fill all"));
        if (allBtn != null) {
            allBtn.setMessage(allFaces() ? Component.literal("All faces: ON").withStyle(ChatFormatting.GREEN) : Component.literal("All faces: off"));
            allBtn.setTooltip(Tooltip.create(Component.literal("All faces [A]\n").append(Component.literal(allFaces() ? "Click = only the blue one" : "Click = select all of them, so you paint on every face at once").withStyle(ChatFormatting.GRAY))));
            copyBtn.active = linkedCount() > 1;
            copyBtn.setTooltip(Tooltip.create(Component.literal(copyBtn.active ? "Replaces the other selected faces with a copy of the one with the blue outline" : "Select more faces first, with Shift-click or All faces")));
        }
        followMirrors();
        if (deselectBtn != null) deselectBtn.active = linkedCount() > 0;
        refreshWornButtons(wornButtons, hidden);
        refreshWornButtons(wornButtons2, hidden2);
        secondBtn.setMessage(toggleLabel(secondBtn, "2nd view", "2nd", showsSecond(), "on"));
        if (second3dBtn != null) second3dBtn.setMessage(toggleLabel(second3dBtn, "3D", "3D", shape2 != null, "ON"));
        if (viewBtn != null) viewBtn.setMessage(Component.literal("3D view: " + (in3d() ? "ON" : "off")));
        doneBtn.setMessage(Component.literal("Done"));
    }

    /** In small windows there's only room for the name, so then it's green while it's on. */
    private static Component toggleLabel(Button button, String name, String shortName, boolean on, String onText) {
        if (button.getWidth() < 70) return Component.literal(shortName).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.WHITE);
        return Component.literal(name + ": " + (on ? onText : "off"));
    }

    // ------------------------------------------------------------------ faces

    private int linkedCount() {
        int n = 0;
        for (boolean b : linked) if (b) n++;
        return n;
    }

    private boolean allFaces() {
        return linkedCount() == 6;
    }

    /** Click a face: edit just that one. Shift-click: add it to (or take it out of) the faces you're editing. */
    private void selectFace(int f) {
        settle();
        if (Input.isShiftHeld()) { toggleFace(f); return; }
        setFace(f);
        Arrays.fill(linked, false);
        linked[f] = true;
        turnTo(f);
        refreshButtons();
    }

    private void setFace(int f) {
        // what's selected on the canvas stays in the same place
        if (selection != null && selection.side == null) selection = new Selection(selection.x1, selection.y1 + (f - face) * N, selection.x2, selection.y2 + (f - face) * N, null);
        face = f;
    }

    /** Then every face can be painted, but only one at a time. */
    private void deselect() {
        settle();
        Arrays.fill(linked, false);
        refreshButtons();
    }

    /** Only what's painted from then on goes on all of them. */
    private void toggleFace(int f) {
        settle();
        if (linked[f]) {
            if (linkedCount() == 1) return;
            linked[f] = false;
            if (f == face) for (int i = 0; i < 6; i++) if (linked[i]) { setFace(i); break; }
        } else {
            if (linkedCount() == 0) setFace(f);
            linked[f] = true;
            turnTo(f);
        }
        refreshButtons();
    }

    private void setAllFaces(boolean on) {
        settle();
        Arrays.fill(linked, on);
        linked[face] = true;
        refreshButtons();
    }

    /** The main face goes on the other selected ones. */
    private void copyFace() {
        pushUndo();
        for (int f = 0; f < 6; f++) if (f != face && linked[f]) System.arraycopy(pixels, face * P, pixels, f * P, P);
    }

    private static Component faceHelp(int f) {
        return Component.literal(PaintKeys.FACE_NAMES[f] + " face\n").append(Component.literal("Click = only this one\nShift-click = add it or take it out").withStyle(ChatFormatting.GRAY));
    }

    /** Shorter, because it covers a part of the preview. */
    private Component previewHelp(int f) {
        Component name = Component.literal(PaintKeys.FACE_NAMES[f] + " face");
        return Input.isShiftHeld() ? name : name.copy().append(Component.literal("\nShift = several").withStyle(ChatFormatting.GRAY));
    }

    /** Short, because there can be many: "Top, N, S". */
    private String linkedNames() {
        StringBuilder b = new StringBuilder();
        for (int f : TAB_FACES) if (linked[f]) b.append(b.isEmpty() ? "" : ", ").append(f < 2 || linkedCount() == 1 ? PaintKeys.FACE_NAMES[f] : MID[f]);
        return b.toString();
    }

    private int off() {
        return face * P;
    }

    // ------------------------------------------------------------------ colour

    private void setColorFromHsv() {
        color = 0xFF000000 | (Color.HSBtoRGB(hue, sat, val) & 0xFFFFFF);
        updateHexField();
    }

    /** What the brush actually puts down: the colour, plus the opacity for liquids. */
    private int brushColor() {
        if (!liquid) return color;
        int a = Math.max(1, Math.round(opacity * 255));
        return (a << 24) | (color & 0xFFFFFF);
    }

    /** Takes over the colour of a pixel, and for liquids also its opacity. */
    private void pickColor(int pixel) {
        if ((pixel >>> 24) == 0) return;
        if (liquid) opacity = (pixel >>> 24) / 255f;
        setColor(pixel);
    }

    private void setColor(int argb) {
        color = 0xFF000000 | argb;
        float[] hsb = Color.RGBtoHSB((color >> 16) & 255, (color >> 8) & 255, color & 255, null);
        if (hsb[1] > 0.001f && hsb[2] > 0.001f) hue = hsb[0];
        sat = hsb[1];
        val = hsb[2];
        updateHexField();
    }

    private void updateHexField() {
        if (hexField == null) return;
        updatingHex = true;
        hexField.setValue(String.format("#%06X", color & 0xFFFFFF));
        updatingHex = false;
    }

    private void onHexTyped(String s) {
        if (updatingHex) return;
        String h = s.startsWith("#") ? s.substring(1) : s;
        if (h.length() == 6) {
            try {
                int rgb = Integer.parseInt(h, 16);
                int c = 0xFF000000 | rgb;
                float[] hsb = Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
                hue = hsb[0]; sat = hsb[1]; val = hsb[2];
                color = c;
            } catch (NumberFormatException ignored) {}
        }
    }

    private void remember(int c) {
        RECENT.remove((Integer) c);
        RECENT.add(0, c);
        while (RECENT.size() > 8) RECENT.remove(RECENT.size() - 1);
    }

    // ------------------------------------------------------------------ painting

    private void pushUndo() {
        settle();
        takeOver();
        tweaking = -1;
        undo.push(new State(layers, rendered));
        while (undo.size() > 64) undo.removeLast();
    }

    private void undo() {
        endStroke();
        settle();
        tweaking = -1;
        if (undo.isEmpty()) return;
        State last = undo.pop();
        layers = last.layers;
        rendered = last.rendered;
        System.arraycopy(rendered, 0, pixels, 0, pixels.length);
        followMirrors();
    }

    /** Pixels can change in many ways. This puts all of that on top of the effects so far. */
    private void takeOver() {
        if (Arrays.equals(rendered, pixels)) return;
        int[] now = pixels.clone();
        layers = layers.painted(rendered, now);
        rendered = now;
    }

    private PaintLayers.Effect effectAt(int layer) { return (PaintLayers.Effect) layers.layers().get(layer); }

    /** Which layers are effects on what's being edited. */
    private List<Integer> shownEffects() {
        if (floating == null) takeOver(); // painting can take some of them away
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < layers.layers().size(); i++) if (layers.layers().get(i) instanceof PaintLayers.Effect e && isEdited(e)) out.add(i);
        return out;
    }

    private boolean isEdited(PaintLayers.Effect e) {
        // a mirror on one face can be dragged to any other
        if (faces > 1 && e.isMirror()) return true;
        if (faces > 1) {
            // in 3D, a selection can be on a face that isn't one of the chosen ones
            for (int f = 0; f < 6; f++) if ((linked[f] || linkedCount() == 0 || selection != null && f == selection.y1 / N) && e.isOn(f)) return true;
            return false;
        }
        return shape == null || shape.faces.stream().filter(this::shows).anyMatch(f -> e.areas().stream().anyMatch(a -> touches(f, a)));
    }

    private void addEffect(PaintEffect effect) {
        endStroke();
        boolean mirror = effect.kind() == PaintEffect.Kind.MIRROR;
        List<Match.Area> areas = mirror ? mirrorAreas() : editedAreas();
        if (mirror) effect = createMirror();
        pushUndo();
        int from = faces > 1 ? areas.getFirst().y1() / N : 0, copies = 0;
        // faces that look the same stay the same, also with noise
        if (!mirror && faces > 1 && areas.stream().allMatch(a -> looksSame(pixels, from, a.y1() / N))) {
            for (Match.Area a : areas) if (a.y1() / N != from) copies |= 1 << a.y1() / N;
            areas = areas.subList(0, 1);
        }
        show(layers.with(new PaintLayers.Effect(effect, List.copyOf(areas), from, copies)));
    }

    private void changeEffect(int layer, PaintEffect effect) {
        PaintLayers.Effect old = effectAt(layer);
        changeEffect(layer, new PaintLayers.Effect(effect, old.areas(), old.face(), old.copies()));
    }

    /** Many changes of the same one are a single step of undo. */
    private void changeEffect(int layer, PaintLayers.Effect effect) {
        endStroke();
        if (tweaking != layer) pushUndo();
        tweaking = layer;
        show(layers.with(layer, effect));
    }

    private void deleteEffect(int layer) {
        endStroke();
        pushUndo();
        show(layers.without(layer));
    }

    private void show(PaintLayers changed) {
        layers = changed;
        rendered = layers.render();
        System.arraycopy(rendered, 0, pixels, 0, pixels.length);
    }

    /** A pasted picture can't be moved any more. */
    private void settle() { floating = null; }

    /** What's selected, or else the chosen faces or the sides of the shape that show. The first one is the main one. */
    private List<Match.Area> editedAreas() {
        if (faces > 1) {
            if (selection == null) return editedFaces().stream().map(PaintScreen::faceArea).toList();
            int from = selection.y1 / N;
            return paintedWith(from).stream().map(f -> new Match.Area(selection.x1, selection.y1 + (f - from) * N, selection.x2, selection.y2 + (f - from) * N)).toList();
        }
        if (selection != null) return List.of(new Match.Area(selection.x1, selection.y1, selection.x2, selection.y2));
        if (shape == null) return List.of(canvasArea());
        return shape.faces.stream().filter(this::shows).map(f -> new Match.Area(f.uMin(), f.vMin(), f.uMax(), f.vMax())).distinct().toList();
    }

    private static Match.Area faceArea(int f) { return new Match.Area(0, f * N, N, (f + 1) * N); }

    /** The chosen ones with the main one first, or all of them if none is chosen. */
    private List<Integer> editedFaces() {
        List<Integer> all = new ArrayList<>(List.of(face));
        for (int f = 0; f < faces; f++) if (f != face && (linked[f] || linkedCount() == 0)) all.add(f);
        return all;
    }

    /** This face, and all others that get whatever is painted on it. */
    private List<Integer> paintedWith(int from) {
        List<Integer> all = new ArrayList<>(List.of(from));
        if (faces > 1 && linked[from]) for (int f = 0; f < 6; f++) if (f != from && linked[f]) all.add(f);
        return all;
    }

    /** How far away the same pixel is on the other faces. The first one is where it's painted. */
    private static int[] copies(List<Integer> faces) { return faces.stream().skip(1).mapToInt(f -> (f - faces.getFirst()) * P).toArray(); }

    /** @param y where it is in the whole painting */
    private int[] copiesAt(int y) { return faces == 1 ? new int[0] : copies(paintedWith(y / N)); }

    /** Faces that aren't chosen can be protected. Without any chosen ones, each can be painted on its own. */
    private boolean canPaint(int y) { return !tabbed || !PersonalOptions.onlySelected() || linkedCount() == 0 || linked[y / N]; }

    /** Everything on one texture, like for mobs, instead of a block with six faces. */
    private boolean isSheet() { return shape != null && faces == 1; }

    private void fillFace() {
        pushUndo();
        Stroke all = new Stroke(pixels, imageWidth(), brushColor(), Tool.FILL.variation, null);
        all.on(isSheet() ? new Match.Area(0, 0, shape.texW, shape.texH) : canvasArea(), faces == 1 ? new int[0] : copies(editedFaces()));
        all.everything(isSheet() ? shape.used(this::shows) : null);
    }

    // ------------------------------------------------------------------ mirrors

    /** What's in one of the views: the shape and how it's turned, or null for both on a canvas. */
    private record Pane(ShapeModel shape, View view, ZoomedView place) {}

    /** The line of a mirror in one of the views. @param side the one of the shape that it's on, or null on a canvas */
    private record MirrorLine(int layer, Mirror mirror, ShapeModel.Face side) {}

    /** One of its ends. */
    private record MirrorDot(MirrorLine line, boolean second, float x, float y) {}

    /** The one that the mouse is dragging. */
    private MirrorDot pulled;

    private Pane pane(boolean second) {
        if (second) return new Pane(shape2, shape2 == null ? null : secondView(), secondPlace());
        return new Pane(shape, shape == null ? null : firstView(), mainPlace());
    }

    private Pane activePane() { return pane(usesSecond()); }

    private PaintEffect createMirror() {
        Match.Area area = mirrorAreas().getFirst();
        int before = (int) shownEffects().stream().map(this::effectAt).filter(e -> e.isMirror() && e.areas().contains(area)).count();
        return Mirror.create(area, before);
    }

    /** A line only makes sense on one side of a shape, or on the same place of all faces. The first one is where it's added. */
    private List<Match.Area> mirrorAreas() {
        if (faces == 1) return selection != null ? editedAreas() : List.of(shape == null ? canvasArea() : area(bestSide()));
        Match.Area here = selection != null ? editedAreas().getFirst() : shownPart(mirrorFace());
        return !tabbed || PersonalOptions.mirrorAll() ? onAllFaces(here) : List.of(here);
    }

    /** The main face, or another one if that can't be seen right now. */
    private int mirrorFace() {
        if (current() == null || PersonalOptions.mirrorFollows() && !PersonalOptions.mirrorAll() || current().faces.stream().anyMatch(f -> f.vMin() / N == face && facing(activeView(), f))) return face;
        ShapeModel.Face side = bestSide();
        return side == null ? face : side.vMin() / N;
    }

    /** Without what's next to the parts of the face that show, except on a canvas. */
    private Match.Area shownPart(int f) {
        int x1 = N, y1 = N, x2 = 0, y2 = 0;
        for (ShapeModel.Face side : cube.faces) {
            if (current() == null || side.vMin() / N != f) continue;
            x1 = Math.min(x1, side.uMin());
            y1 = Math.min(y1, side.vMin() - f * N);
            x2 = Math.max(x2, side.uMax());
            y2 = Math.max(y2, side.vMax() - f * N);
        }
        return x1 >= x2 || y1 >= y2 ? faceArea(f) : new Match.Area(x1, y1 + f * N, x2, y2 + f * N);
    }

    private static Match.Area onFace(Match.Area area, int f) {
        int by = f * N - area.y1() / N * N;
        return new Match.Area(area.x1(), area.y1() + by, area.x2(), area.y2() + by);
    }

    private static List<Match.Area> onAllFaces(Match.Area area) {
        List<Match.Area> all = new ArrayList<>(List.of(area));
        for (int f = 0; f < 6; f++) if (f != area.y1() / N) all.add(onFace(area, f));
        return List.copyOf(all);
    }

    /** New mirrors are the same from then on. */
    private void setMirrorAll(int layer, boolean on) {
        PersonalOptions.setMirrorAll(on);
        endStroke();
        pushUndo();
        PaintLayers.Effect old = effectAt(layer);
        int shown = mirrorFace();
        Match.Area here = old.areas().stream().filter(a -> a.y1() / N == shown).findFirst().orElse(old.areas().getFirst());
        show(layers.with(layer, new PaintLayers.Effect(old.effect(), on ? onAllFaces(here) : List.of(here), here.y1() / N, 0)));
    }

    /** What all mirrors paint, or null without any. */
    private int[][] mirrored() {
        List<Mirror> all = new ArrayList<>();
        for (PaintLayers.Layer layer : layers.layers())
            if (layer instanceof PaintLayers.Effect e && e.isMirror()) for (Match.Area a : e.areas()) all.add(Mirror.of(e.effect(), a));
        return all.isEmpty() ? null : Mirror.links(all, imageWidth(), pixels.length);
    }

    private void toggleMirror() {
        List<Integer> all = shownEffects().stream().filter(i -> effectAt(i).isMirror()).toList();
        if (all.isEmpty()) addEffect(PaintEffect.of(PaintEffect.Kind.MIRROR));
        else deleteEffect(all.getLast());
    }

    private List<MirrorLine> mirrorLines(Pane pane) {
        List<MirrorLine> out = new ArrayList<>();
        for (int i = 0; i < layers.layers().size(); i++) {
            if (!(layers.layers().get(i) instanceof PaintLayers.Effect e) || !e.isMirror()) continue;
            for (Match.Area a : e.areas()) {
                Mirror mirror = Mirror.of(e.effect(), a);
                if (pane.shape == null) {
                    if (a.y1() / N == face) out.add(new MirrorLine(i, mirror, null));
                    continue;
                }
                for (ShapeModel.Face f : pane.shape.faces)
                    if (touches(f, a) && shows(f, pane.view.hidden) && facing(pane.view, f)) out.add(new MirrorLine(i, mirror, f));
            }
        }
        return out;
    }

    private static boolean touches(ShapeModel.Face f, Match.Area a) { return a.x1() < f.uMax() && a.x2() > f.uMin() && a.y1() < f.vMax() && a.y2() > f.vMin(); }

    private float[] onScreen(Pane pane, ShapeModel.Face side, double x, double y) {
        return side != null ? pane.view.project(side.at((float) x, (float) y)) : new float[]{pane.place.outX(x), pane.place.outY(y - face * N)};
    }

    /** The part of the line that's on its side of the shape, from 0 to 1 along it, or null. */
    private static double[] clip(MirrorLine line) {
        if (line.side == null) return new double[]{0, 1};
        Mirror m = line.mirror;
        double from = 0, to = 1;
        double[][] axes = {{m.x1(), m.x2(), line.side.uMin(), line.side.uMax()}, {m.y1(), m.y2(), line.side.vMin(), line.side.vMax()}};
        for (double[] a : axes) {
            double length = a[1] - a[0];
            if (length == 0) {
                if (a[0] < a[2] || a[0] > a[3]) return null;
                continue;
            }
            double one = (a[2] - a[0]) / length, other = (a[3] - a[0]) / length;
            from = Math.max(from, Math.min(one, other));
            to = Math.min(to, Math.max(one, other));
        }
        return from < to ? new double[]{from, to} : null;
    }

    /** The ends that can be seen in this view. */
    private List<MirrorDot> mirrorDots(Pane pane) {
        List<MirrorDot> out = new ArrayList<>();
        for (MirrorLine line : mirrorLines(pane))
            for (boolean second : new boolean[]{false, true}) {
                Mirror m = line.mirror;
                double x = second ? m.x2() : m.x1(), y = second ? m.y2() : m.y1();
                ShapeModel.Face f = line.side;
                if (f != null && (x < f.uMin() || x > f.uMax() || y < f.vMin() || y > f.vMax())) continue;
                float[] at = onScreen(pane, f, x, y);
                if (pane.place.isInside(at)) out.add(new MirrorDot(line, second, at[0], at[1]));
            }
        return out;
    }

    private MirrorDot mirrorDotUnder(double mx, double my) {
        // the last one is on top
        for (MirrorDot dot : mirrorDots(activePane()).reversed()) if (Math.max(Math.abs(dot.x - mx), Math.abs(dot.y - my)) <= DOT + 1) return dot;
        return null;
    }

    private void pullMirror(double mx, double my) {
        if (effectAt(pulled.line.layer).areas().size() == 1) followFace(mx, my);
        PaintLayers.Effect old = effectAt(pulled.line.layer);
        ShapeModel.Face side = pulled.line.side;
        Match.Area before = old.areas().size() == 1 ? old.areas().getFirst() : pulled.line.mirror.area(), area = pulled.line.mirror.area();
        double[] p = position(side, mx, my);
        if (p == null) return;
        int w = area.x2() - area.x1(), h = area.y2() - area.y1();
        int x = (int) Math.clamp(Math.round((p[0] - area.x1()) * 2), 0, 2 * w), y = (int) Math.clamp(Math.round((p[1] - area.y1()) * 2), 0, 2 * h);
        int own = pulled.second ? 2 : 0, other = 2 - own;
        // the other end stays in the same place, also on a face with another size
        PaintEffect moved = resized(old.effect(), before, area), effect = moved.with(own, x).with(own + 1, y);
        if (x == moved.values().get(other) && y == moved.values().get(other + 1)) return;
        if (area.equals(before) && effect.equals(old.effect())) return;
        changeEffect(pulled.line.layer, old.areas().size() > 1 ? new PaintLayers.Effect(effect, old.areas(), old.face(), old.copies())
                : new PaintLayers.Effect(effect, List.of(area), faces > 1 ? area.y1() / N : 0, 0));
    }

    /** A mirror that's only in one place goes to the face under the mouse, or on a canvas to the one of the tab under it. */
    private void followFace(double mx, double my) {
        ShapeModel.Face side = pulled.line.side;
        Match.Area area = pulled.line.mirror.area();
        if (side == null) {
            if (!tabbed) return;
            for (int i = 0; i < 6; i++) {
                int f = TAB_FACES[i];
                if (f == face || !tabs[i].isMouseOver(mx, my)) continue;
                area = movedTo(area, f);
                goToFace(f);
                break;
            }
        } else {
            ShapeModel.Face under = side(pixelAt(mx, my));
            if (under == null || under == side) return;
            // going a bit over the edge is still for the edge
            float[] at = onPlane(activeView(), under, mx, my);
            if (at == null || !isWellInside(at[0], under.uMin(), under.uMax()) || !isWellInside(at[1], under.vMin(), under.vMax())) return;
            side = under;
            if (faces == 1) area = area(under);
            else if (under.vMin() / N != area.y1() / N) {
                area = movedTo(area, under.vMin() / N);
                if (PersonalOptions.mirrorFollows()) goToFace(under.vMin() / N);
            }
        }
        pulled = new MirrorDot(new MirrorLine(pulled.line.layer, new Mirror(area, 0, 0, 0, 0), side), pulled.second, 0, 0);
    }

    /** Mirrors on only one face go to the main one, if the player wants that. It's not a step of undo, because selecting a face isn't one either. */
    private void followMirrors() {
        if (!tabbed || !PersonalOptions.mirrorFollows()) return;
        takeOver();
        for (int i = 0; i < layers.layers().size(); i++) {
            if (!(layers.layers().get(i) instanceof PaintLayers.Effect e) || !e.isMirror() || e.areas().size() > 1) continue;
            Match.Area from = e.areas().getFirst(), to = movedTo(from, face);
            if (from.y1() / N != face) layers = layers.with(i, new PaintLayers.Effect(resized(e.effect(), from, to), List.of(to), face, 0));
        }
    }

    /** The ends of a mirror on a face with another size. */
    private static PaintEffect resized(PaintEffect mirror, Match.Area from, Match.Area to) {
        int w = to.x2() - to.x1(), h = to.y2() - to.y1(), oldW = from.x2() - from.x1(), oldH = from.y2() - from.y1();
        List<Integer> v = mirror.values();
        return new PaintEffect(mirror.kind(), List.of(v.get(0) * w / oldW, v.get(1) * h / oldH, v.get(2) * w / oldW, v.get(3) * h / oldH));
    }

    /** Selects this face if it isn't yet, and makes it the main one. */
    private void goToFace(int f) {
        if (!linked[f] && linkedCount() > 0) {
            Arrays.fill(linked, false);
            linked[f] = true;
        }
        setFace(f);
        refreshButtons();
    }

    private static boolean isWellInside(double at, int from, int to) {
        double edge = Math.min(2, (to - from) / 4.0);
        return at >= from + edge && at <= to - edge;
    }

    /** If it was on the whole face, it's on the whole other one too. */
    private Match.Area movedTo(Match.Area area, int f) {
        int from = area.y1() / N;
        return area.equals(faceArea(from)) ? faceArea(f) : area.equals(shownPart(from)) ? shownPart(f) : onFace(area, f);
    }

    private void drawMirrors(QuadBatch batch, Pane pane) {
        for (MirrorLine line : mirrorLines(pane)) {
            double[] part = clip(line);
            if (part == null) continue;
            Mirror m = line.mirror;
            float[][] ends = new float[2][];
            for (int i = 0; i < 2; i++) ends[i] = onScreen(pane, line.side, m.x1() + part[i] * (m.x2() - m.x1()), m.y1() + part[i] * (m.y2() - m.y1()));
            batch.line(ends[0], ends[1], 1.5f, 0xFFFF55FF);
        }
        if (floating != null) return;
        MirrorDot under = dragging == 0 ? mirrorDotUnder(lastMouseX, lastMouseY) : null;
        for (MirrorDot dot : mirrorDots(pane)) drawDot(batch, dot.x, dot.y, dot.equals(under));
    }

    // ------------------------------------------------------------------ tools

    /** The first pixel of something this size, so that its middle is as near to the mouse as possible. */
    private static int centred(double mouse, int size) {
        return (int) Math.floor(mouse - size / 2.0 + 0.5);
    }

    private int cursorSize() {
        return tool == Tool.SPRAY ? spraySize : tool.drags() ? brushSize : 1;
    }

    /** Clicking the button only goes through the smaller sizes, the rest are for scrolling. */
    private void nextSize() {
        if (tool == Tool.SPRAY) spraySize = spraySize < MAX_CLICKED ? Math.min(spraySize + 2, MAX_CLICKED) : 2;
        else brushSize = brushSize < MAX_CLICKED ? brushSize + 1 : 1;
    }

    private int imageWidth() { return shape != null ? shape.texW : N; }

    /** The face on the canvas, in the image with all of them. */
    private Match.Area canvasArea() { return faceArea(face); }

    /** Nothing more is painted until the mouse is pressed again. */
    private void endStroke() {
        stroke = null;
        if (dragging == 1) dragging = 8;
    }

    private void setTool(Tool t) {
        if (t != tool) endStroke();
        tool = t;
        floating = null;
        selection = null;
    }

    /** @param at see pixelAt */
    private void applyTool(int[] at, double mx, double my, boolean start, boolean rightClick) {
        ShapeModel.Face f = side(at);
        int x = at[0], y = at[1];
        int here = pixels[y * imageWidth() + x];
        if (rightClick) { pickColor(here); return; } // right click = pick colour
        if (tool == Tool.PICKER && start) {
            pickColor(here);
            tool = Tool.BRUSH;
            dragging = 8; // it's not for painting yet
            refreshButtons();
            return;
        }
        if (tool == Tool.PICKER || tool == Tool.SELECT) return;
        if (!canPaint(y)) {
            if (stroke != null) stroke.lift();
            return;
        }
        if (start) {
            if (tabbed && linkedCount() == 0 && y / N != face && PersonalOptions.mirrorFollows() && layers.layers().stream().anyMatch(l -> l instanceof PaintLayers.Effect e && e.isMirror())) goToFace(y / N);
            pushUndo();
            if (tool != Tool.ERASER) remember(color);
            colors.finishEditing();
            stroke = new Stroke(pixels, imageWidth(), tool == Tool.ERASER ? 0 : brushColor(), tool.variation, mirrored());
        }
        if (stroke == null) return;
        stroke.on(area(f), copiesAt(y));
        double[] exact = position(f, mx, my);
        if (exact == null) return;
        switch (tool) {
            case BRUSH, ERASER -> stroke.square(at[3], at[4], brushSize);
            case SOFT -> stroke.soft(exact[0], exact[1], brushSize, cover);
            // holding it still sprays on, but slower than clicking
            case SPRAY -> stroke.spray(exact[0], exact[1], spraySize, start ? amount : amount * 0.15f);
            case FILL -> { if (start) stroke.fill(x, y, spread); }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ select, copy and paste

    /** What's under the mouse, or null: {x, y} of the pixel in the whole painting, the index of the side on 3D shapes or -1, and the first x and y of the brush. */
    private int[] pixelAt(double mx, double my) {
        if (current() == null) return canvasCell(mx, my);
        return pickShape(current(), activeView(), mx, my);
    }

    private void startSelection(int[] at) {
        settle();
        selectX = at[0];
        selectY = at[1];
        selection = new Selection(at[0], at[1], at[0] + 1, at[1] + 1, side(at));
    }

    private void dragSelection(double mx, double my) {
        int x, y;
        if (current() == null) {
            x = Math.clamp((int) Math.floor(toCanvasX(mx)), 0, N - 1);
            y = Math.clamp((int) Math.floor(toCanvasY(my)), 0, N - 1) + face * N;
        } else {
            int[] at = pixelAt(mx, my);
            if (at == null || side(at) != selection.side) return;
            x = at[0];
            y = at[1];
        }
        selection = new Selection(Math.min(x, selectX), Math.min(y, selectY), Math.max(x, selectX) + 1, Math.max(y, selectY) + 1, selection.side);
    }

    /** Copies the selection. Without one it's the whole canvas, or the side of the shape under the mouse. */
    private void copy() {
        Selection s = selection;
        if (s == null && !isSheet()) {
            int[] at = pixelAt(lastMouseX, lastMouseY);
            int f = at == null ? face : at[1] / N;
            s = new Selection(0, f * N, N, (f + 1) * N, null);
        }
        if (s == null) {
            int[] at = pixelAt(lastMouseX, lastMouseY);
            if (at == null) return;
            ShapeModel.Face f = shape.faces.get(at[2]);
            s = new Selection(f.uMin(), f.vMin(), f.uMax(), f.vMax(), f);
        }
        int w = s.x2 - s.x1, h = s.y2 - s.y1, row = imageWidth();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) System.arraycopy(pixels, (s.y1 + y) * row + s.x1, px, y * w, w);
        copy(new Picture(w, h, px));
    }

    private static void copy(Picture picture) {
        clipboard = copied = picture;
        shared = SystemClipboard.write(picture);
    }

    /** What was copied last, in the game or in any other program. Without a picture there, it's still the last one from before. */
    private void startPasting() {
        Picture found = shared ? SystemClipboard.read() : null;
        if (found != null) clipboard = found.looksLike(copied) ? copied : found;
        if (clipboard == null) return;
        ShapeModel.Face side = null;
        double[] middle = null;
        int[] at = pixelAt(lastMouseX, lastMouseY);
        if (at != null && canPaint(at[1])) {
            side = side(at);
            middle = position(side, lastMouseX, lastMouseY);
        } else if (current() != null) {
            side = bestSide();
            if (side == null) return;
        }
        pushUndo();
        Match.Area area = area(side);
        if (middle == null) middle = new double[]{(area.x1() + area.x2()) / 2.0, (area.y1() + area.y2()) / 2.0};
        floating = new FloatingPicture(clipboard, pixels, side, area, middle[0], middle[1], clipboard != copied);
        drawFloating();
    }

    private void drawFloating() {
        floating.draw(pixels, imageWidth(), liquid, copiesAt(floating.side() == null ? face * N : floating.side().vMin()));
    }

    private Match.Area area(ShapeModel.Face side) {
        return side == null ? canvasArea() : new Match.Area(side.uMin(), side.vMin(), side.uMax(), side.vMax());
    }

    /** Where the mouse is in the painting, also next to the canvas or the side. */
    private double[] position(ShapeModel.Face side, double mx, double my) {
        if (side == null) return new double[]{toCanvasX(mx), toCanvasY(my) + face * N};
        float[] uv = onPlane(activeView(), side, mx, my);
        return uv == null ? null : new double[]{uv[0], uv[1]};
    }

    /** The other way round, but never outside of the canvas or the side. */
    private float[] onScreen(ShapeModel.Face side, float x, float y) {
        if (side != null) return activeView().project(side.at(x, y));
        return new float[]{activePlace().outX(Math.clamp(x, 0, N)), activePlace().outY(Math.clamp(y - face * N, 0, N))};
    }

    /** Where the mouse is on the flat canvas, in pixels of the painting. */
    private double toCanvasX(double mx) { return activePlace().inX(mx); }

    private double toCanvasY(double my) { return activePlace().inY(my); }

    /** The canvas or the 3D shape, which are in the same place. */
    private boolean inMain(double mx, double my) {
        return mx >= canvasX && mx < canvasX + cell * N && my >= canvasY && my < canvasY + cell * N;
    }

    private boolean inSecondView(double mx, double my) { return showsSecond() && secondPlace().contains(mx, my); }

    /** From now on, tools and keys are for the view under the mouse. Next to all of them it's still the last one. */
    private void follow(double mx, double my) {
        if (inSecondView(mx, my)) inSecond = true;
        else if (inMain(mx, my) || showsPreview() && inPreview(mx, my) || inOriginal(mx, my)) inSecond = false;
    }

    /** The side of the shape that looks the biggest. */
    private ShapeModel.Face bestSide() {
        View view = activeView();
        ShapeModel.Face best = null;
        double biggest = 0;
        for (ShapeModel.Face f : current().faces) {
            if (!shows(f, view.hidden) || !facing(view, f) || !canPaint(f.vMin())) continue;
            float[] a = view.project(f.p[0]), b = view.project(f.p[1]), c = view.project(f.p[2]);
            double size = Math.abs((a[0] - b[0]) * (c[1] - b[1]) - (a[1] - b[1]) * (c[0] - b[0]));
            if (size <= biggest) continue;
            biggest = size;
            best = f;
        }
        return best;
    }

    private float[] dotAt(FloatingPicture.Dot dot) {
        return onScreen(floating.side(), floating.left() + floating.w() * (dot.x() + 1) / 2f, floating.top() + floating.h() * (dot.y() + 1) / 2f);
    }

    /** The dots around the pasted picture that there's room for. */
    private List<FloatingPicture.Dot> dots() {
        FloatingPicture.Dot[] all = FloatingPicture.DOTS;
        if (!isFloatingSeen()) return List.of();
        float[] a = dotAt(all[4]), b = dotAt(all[5]), c = dotAt(all[6]);
        double w = Math.hypot(b[0] - a[0], b[1] - a[1]), h = Math.hypot(c[0] - a[0], c[1] - a[1]);
        boolean small = Math.min(w, h) < 14;
        return Arrays.stream(all).filter(d -> small ? d == all[7] : d.x() != 0 && d.y() != 0 || (d.x() == 0 ? w : h) >= 24).filter(d -> {
            // parts of an enlarged view can be outside
            return activePlace().isInside(dotAt(d));
        }).toList();
    }

    /** Can the side with the pasted picture be seen in the view that's used? */
    private boolean isFloatingSeen() {
        ShapeModel.Face side = floating.side();
        if (side == null || current() == null) return side == null && current() == null;
        View view = activeView();
        return shows(side, view.hidden) && facing(view, side);
    }

    private static final int DOT = 3;

    private void drawDots(QuadBatch batch) {
        FloatingPicture.Dot[] all = FloatingPicture.DOTS;
        if (isFloatingSeen()) {
            float[][] corners = {dotAt(all[4]), dotAt(all[5]), dotAt(all[7]), dotAt(all[6])};
            for (int i = 0; i < 4; i++) batch.line(corners[i], corners[(i + 1) % 4], 1.5f, 0xFFFFFF00);
        }
        FloatingPicture.Dot under = dragging == 0 ? dotUnder(lastMouseX, lastMouseY) : null;
        for (FloatingPicture.Dot dot : dots()) {
            float[] at = dotAt(dot);
            drawDot(batch, at[0], at[1], dot.equals(under));
        }
    }

    private static void drawDot(QuadBatch batch, float atX, float atY, boolean hover) {
        int x = Math.round(atX), y = Math.round(atY);
        batch.fill(x - DOT, y - DOT, x + DOT, y + DOT, 0xFF000000);
        batch.fill(x - DOT + 1, y - DOT + 1, x + DOT - 1, y + DOT - 1, hover ? 0xFFFFFF00 : 0xFFFFFFFF);
    }

    private FloatingPicture.Dot dotUnder(double mx, double my) {
        FloatingPicture.Dot best = null;
        double nearest = DOT + 2;
        for (FloatingPicture.Dot dot : dots()) {
            float[] at = dotAt(dot);
            double distance = Math.max(Math.abs(at[0] - mx), Math.abs(at[1] - my));
            if (distance > nearest) continue;
            nearest = distance;
            best = dot;
        }
        return best;
    }

    /** @return whether the click was for the pasted picture */
    private boolean clickFloating(double mx, double my, boolean left, boolean doubleClick) {
        int[] at = pixelAt(mx, my);
        FloatingPicture.Dot dot = left ? dotUnder(mx, my) : null;
        if (at == null && dot == null) return false;
        boolean inside = at != null && side(at) == floating.side() && floating.contains(at[0], at[1]);
        dragging = 8;
        if (!left) undo();
        else if (dot == null && (!inside || doubleClick)) settle();
        else {
            double[] p = position(floating.side(), mx, my);
            if (p == null) return true;
            floating.grab(dot, p[0], p[1]);
            resizing = dot != null;
            dragging = 9;
        }
        return true;
    }

    private void dragFloating(double mx, double my) {
        int[] at = resizing || floating.side() == null ? null : pixelAt(mx, my);
        ShapeModel.Face side = at == null || !canPaint(at[1]) ? floating.side() : side(at);
        double[] p = position(side, mx, my);
        if (p == null) return;
        if (side != floating.side()) {
            // over to another side of the shape
            floating.place(side, area(side), p[0], p[1]);
            floating.grab(null, p[0], p[1]);
        } else floating.drag(p[0], p[1], Input.isShiftHeld());
        drawFloating();
    }

    private void done() {
        if (!isGoodEnough()) return;
        submitted = true;
        takeOver();
        byte[] kept = layers.write();
        if (custom == 0 && kept.length > 0 && ClientPlayNetworking.canSend(Payloads.SubmitEffects.ID)) ClientPlayNetworking.send(new Payloads.SubmitEffects(key, kept));
        if (custom > 0) CustomLooks.set(custom, pixels, kept);
        else if (mob != null) {
            // the body comes last, because it's what finishes the painting
            for (MobShape.Part part : mob.parts().reversed()) {
                int[] px = mob.cut(pixels, part);
                ClientPlayNetworking.send(part.key().equals(key) ? new Payloads.SubmitPaint(key, part.width(), px) : new Payloads.SubmitLayer(part.key(), part.width(), px));
            }
        } else ClientPlayNetworking.send(new Payloads.SubmitPaint(key, isSheet() ? shape.texW : 0, isSolid() ? PaintKeys.fromImage(key, pixels) : pixels.clone()));
        onClose();
    }

    private void pass() {
        submitted = true;
        ClientPlayNetworking.send(new Payloads.PassPaint(key));
        onClose();
    }

    @Override
    public void onClose() {
        if (custom > 0) ClientCompat.open(parent);
        else super.onClose();
    }

    @Override
    public void removed() {
        colors.finishEditing();
        if (!submitted && custom == 0) {
            submitted = true;
            if (ClientPlayNetworking.canSend(Payloads.CancelPaint.ID)) ClientPlayNetworking.send(new Payloads.CancelPaint(key, false));
        }
        super.removed();
    }

    // ------------------------------------------------------------------ 3D preview maths

    /** A point on a face, u/v in 0..1 the same way Minecraft lays textures on a full cube. */
    static float[] facePoint(int f, float u, float v) {
        return switch (f) {
            case 0 -> new float[]{-.5f + u, -.5f, .5f - v};   // bottom
            case 1 -> new float[]{-.5f + u, .5f, -.5f + v};   // top
            case 2 -> new float[]{.5f - u, .5f - v, -.5f};    // north
            case 3 -> new float[]{-.5f + u, .5f - v, .5f};    // south
            case 4 -> new float[]{-.5f, .5f - v, -.5f + u};   // west
            default -> new float[]{.5f, .5f - v, .5f - u};    // east
        };
    }

    /** 3D -> screen, for the preview or the original at this height. Returns {x, y, depth (bigger = nearer)}. */
    private float[] project(float[] p, int top) {
        double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
        double cy = Math.cos(ry), sy = Math.sin(ry), cp = Math.cos(rp), sp = Math.sin(rp);
        double x1 = p[0] * cy + p[2] * sy, z1 = -p[0] * sy + p[2] * cy;
        double y2 = p[1] * cp - z1 * sp, z2 = p[1] * sp + z1 * cp;
        float scale = prevSize * 0.55f;
        Zoom zoom = zoomOf(top);
        return new float[]{zoom.outX(prevX + prevSize / 2f + x1 * scale, prevX, prevSize), zoom.outY(top + prevSize / 2f - y2 * scale, top, prevSize), (float) z2};
    }

    /** Of the preview or the original, which have the same shape and are only at another height. */
    private Zoom zoomOf(int top) { return top == originalY ? originalZoom : previewZoom; }

    private boolean faceVisible(int f) {
        float[] n = NORMALS[f];
        double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
        double z1 = -n[0] * Math.sin(ry) + n[2] * Math.cos(ry);
        return n[1] * Math.sin(rp) + z1 * Math.cos(rp) > 0.01;
    }

    private float[][] faceCorners(int f, int top) {
        return new float[][]{project(facePoint(f, 0, 0), top), project(facePoint(f, 1, 0), top),
                project(facePoint(f, 1, 1), top), project(facePoint(f, 0, 1), top)};
    }

    /** Which visible face of the preview is under the mouse, or -1. */
    private int faceAt(double mx, double my) {
        if (!tabbed) return -1;
        if (block.model != null) {
            int[] hit = pickShape(block.model, previewView(prevY), mx, my);
            return hit == null ? -1 : hit[1] / N * 3 + hit[0] / N;
        }
        for (int f = 0; f < 6; f++) {
            if (!faceVisible(f)) continue;
            float[][] c = faceCorners(f, prevY);
            int sign = 0;
            boolean inside = true;
            for (int i = 0; i < 4; i++) {
                float[] a = c[i], b = c[(i + 1) % 4];
                double cross = (b[0] - a[0]) * (my - a[1]) - (b[1] - a[1]) * (mx - a[0]);
                int s = cross > 0 ? 1 : -1;
                if (sign == 0) sign = s;
                else if (s != sign) { inside = false; break; }
            }
            if (inside) return f;
        }
        return -1;
    }

    private boolean inPreview(double mx, double my) {
        return mx >= prevX && mx < prevX + prevSize && my >= prevY && my < prevY + prevSize;
    }

    private boolean inOriginal(double mx, double my) {
        return showsOriginal() && mx >= prevX && mx < prevX + prevSize && my >= originalY && my < originalY + prevSize;
    }

    // ------------------------------------------------------------------ 3D shape painting

    private void selectPiece(int pc) {
        settle();
        piece = pc;
        selection = null; // it may be on a piece that's hidden now
        refreshButtons();
    }

    /** In one of the views. */
    private boolean shows(ShapeModel.Face f, boolean[] hidden) {
        return piece < 0 ? hidden.length == 0 || !hidden[f.piece] : f.piece == piece;
    }

    /** In any of them. */
    private boolean shows(ShapeModel.Face f) {
        return shows(f, hidden) || showsSecond() && shows(f, hidden2);
    }

    private boolean isAnythingHidden() {
        for (int i = 0; i < hidden.length; i++) if (hidden[i] && (!showsSecond() || hidden2[i])) return true;
        return false;
    }

    /** Centre and radius of what's shown, so it fills the view whichever way it's turned. */
    private float[] shapeBounds(ShapeModel shape, boolean[] hidden) {
        float[] lo = {1e9f, 1e9f, 1e9f}, hi = {-1e9f, -1e9f, -1e9f};
        for (ShapeModel.Face f : shape.faces) {
            if (!shows(f, hidden)) continue;
            for (float[] c : f.p) for (int i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], c[i]); hi[i] = Math.max(hi[i], c[i]); }
        }
        float[] mid = {(lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2};
        float r = 0;
        for (ShapeModel.Face f : shape.faces) {
            if (!shows(f, hidden)) continue;
            for (float[] c : f.p) {
                float dx = c[0] - mid[0], dy = c[1] - mid[1], dz = c[2] - mid[2];
                r = Math.max(r, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        return new float[]{mid[0], mid[1], mid[2], Math.max(r, 1)};
    }

    /** A view of the shape: where it's drawn on screen and which way it's turned. */
    private record View(int x, int y, int size, float yaw, float pitch, float[] bounds, Zoom zoom, boolean[] hidden) {
        float[] project(float[] p) {
            double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
            double px = p[0] - bounds[0], py = p[1] - bounds[1], pz = p[2] - bounds[2];
            double x1 = px * Math.cos(ry) + pz * Math.sin(ry), z1 = -px * Math.sin(ry) + pz * Math.cos(ry);
            double y2 = py * Math.cos(rp) - z1 * Math.sin(rp), z2 = py * Math.sin(rp) + z1 * Math.cos(rp);
            float scale = size * 0.47f / bounds[3];
            return new float[]{zoom.outX(x + size / 2f + x1 * scale, x, size), zoom.outY(y + size / 2f - y2 * scale, y, size), (float) z2};
        }

        float depth(float[] p) { return project(p)[2]; }

        boolean contains(double mx, double my) { return mx >= x && mx < x + size && my >= y && my < y + size; }
    }

    /** The one that the mouse is in, or was in before. */
    private View activeView() { return usesSecond() ? secondView() : firstView(); }

    private View firstView() {
        return new View(viewX, viewY, viewSize, sYaw, sPitch, shapeBounds(shape, hidden), zoom, hidden);
    }

    private View secondView() {
        return new View(viewX, secondY, viewSize, sYaw2, sPitch2, shapeBounds(shape2, hidden2), zoom2, hidden2);
    }

    private void turn(float yaw, float pitch) {
        // a canvas can't be turned, so then it's always the other one
        if (showsSecond() && shape2 != null && (inSecond || shape == null)) {
            sYaw2 += yaw;
            sPitch2 = Math.clamp(sPitch2 + pitch, -89f, 89f);
        } else {
            sYaw += yaw;
            sPitch = Math.clamp(sPitch + pitch, -89f, 89f);
        }
    }

    private View otherSideView() {
        return new View(prevX, prevY, prevSize, sYaw + 180, sPitch, shapeBounds(shape, hidden), previewZoom, hidden);
    }

    private View originalView() {
        return new View(prevX, originalY, prevSize, sYaw, sPitch, shapeBounds(shape, hidden), originalZoom, hidden);
    }

    /** The normal look, laid out like what's painted right now. */
    private int[] shownOriginal() { return in3d() ? reference : original; }

    /** The small preview of blocks that aren't a cube. */
    private View previewView(int top) {
        return new View(prevX, top, prevSize, yaw, pitch, shapeBounds(block.model, hidden), zoomOf(top), hidden);
    }

    private static float[] centre(float[][] pts) {
        float[] c = new float[3];
        for (float[] p : pts) for (int i = 0; i < 3; i++) c[i] += p[i] / pts.length;
        return c;
    }

    /** Sides turned towards you: the side's middle is nearer than the middle of its box. */
    private static boolean facing(View v, ShapeModel.Face f) {
        if (f.out != null) {
            float[] o = v.bounds;
            return v.depth(new float[]{o[0] + f.out[0], o[1] + f.out[1], o[2] + f.out[2]}) > 0.001f;
        }
        float[] c = centre(f.p), opp = new float[3];
        float[] n = cross(sub(f.p[0], f.p[1]), sub(f.p[2], f.p[1]));
        // step a little inwards along the side's normal (either sign) and compare
        float len = (float) Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
        if (len < 1e-6f) return false;
        for (int i = 0; i < 3; i++) opp[i] = c[i] + n[i] / len * 0.01f;
        float dz = v.depth(opp) - v.depth(c);
        return insideNormal(f, n) ? dz < 0 : dz > 0;
    }

    /** Is the side's normal (p0-p1)x(p2-p1) pointing into its box? */
    private static boolean insideNormal(ShapeModel.Face f, float[] n) {
        float[] c = centre(f.p), b = f.boxCentre;
        float d = 0;
        for (int i = 0; i < 3; i++) d += (b[i] - c[i]) * n[i];
        return d > 0;
    }

    private static float[] sub(float[] a, float[] b) { return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    /** Where the mouse is on a side of the shape: {u, v, depth}, or null if it isn't on it. */
    private static float[] onSide(View view, ShapeModel.Face f, double mx, double my) {
        float[] at = onPlane(view, f, mx, my);
        float u1 = Math.min(f.u1, f.u2), u2 = Math.max(f.u1, f.u2), v1 = Math.min(f.v1, f.v2), v2 = Math.max(f.v1, f.v2);
        return at == null || at[0] < u1 || at[0] > u2 || at[1] < v1 || at[1] > v2 ? null : at;
    }

    /** The same, but it can also be next to it. */
    private static float[] onPlane(View view, ShapeModel.Face f, double mx, double my) {
        float[] s0 = view.project(f.p[0]), s1 = view.project(f.p[1]), s2 = view.project(f.p[2]);
        double e1x = s0[0] - s1[0], e1y = s0[1] - s1[1], e2x = s2[0] - s1[0], e2y = s2[1] - s1[1];
        double det = e1x * e2y - e1y * e2x;
        if (Math.abs(det) < 1e-6) return null;
        double dx = mx - s1[0], dy = my - s1[1];
        double a = (dx * e2y - dy * e2x) / det, b = (e1x * dy - e1y * dx) / det;
        return new float[]{(float) (f.u1 + a * (f.u2 - f.u1)), (float) (f.v1 + b * (f.v2 - f.v1)), (float) (s1[2] + a * (s0[2] - s1[2]) + b * (s2[2] - s1[2]))};
    }

    /** The texture pixel under the mouse on the shape: {u, v, face index, first u and v of the brush}, or null. */
    private int[] pickShape(ShapeModel shape, View view, double mx, double my) {
        if (!view.contains(mx, my)) return null;
        int[] best = null;
        float bestDepth = -1e9f;
        for (int i = 0; i < shape.faces.size(); i++) {
            ShapeModel.Face f = shape.faces.get(i);
            if (!shows(f, view.hidden) || !facing(view, f)) continue;
            float[] at = onSide(view, f, mx, my);
            if (at == null || at[2] <= bestDepth) continue;
            int u = Math.clamp((int) Math.floor(at[0]), f.uMin(), f.uMax() - 1);
            int v = Math.clamp((int) Math.floor(at[1]), f.vMin(), f.vMax() - 1);
            bestDepth = at[2];
            best = new int[]{u, v, i, centred(at[0], cursorSize()), centred(at[1], cursorSize())};
        }
        return best;
    }

    /** The pixel under the mouse in the view of the original, or 0. Like in the view, what's behind clear pixels counts too. */
    private int originalAt(double mx, double my) {
        if (shape != null) return seenPixel(shape, originalView(), mx, my);
        if (faces > 1 && block.model != null) return seenPixel(block.model, previewView(originalY), mx, my);
        if (faces > 1) {
            for (int f = 0; f < 6; f++) {
                if (!faceVisible(f)) continue;
                float[][] c = faceCorners(f, originalY);
                double ux = c[1][0] - c[0][0], uy = c[1][1] - c[0][1], vx = c[3][0] - c[0][0], vy = c[3][1] - c[0][1], dx = mx - c[0][0], dy = my - c[0][1];
                double det = ux * vy - uy * vx, u = (dx * vy - dy * vx) / det, v = (ux * dy - uy * dx) / det;
                if (u >= 0 && u < 1 && v >= 0 && v < 1) return original[f * P + (int) (v * N) * N + (int) (u * N)];
            }
            return 0;
        }
        int pv = prevSize / 3 / N;
        int x = (int) (originalZoom.inX(mx, prevX, prevSize) - prevX) / pv, y = (int) (originalZoom.inY(my, originalY, prevSize) - originalY) / pv;
        return original[y % N * N + x % N];
    }

    /** The nearest pixel of the original that isn't clear. */
    private int seenPixel(ShapeModel shape, View view, double mx, double my) {
        int best = 0;
        float bestDepth = -1e9f;
        for (ShapeModel.Face f : shape.faces) {
            if (!shows(f, view.hidden)) continue;
            float[] at = onSide(view, f, mx, my);
            if (at == null || at[2] <= bestDepth) continue;
            int u = Math.clamp((int) Math.floor(at[0]), f.uMin(), f.uMax() - 1), v = Math.clamp((int) Math.floor(at[1]), f.vMin(), f.vMax() - 1);
            int p = shownOriginal()[v * shape.texW + u];
            if (p >>> 24 == 0) continue;
            bestDepth = at[2];
            best = p;
        }
        return best;
    }

    /** A pixel or an edge of the shape, so that all of them can be drawn from back to front. */
    private record Piece(float depth, float[] a, float[] b, float[] c, float[] d, int color) {}

    private void drawShape(QuadBatch batch, ShapeModel shape, int[] pixels, View view, boolean hover, int mouseX, int mouseY) {
        // nothing marks the edges and the clear pixels of the original
        boolean marks = pixels != original && pixels != reference, six = tabbed && shape == cube;
        List<Piece> order = new ArrayList<>();
        int w = shape.texW;
        for (ShapeModel.Face f : shape.faces) {
            if (!shows(f, view.hidden)) continue;
            boolean front = facing(view, f);
            int edge = six && linked[f.vMin() / N] ? f.vMin() / N == face ? BLUE : GREEN : 0x50FFFFFF;
            int u0 = f.uMin(), v0 = f.vMin(), cols = f.uMax() - u0, rows = f.vMax() - v0;
            float[][] grid = new float[(cols + 1) * (rows + 1)][];
            for (int y = 0; y <= rows; y++)
                for (int x = 0; x <= cols; x++) grid[y * (cols + 1) + x] = view.project(f.at(u0 + x, v0 + y));
            for (int y = 0; y < rows; y++)
                for (int x = 0; x < cols; x++) {
                    int i = (v0 + y) * w + u0 + x;
                    int p = pixels[i], col;
                    float[] a = grid[y * (cols + 1) + x], b = grid[y * (cols + 1) + x + 1];
                    float[] c = grid[(y + 1) * (cols + 1) + x + 1], d = grid[(y + 1) * (cols + 1) + x];
                    float depth = (a[2] + b[2] + c[2] + d[2]) / 4;
                    if (front && marks) {
                        // the edges of the side, just in front of its pixels
                        if (y == 0) order.add(new Piece(depth + 0.01f, a, b, null, null, edge));
                        if (y == rows - 1) order.add(new Piece(depth + 0.01f, d, c, null, null, edge));
                        if (x == 0) order.add(new Piece(depth + 0.01f, a, d, null, null, edge));
                        if (x == cols - 1) order.add(new Piece(depth + 0.01f, b, c, null, null, edge));
                    }
                    if ((p >>> 24) != 0) col = shade(p | 0xFF000000, f.shade);
                    else if (!marks) continue;
                    else if (trace && hasReference(shape) && (reference[i] >>> 24) != 0) col = traced(shade(reference[i], f.shade));
                    else if (front) col = 0x1CFFFFFF;
                    else continue;
                    order.add(new Piece(depth, a, b, c, d, col));
                }
        }
        order.sort((a, b) -> Float.compare(a.depth, b.depth));
        for (Piece p : order) {
            if (p.c == null) batch.line(p.a, p.b, 1f, p.color);
            else batch.quad(p.a, p.b, p.c, p.d, p.color);
        }
        if (hover && dragging == 0 && floating == null) {
            int[] hit = pickShape(shape, view, mouseX, mouseY);
            if (hit != null && (canPaint(hit[1]) || !needsSelected())) {
                ShapeModel.Face f = shape.faces.get(hit[2]);
                outline(batch, view, f, hit[3], hit[4], hit[3] + cursorSize(), hit[4] + cursorSize(), 0xFFFFFF00);
            }
        }
        if (!hover || floating != null || selection == null) return;
        Match.Area area = new Match.Area(selection.x1, selection.y1, selection.x2, selection.y2);
        for (ShapeModel.Face f : shape.faces)
            if ((selection.side == null ? touches(f, area) : f == selection.side) && shows(f, view.hidden) && facing(view, f))
                outline(batch, view, f, selection.x1, selection.y1, selection.x2, selection.y2, 0xFF55DDFF);
    }

    /** Is the tool one that only works on the selected faces? */
    private boolean needsSelected() { return tool != Tool.SELECT && tool != Tool.PICKER; }

    /** Outlines pixels on a side of the shape. */
    private static void outline(QuadBatch batch, View view, ShapeModel.Face f, int u1, int v1, int u2, int v2, int color) {
        u1 = Math.max(u1, f.uMin());
        v1 = Math.max(v1, f.vMin());
        u2 = Math.min(u2, f.uMax());
        v2 = Math.min(v2, f.vMax());
        float[][] c = {view.project(f.at(u1, v1)), view.project(f.at(u2, v1)), view.project(f.at(u2, v2)), view.project(f.at(u1, v2))};
        for (int i = 0; i < 4; i++) batch.line(c[i], c[(i + 1) % 4], 1.5f, color);
    }

    /** The preview of a canvas has another layout than its reference. */
    private boolean hasReference(ShapeModel shape) {
        return reference != null && (shape == this.shape || shape == shape2);
    }

    // ------------------------------------------------------------------ input

    /** See pixelAt. */
    private int[] canvasCell(double mx, double my) {
        if (current() != null || !activePlace().contains(mx, my)) return null;
        double cx = toCanvasX(mx), cy = toCanvasY(my);
        int x = (int) Math.floor(cx), y = (int) Math.floor(cy);
        return x >= 0 && y >= 0 && x < N && y < N ? new int[]{x, y + face * N, -1, centred(cx, cursorSize()), centred(cy, cursorSize()) + face * N} : null;
    }

    private void handlePicker(double mx, double my) {
        if (dragging == 2) {
            sat = (float) Math.clamp((mx - pickX) / pickSize, 0, 1);
            val = 1f - (float) Math.clamp((my - pickY) / pickSize, 0, 1);
            setColorFromHsv();
        } else if (dragging == 3) {
            hue = (float) Math.clamp((mx - pickX) / pickSize, 0, 0.999);
            setColorFromHsv();
        } else if (dragging == 5) {
            opacity = (float) Math.clamp((mx - pickX) / (pickSize - 1), 0.05, 1);
        }
    }

    /** One of the views, and where it is. */
    private record ZoomedView(Zoom zoom, int x, int y, int size) {
        /** Where the mouse is on a canvas in this place, in pixels of the face. */
        double inX(double mx) { return (zoom.inX(mx, x, size) - x) * N / size; }

        double inY(double my) { return (zoom.inY(my, y, size) - y) * N / size; }

        /** The other way round. */
        float outX(double px) { return zoom.outX(x + px * size / N, x, size); }

        float outY(double py) { return zoom.outY(y + py * size / N, y, size); }

        boolean contains(double mx, double my) { return mx >= x && mx < x + size && my >= y && my < y + size; }

        /** Parts of an enlarged view can be outside. */
        boolean isInside(float[] at) { return at[0] >= x - 1 && at[0] <= x + size + 1 && at[1] >= y - 1 && at[1] <= y + size + 1; }
    }

    private ZoomedView mainPlace() { return new ZoomedView(zoom, canvasX, canvasY, cell * N); }

    private ZoomedView secondPlace() { return new ZoomedView(zoom2, viewX, secondY, viewSize); }

    private ZoomedView activePlace() { return usesSecond() ? secondPlace() : mainPlace(); }

    /** The one under the mouse, or null. */
    private ZoomedView zoomedView(double mx, double my) {
        if (inMain(mx, my)) return mainPlace();
        if (inSecondView(mx, my)) return secondPlace();
        if (showsPreview() && inPreview(mx, my)) return new ZoomedView(previewZoom, prevX, prevY, prevSize);
        return inOriginal(mx, my) ? new ZoomedView(originalZoom, prevX, originalY, prevSize) : null;
    }

    /** Scrolling over a pasted picture resizes it, also with Ctrl. */
    private boolean isOverFloating(double mx, double my) {
        int[] at = floating == null ? null : pixelAt(mx, my);
        return at != null && side(at) == floating.side() && floating.contains(at[0], at[1]);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (tutorial != null && tutorial.mouseClicked(event, doubleClick)) return true;
        if (colors.clickMenu(event.x(), event.y())) return true;
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x(), my = event.y();
        follow(mx, my);
        boolean middleClick = event.button() == InputConstants.MOUSE_BUTTON_MIDDLE;
        if (middleClick) {
            moving = zoomedView(mx, my);
            if (moving != null && moving.zoom.isOn()) {
                movingX = moving.zoom.inX(mx, moving.x, moving.size);
                movingY = moving.zoom.inY(my, moving.y, moving.size);
                pressX = mx;
                pressY = my;
                previewMoved = false;
                dragging = 10; // without moving = pick colour
                return true;
            }
        }
        setFocused(null); // or the shortcuts still go to a text field
        if (history.mouseClicked(mx, my, Input.isLeft(event)) || colors.mouseClicked(mx, my, event.button())) return true;
        if (floating != null && !middleClick && clickFloating(mx, my, Input.isLeft(event), doubleClick)) return true;
        int[] at = Input.isLeft(event) ? pixelAt(mx, my) : null;
        if (at != null && at[2] >= 0 && tabbed && Input.isShiftHeld()) {
            dragging = 8;
            selectFace(at[1] / N);
            return true;
        }
        if (Input.isLeft(event) && floating == null) {
            takeOver(); // or the numbers of the layers can change later
            pulled = mirrorDotUnder(mx, my);
            if (pulled != null) {
                dragging = 11;
                return true;
            }
        }
        if (tool != Tool.SELECT) at = null;
        if (at != null) {
            dragging = 7;
            startSelection(at);
            return true;
        }
        if (current() != null && activeView().contains(mx, my)) {
            int[] hit = pixelAt(mx, my);
            pressX = mx;
            pressY = my;
            previewMoved = false;
            if (Input.isLeft(event)) {
                startPainting();
                if (hit != null && dragging == 1) applyTool(hit, mx, my, true, false);
            } else {
                dragging = 6; // spin (right-click or middle-click without moving = pick colour)
            }
            return true;
        }
        int[] c = canvasCell(mx, my);
        if (c != null) {
            dragging = 1;
            applyTool(c, mx, my, true, !Input.isLeft(event));
            return true;
        }
        if (shape == null && faces == 1 && !Input.isLeft(event) && inOriginal(mx, my)) {
            pickColor(originalAt(mx, my));
            return true;
        }
        if (shape != null && (inOriginal(mx, my) || showsPreview() && inPreview(mx, my))) {
            dragging = 6;
            pressX = mx;
            pressY = my;
            previewMoved = false;
            return true;
        }
        if (shape == null && faces > 1 && (inPreview(mx, my) || inOriginal(mx, my))) {
            dragging = 4;
            pressX = mx;
            pressY = my;
            previewMoved = false;
            return true;
        }
        if (mx >= pickX && mx < pickX + pickSize && my >= pickY && my < pickY + pickSize) {
            dragging = 2; handlePicker(mx, my); return true;
        }
        if (mx >= pickX && mx < pickX + pickSize && my >= hueY && my < hueY + 8) {
            dragging = 3; handlePicker(mx, my); return true;
        }
        if (liquid && mx >= pickX && mx < pickX + pickSize && my >= alphaY && my < alphaY + 8) {
            dragging = 5; handlePicker(mx, my); return true;
        }
        int sw = 12;
        for (int i = 0; i < PALETTE.length && showsPalette(); i++) {
            int x = pickX + (i % 6) * (sw + 1), y = palY + (i / 6) * (sw + 1);
            if (mx >= x && mx < x + sw && my >= y && my < y + sw) { setColor(PALETTE[i]); return true; }
        }
        int ry = recentY;
        for (int i = 0; i < RECENT.size() && showsRecent(); i++) {
            int x = pickX + (i % 6) * (sw + 1), y = ry + (i / 6) * (sw + 1);
            if (mx >= x && mx < x + sw && my >= y && my < y + sw) { setColor(RECENT.get(i)); return true; }
        }
        if (!Input.isLeft(event)) return false;
        startPainting();
        return true;
    }

    /** This can be next to what's painted. Then it starts when the mouse gets there. With a pasted picture, a click next to it only finishes that. */
    private void startPainting() {
        dragging = floating == null ? 1 : 8;
        floating = null;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double mx = event.x(), my = event.y();
        if (history.mouseDragged(my) || colors.mouseDragged(mx, my)) return true;
        if (dragging == 10 && Math.abs(mx - pressX) + Math.abs(my - pressY) > 3) previewMoved = true;
        if (dragging == 10 && previewMoved) moving.zoom.drag(movingX, movingY, mx, my, moving.x, moving.y, moving.size);
        if (dragging == 7) dragSelection(mx, my);
        if (dragging == 9 && floating != null) dragFloating(mx, my);
        if (dragging == 11) pullMirror(mx, my);
        if (dragging >= 7) return true;
        if (dragging == 1) {
            follow(mx, my);
            int[] at = pixelAt(mx, my);
            if (at == null && stroke != null) stroke.lift();
            // the spray goes on by itself once it has started
            if (at != null && Input.isLeft(event) && (tool.drags() || tool == Tool.SPRAY && stroke == null)) applyTool(at, mx, my, stroke == null, false);
            return true;
        }
        if (dragging == 6) {
            if (Math.abs(mx - pressX) + Math.abs(my - pressY) > 3) previewMoved = true;
            if (previewMoved) {
                turn((float) dx * 1.5f, (float) dy * 1.5f);
            }
            return true;
        }
        if (dragging == 4) {
            if (Math.abs(mx - pressX) + Math.abs(my - pressY) > 3) previewMoved = true;
            if (previewMoved) {
                yaw += (float) dx * 2f;
                pitch = Math.clamp(pitch + (float) dy * 2f, -89f, 89f);
            }
            return true;
        }
        if (dragging == 2 || dragging == 3 || dragging == 5) { handlePicker(mx, my); return true; }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mx = event.x(), my = event.y();
        boolean picks = !Input.isLeft(event) && !previewMoved;
        if ((dragging == 4 || dragging == 6 || dragging == 10) && picks && inOriginal(mx, my)) {
            pickColor(originalAt(mx, my));
        } else if ((dragging == 6 || dragging == 10) && picks) {
            int[] hit = pixelAt(mx, my);
            if (hit != null) applyTool(hit, mx, my, true, true);
        }
        if (dragging == 6 && !previewMoved && Input.isLeft(event)) {
            floating = null; // a click next to it
            int[] hit = in3d() && tabbed && showsPreview() ? pickShape(shape, otherSideView(), mx, my) : null;
            if (hit != null) selectFace(hit[1] / N);
        }
        if (dragging == 4 && !previewMoved && event.button() != InputConstants.MOUSE_BUTTON_MIDDLE) {
            int f = faceAt(mx, my);
            if (f >= 0) selectFace(f);
        }
        dragging = 0;
        stroke = null;
        tweaking = -1;
        history.mouseReleased();
        colors.mouseReleased(mx, my);
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (tutorial != null && tutorial.mouseScrolled(mx, my)) return true;
        if (colors.mouseScrolled(mx, my, dy)) return true;
        boolean swapped = PersonalOptions.scrollZooms();
        if (Input.isControlHeld() != swapped && !isOverFloating(mx, my)) {
            ZoomedView view = zoomedView(mx, my);
            if (view != null) {
                view.zoom.scroll(dy, mx, my, view.x, view.y, view.size);
                return true;
            }
        }
        if (super.mouseScrolled(mx, my, dx, dy) || history.mouseScrolled(mx, my, dy) || effects.contains(mx, my)) return true;
        // with Shift, some systems scroll sideways
        scrolled += dy == 0 && floating != null ? dx : dy; // touchpads scroll in small steps
        int steps = (int) scrolled;
        scrolled -= steps;
        if (floating != null) {
            if (steps != 0) {
                floating.scroll(steps, Input.isShiftHeld(), Input.isControlHeld() && (!swapped || isOverFloating(mx, my)));
                drawFloating();
            }
            return true;
        }
        if (tool == Tool.SPRAY) spraySize = Math.clamp(spraySize + steps, 1, MAX_BRUSH);
        else brushSize = Math.clamp(brushSize + steps, 1, MAX_BRUSH);
        refreshButtons();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (colors.keyPressed(event)) return true;
        if (event.isEscape() && history.cancelSearch()) {
            setFocused(null);
            return true;
        }
        if (event.isEscape() && (floating != null || selection != null)) {
            if (floating != null) undo();
            else selection = null;
            return true;
        }
        if (getFocused() instanceof EditBox && !event.isEscape()) return super.keyPressed(event);
        if (floating != null && event.isConfirmation()) {
            floating = null;
            return true;
        }
        if (tutorial != null && tutorial.keyPressed(event)) return true;
        // letters go by what's printed on the key, numbers by where it is (some keyboards need shift to type them)
        int letter = Input.letter(event), number = event.key() - InputConstants.KEY_1;
        if (letter == 'z' && event.hasControlDown()) { undo(); return true; }
        if ((event.key() == InputConstants.KEY_0 || event.key() == InputConstants.KEY_NUMPAD0) && event.hasControlDown()) {
            ZoomedView view = zoomedView(lastMouseX, lastMouseY);
            for (Zoom z : new Zoom[]{zoom, zoom2, previewZoom, originalZoom}) if (view == null || view.zoom == z) z.reset();
            return true;
        }
        if (event.isCopy()) { copy(); return true; }
        if (event.isPaste()) { startPasting(); return true; }
        if (shape != null && !pieceTabs.isEmpty() && number >= 0 && number < pieceTabs.size()) {
            selectPiece(number - 1);
            return true;
        }
        if (shape != null || showsSecond() && shape2 != null) {
            if (event.isLeft()) { turn(-15, 0); return true; }
            if (event.isRight()) { turn(15, 0); return true; }
            if (event.isUp()) { turn(0, -15); return true; }
            if (event.isDown()) { turn(0, 15); return true; }
        }
        if (tabbed && number >= 0 && number < 6) {
            selectFace(TAB_FACES[number]);
            return true;
        }
        switch (letter) {
            case 'b' -> setTool(Tool.BRUSH);
            case 'g' -> setTool(Tool.SOFT);
            case 'r' -> setTool(Tool.SPRAY);
            case 'e' -> setTool(Tool.ERASER);
            case 'f' -> setTool(Tool.FILL);
            case 'q' -> setTool(Tool.PICKER);
            case 's' -> setTool(Tool.SELECT);
            case 'v' -> { if (faces > 1) setView3d(!in3d()); }
            case 'm' -> toggleMirror();
            case 't' -> toggleTrace();
            case 'a' -> { if (tabbed) setAllFaces(!allFaces()); }
            default -> { return super.keyPressed(event); }
        }
        refreshButtons();
        return true;
    }

    // ------------------------------------------------------------------ drawing

    private static int shade(int argb, float s) {
        int r = (int) (((argb >> 16) & 255) * s), g = (int) (((argb >> 8) & 255) * s), b = (int) ((argb & 255) * s);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private void outline(QuadBatch batch, int f, float w, int color, int top) {
        float[][] c = faceCorners(f, top);
        for (int i = 0; i < 4; i++) batch.line(c[i], c[(i + 1) % 4], w, color);
    }

    private void drawCube(QuadBatch batch, int mouseX, int mouseY) {
        // faint wireframe of the hidden edges, so a see-through block still shows its shape
        for (int f = 0; f < 6; f++) if (!faceVisible(f)) outline(batch, f, 1f, 0x40FFFFFF, prevY);
        drawFaces(batch, pixels, prevY);
        for (int f = 0; f < 6; f++) if (faceVisible(f)) outline(batch, f, 1f, 0x60FFFFFF, prevY);
        int hover = dragging == 0 && inPreview(mouseX, mouseY) ? faceAt(mouseX, mouseY) : -1;
        if (hover >= 0 && (allFaces() || hover != face)) outline(batch, hover, 1.5f, 0xFFFFFFFF, prevY);
        for (int f = 0; f < 6; f++) {
            if (!linked[f] || !faceVisible(f)) continue;
            outline(batch, f, f == face ? 2f : 1.5f, f == face ? BLUE : GREEN, prevY);
        }
    }

    private void drawFaces(QuadBatch batch, int[] pixels, int top) {
        float step = 1f / N;
        for (int f = 0; f < 6; f++) {
            if (!faceVisible(f)) continue;
            for (int y = 0; y < N; y++)
                for (int x = 0; x < N; x++) {
                    int p = pixels[f * P + y * N + x];
                    if ((p >>> 24) == 0) continue;
                    float u = x * step, v = y * step;
                    batch.quad(project(facePoint(f, u, v), top), project(facePoint(f, u + step, v), top),
                            project(facePoint(f, u + step, v + step), top), project(facePoint(f, u, v + step), top),
                            shade(p | 0xFF000000, SHADE[f]));
                }
        }
    }

    /** Does this pixel of the canvas show on any of the faces it's painted on? */
    private boolean isUsed(int x, int y) {
        for (int f = 0; f < 6; f++) if ((linked[f] || f == face) && block.uses(f, x, y)) return true;
        return false;
    }

    /** Outlines pixels on the canvas. */
    private void outlineCells(QuadBatch batch, ZoomedView place, int x1, int y1, int x2, int y2, int color) {
        x1 = Math.max(x1, 0);
        y1 = Math.max(y1, 0);
        float left = place.outX(x1), top = place.outY(y1);
        batch.border(left, top, place.outX(Math.min(x2, N)) - left, place.outY(Math.min(y2, N)) - top, color);
    }

    private void drawTiles(Graphics ctx, QuadBatch behind, int[] pixels, int top) {
        int tile = prevSize / 3, pv = tile / N;
        behind.fill(prevX - 1, top - 1, prevX + tile * 3 + 1, top + tile * 3 + 1, Styles.line(0xFF000000));
        behind.fill(prevX, top, prevX + tile * 3, top + tile * 3, 0xFF000000);
        QuadBatch batch = clipped(ctx, prevX, top, prevSize, 0);
        Zoom zoom = zoomOf(top);
        if (liquid) {
            // a stripy background so you can see how see-through the liquid will be
            for (int i = 0; i < tile * 3; i += 8)
                batch.fill(prevX + i, top, prevX + Math.min(i + 4, tile * 3), top + tile * 3, 0xFFD0D0D0);
        }
        for (int y = 0; y < 3 * N; y++)
            for (int x = 0; x < 3 * N; x++) {
                int p = pixels[y % N * N + x % N];
                if ((p >>> 24) == 0) continue;
                batch.fill(zoom.outX(prevX + x * pv, prevX, prevSize), zoom.outY(top + y * pv, top, prevSize),
                        zoom.outX(prevX + (x + 1) * pv, prevX, prevSize), zoom.outY(top + (y + 1) * pv, top, prevSize), p);
            }
    }

    /** Enlarged views are cut off at their edges. */
    private static QuadBatch clipped(Graphics ctx, int x, int y, int size, int margin) {
        return QuadBatch.start(ctx, new ScreenRectangle(x - margin, y - margin, size + 2 * margin, size + 2 * margin));
    }

    private void drawZoom(Graphics ctx, Zoom zoom, int x, int bottom) {
        if (!zoom.isOn()) return;
        String text = Math.round(zoom.scale() * 100) + "%";
        ctx.fill(x, bottom - 11, x + font.width(text) + 4, bottom, Styles.solid(0xC0000000));
        ctx.text(font, text, x + 2, bottom - 9, 0xFFFFFFFF, false);
    }

    private void drawPreviewBox(QuadBatch batch, int top) {
        batch.fill(prevX, top, prevX + prevSize, top + prevSize, Styles.view(0x40000000));
    }

    @Override
    protected void draw(Graphics ctx) {
        super.draw(ctx);
        effects.update();
        int mouseX = ctx.mouseX(), mouseY = ctx.mouseY();
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        if (dragging == 0) follow(mouseX, mouseY);
        QuadBatch batch = QuadBatch.start(ctx); // everything apart from the text
        Component name = custom > 0 ? Component.translatable("options.paintedvoid.look.custom_" + custom) : PaintKeys.displayName(key);
        if (custom == 0 && PaintKeys.topOf(key) != null && ClientPaints.separateHalves()) name = Component.empty().append(name).append(" (bottom)");
        ctx.centeredText(font, Component.literal("Paint: ").append(name.copy().withStyle(ChatFormatting.YELLOW)), middle, 8, 0xFFFFFFFF);
        if (floating != null) ctx.centeredText(font, Component.literal(floating.w() + "x" + floating.h() + "  |  Dots or scroll = resize  |  Enter = paste  |  Esc = cancel")
                .withStyle(ChatFormatting.GREEN), middle, 18, 0xFFFFFFFF);
        else ctx.centeredText(font, Component.literal(custom > 0 ? "Everything unpainted that uses it will look like this. Only you see it." : "Every " + name.getString() + " in the world will look like this.")
                .withStyle(ChatFormatting.GRAY), middle, 18, 0xFFFFFFFF);
        history.draw(ctx, font, mouseX, mouseY);
        if (roomy) batch.fill(HistoryPanel.SPACE - 3, tabY, HistoryPanel.SPACE - 2, height - 8, Styles.line(0x60FFFFFF));

        // which face tab is active
        if (tabbed) {
            for (int i = 0; i < 6; i++) {
                int f = TAB_FACES[i];
                if (linked[f]) {
                    Button t = tabs[i];
                    int col = Styles.mark(f == face ? BLUE : GREEN);
                    batch.border(t.getX() - 1, t.getY() - 1, t.getWidth() + 2, t.getHeight() + 2, col);
                }
            }
        }

        for (int i = 0; i < pieceTabs.size(); i++) {
            if (i - 1 == piece) {
                Button t = pieceTabs.get(i);
                batch.border(t.getX() - 1, t.getY() - 1, t.getWidth() + 2, t.getHeight() + 2, Styles.mark(0xFFFFFF00));
            }
        }

        // canvas: checkerboard (= see-through), pixels, trace overlay, grid
        int size = cell * N;
        drawPaintable(ctx, batch, pane(false), mouseX, mouseY);
        if (showsSecond()) drawPaintable(ctx, batch, pane(true), mouseX, mouseY);
        if (floating != null) drawDots(clipped(ctx, canvasX, activePlace().y, size, DOT));
        // these are on top of it
        if (shape != null) for (Button b : wornButtons) ctx.widget(b);
        drawZoom(ctx, zoom, canvasX, canvasY + size);
        if (showsSecond()) {
            for (Button b : wornButtons2) ctx.widget(b);
            drawZoom(ctx, zoom2, viewX, secondY + viewSize);
        }

        // saturation / value square
        for (int i = 0; i < pickSize; i++) {
            float s = i / (float) (pickSize - 1);
            int top = 0xFF000000 | (Color.HSBtoRGB(hue, s, 1f) & 0xFFFFFF);
            batch.fillGradient(pickX + i, pickY, pickX + i + 1, pickY + pickSize, top, 0xFF000000);
        }
        int cx = pickX + Math.round(sat * (pickSize - 1)), cy = pickY + Math.round((1 - val) * (pickSize - 1));
        batch.border(cx - 2, cy - 2, 5, 5, val > 0.5f ? 0xFF000000 : 0xFFFFFFFF);
        // hue bar
        for (int i = 0; i < pickSize; i++) {
            batch.fill(pickX + i, hueY, pickX + i + 1, hueY + 8, 0xFF000000 | (Color.HSBtoRGB(i / (float) pickSize, 1f, 1f) & 0xFFFFFF));
        }
        int hx = pickX + Math.round(hue * pickSize);
        batch.fill(hx - 1, hueY - 1, hx + 1, hueY + 9, Styles.text(0xFFFFFFFF));
        // opacity bar (liquids): checkerboard fading into the colour
        if (liquid) {
            for (int i = 0; i < pickSize; i += 4) {
                batch.fill(pickX + i, alphaY, pickX + Math.min(i + 4, pickSize), alphaY + 4, (i / 4) % 2 == 0 ? 0xFF9A9A9A : 0xFF6E6E6E);
                batch.fill(pickX + i, alphaY + 4, pickX + Math.min(i + 4, pickSize), alphaY + 8, (i / 4) % 2 == 0 ? 0xFF6E6E6E : 0xFF9A9A9A);
            }
            for (int i = 0; i < pickSize; i++) {
                int a = Math.round(255f * i / (pickSize - 1));
                batch.fill(pickX + i, alphaY, pickX + i + 1, alphaY + 8, (a << 24) | (color & 0xFFFFFF));
            }
            int ax = pickX + Math.round(opacity * (pickSize - 1));
            batch.fill(ax - 1, alphaY - 1, ax + 1, alphaY + 9, Styles.text(0xFFFFFFFF));
            ctx.text(font, Math.round(opacity * 100) + "%", pickX + pickSize + 3, alphaY, 0xFFAAAAAA, false);
        }
        // current colour swatch
        int swY = hueY + 13 + extra;
        batch.fill(pickX - 1, swY, pickX + 23, swY + 16, Styles.line(0xFF000000));
        batch.fill(pickX, swY + 1, pickX + 22, swY + 15, 0xFF9A9A9A);
        batch.fill(pickX, swY + 1, pickX + 11, swY + 8, 0xFF6E6E6E);
        batch.fill(pickX + 11, swY + 8, pickX + 22, swY + 15, 0xFF6E6E6E);
        batch.fill(pickX, swY + 1, pickX + 22, swY + 15, brushColor());
        // palette + recent colours
        int sw = 12;
        for (int i = 0; i < PALETTE.length && showsPalette(); i++) {
            int x = pickX + (i % 6) * (sw + 1), y = palY + (i / 6) * (sw + 1);
            batch.fill(x, y, x + sw, y + sw, PALETTE[i]);
        }
        int ry = recentY;
        if (!RECENT.isEmpty() && !foldsColors) ctx.text(font, "Recent", pickX, ry - 10, 0xFFAAAAAA, false);
        for (int i = 0; i < RECENT.size() && showsRecent(); i++) {
            int x = pickX + (i % 6) * (sw + 1), y = ry + (i / 6) * (sw + 1);
            batch.fill(x, y, x + sw, y + sw, RECENT.get(i));
        }
        if (!foldsColors) ctx.text(font, colors.isEditing() ? "Editing..." : "Custom", pickX, savedY - 10, colors.isEditing() ? 0xFFFFFF55 : 0xFFAAAAAA, false);
        colors.draw(ctx, batch, font, mouseX, mouseY);

        // preview column
        if (!showsColumn()) {
            // the effects are there
        } else if (shape != null) {
            if (showsPreview()) {
                drawPreviewBox(batch, prevY);
                drawShape(clipped(ctx, prevX, prevY, prevSize, 0), shape, pixels, otherSideView(), false, mouseX, mouseY);
            }
            if (showsOriginal()) {
                drawPreviewBox(batch, originalY);
                drawShape(clipped(ctx, prevX, originalY, prevSize, 0), shape, shownOriginal(), originalView(), false, mouseX, mouseY);
            }
            if (in3d()) drawEditing(ctx, textY);
        } else if (faces > 1) {
            ctx.text(font, "3D preview", prevX, prevY - 12, 0xFFAAAAAA, false);
            drawPreviewBox(batch, prevY);
            QuadBatch preview = clipped(ctx, prevX, prevY, prevSize, 0);
            if (block.model == null) drawCube(preview, mouseX, mouseY);
            else drawShape(preview, block.model, PaintKeys.toImage(key, pixels), previewView(prevY), false, mouseX, mouseY);
            if (showsOriginal()) {
                drawPreviewBox(batch, originalY);
                QuadBatch below = clipped(ctx, prevX, originalY, prevSize, 0);
                if (block.model == null) drawFaces(below, original, originalY);
                else drawShape(below, block.model, original, previewView(originalY), false, mouseX, mouseY);
            }
            int ly = drawEditing(ctx, textY);
            if (block.kind == BlockShape.Kind.PARTIAL && ly + 11 <= statusY) ctx.text(font, "Dark pixels don't show", prevX, ly + 2, 0xFF777777, false);
            int hf = dragging == 0 && inPreview(mouseX, mouseY) ? faceAt(mouseX, mouseY) : -1;
            if (hf >= 0) ctx.setTooltipForNextFrame(font, font.split(previewHelp(hf), 200), mouseX, mouseY);
        } else {
            // tiled preview (3x3) so you can see how it repeats
            ctx.text(font, "Preview", prevX, prevY - 12, 0xFFAAAAAA, false);
            drawTiles(ctx, batch, pixels, prevY);
            if (showsOriginal()) drawTiles(ctx, batch, original, originalY);
        }

        if (showsPreview()) drawZoom(ctx, previewZoom, prevX, prevY + prevSize);
        if (showsOriginal()) drawZoom(ctx, originalZoom, prevX, originalY + prevSize);

        if (liquid && showsColumn()) {
            String[] help = {"Drag the bar under", "the colours to set", "how see-through", "it is"};
            for (int i = 0; i < help.length && textY + i * 10 + 9 <= statusY; i++) ctx.text(font, help[i], prevX, textY + i * 10, 0xFF777777, false);
        }
        drawMatch(ctx);
        int used = Math.max(showsSecond() ? secondY + viewSize + 2 : secondY - 3, foldsColors ? recentY + 2 * ColorPanel.CELL : colors.area().bottom());
        if (used < height - 11) {
            List<String> keys = new ArrayList<>(keyHelp());
            // between the history and the buttons on the right, which go down almost as far
            int start = roomy ? HistoryPanel.SPACE + 2 : 4, end = doneBtn.getX() - 4;
            while (keys.size() > 1 && font.width(String.join(" | ", keys)) > end - start) keys.removeLast();
            String help = String.join(" | ", keys);
            int half = font.width(help) / 2 + 1, x = Math.max(start + half, Math.min(middle, end - half));
            ctx.centeredText(font, Component.literal(help).withStyle(ChatFormatting.GRAY), x, height - 10, 0xFFFFFFFF);
        }
        colors.drawMenu(ctx, font, mouseX, mouseY);
        if (tutorial != null) tutorial.draw(ctx);
    }

    /** What the mouse does right now, with the most important things first. */
    private List<String> keyHelp() {
        String zooms = (PersonalOptions.scrollZooms() ? "Scroll" : "CTRL+Scroll") + " = Zoom";
        if (floating != null) return List.of("Drag = Move", "Corner = Resize", "Shift+Corner = Stretch");
        if (zoom.isOn() || showsSecond() && zoom2.isOn() || previewZoom.isOn() || originalZoom.isOn()) return List.of(zooms, "Middle Drag = Move", "CTRL+0 = Normal Size");
        if (tool == Tool.SELECT) return List.of("Drag = Select", "CTRL+C = Copy", "CTRL+V = Paste", zooms);
        return List.of(current() == null ? "Right Click = Pick Color" : "Right Click = Spin", "Click = Paint", zooms);
    }

    /** One of the views that can be painted on. */
    private void drawPaintable(Graphics ctx, QuadBatch behind, Pane pane, int mouseX, int mouseY) {
        ZoomedView p = pane.place;
        behind.fill(p.x - 2, p.y - 2, p.x + p.size + 2, p.y + p.size + 2, Styles.line(0xFF000000));
        if (pane.shape == null) drawCanvas(clipped(ctx, p.x, p.y, p.size, 0), p, mouseX, mouseY);
        else {
            behind.fill(p.x, p.y, p.x + p.size, p.y + p.size, 0xFF2A2F3A);
            drawShape(clipped(ctx, p.x, p.y, p.size, 0), pane.shape, pixels, pane.view, true, mouseX, mouseY);
            int[] hit = dragging == 0 && floating == null && needsSelected() ? pickShape(pane.shape, pane.view, mouseX, mouseY) : null;
            if (hit != null && !canPaint(hit[1]))
                ctx.setTooltipForNextFrame(font, font.split(Component.literal(PaintKeys.FACE_NAMES[hit[1] / N] + " isn't selected\nShift-click to select it too"), 200), mouseX, mouseY);
        }
        drawMirrors(clipped(ctx, p.x, p.y, p.size, DOT), pane);
    }

    private void drawCanvas(QuadBatch batch, ZoomedView place, int mouseX, int mouseY) {
        int o = off();
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                float x0 = place.outX(x), y0 = place.outY(y), x1 = place.outX(x + 1), y1 = place.outY(y + 1);
                int p = pixels[o + y * N + x];
                if ((p >>> 24) != 255) {
                    float mx = place.outX(x + 0.5), my = place.outY(y + 0.5);
                    batch.fill(x0, y0, x1, y1, 0xFF9A9A9A);
                    batch.fill(x0, y0, mx, my, 0xFF6E6E6E);
                    batch.fill(mx, my, x1, y1, 0xFF6E6E6E);
                }
                if ((p >>> 24) != 0) batch.fill(x0, y0, x1, y1, p);
                if (trace && reference != null && (reference[o + y * N + x] >>> 24) != 0) batch.fill(x0, y0, x1, y1, traced(reference[o + y * N + x]));
                // these don't end up anywhere on the block
                if (block != null && !isUsed(x, y)) batch.fill(x0, y0, x1, y1, 0xC0202020);
            }
        if (cell * place.zoom.scale() >= 8) {
            for (int i = 1; i < N; i++) {
                batch.fill(place.outX(i), place.outY(0), place.outX(i) + 1, place.outY(N), 0x22000000);
                batch.fill(place.outX(0), place.outY(i), place.outX(N), place.outY(i) + 1, 0x22000000);
            }
        }
        if (floating != null) return;
        int top = face * N;
        if (selection != null && selection.y1 / N == face) outlineCells(batch, place, selection.x1, selection.y1 - top, selection.x2, selection.y2 - top, 0xFF55DDFF);
        int[] hover = place.equals(activePlace()) ? canvasCell(mouseX, mouseY) : null;
        if (hover != null) outlineCells(batch, place, hover[3], hover[4] - top, hover[3] + cursorSize(), hover[4] - top + cursorSize(), 0xFFFFFF00);
    }

    /** Which faces are chosen. @return where the text ends */
    private int drawEditing(Graphics ctx, int y) {
        String editing = flat ? "Same on every side" : allFaces() ? "Editing: all faces" : linkedCount() == 0 ? "Editing: any face" : "Editing: " + linkedNames();
        // the effects can be next to it
        int end = roomyEffects ? width - EffectsPanel.SPACE : width;
        for (var line : font.split(Component.literal(editing), Math.max(40, end - doneBtn.getX() - 4))) {
            if (y + 9 > statusY) break;
            ctx.text(font, line, doneBtn.getX(), y, linkedCount() == 1 ? BLUE : linkedCount() == 0 ? 0xFFFFFFFF : GREEN, false);
            y += 9;
        }
        return y;
    }

    // hooks for the automated in-game test
    public void testPattern(int a, int b) {
        for (int i = 0; i < pixels.length; i++) pixels[i] = (((i % P) / N + i % N) % 3 == 0) ? b : a;
    }

    /** Paints rings on one face only (with "All faces" off), like the end of a log. */
    public void testRings(int f, int a, int b) {
        if (f < 0) f = face; // -1: the face being edited, keeping any linked faces
        else selectFace(f);
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
                pixels[f * P + y * N + x] = ((int) d) % 3 == 0 ? b : a;
            }
        for (int other = 0; other < faces; other++) if (other != face && linked[other]) System.arraycopy(pixels, face * P, pixels, other * P, P);
    }

    /** Fills the canvas with the brush (so the screenshot shows the opacity bar in use). */
    public void testOpacityDrag() {
        opacity = 0.6f;
        Arrays.fill(pixels, brushColor());
    }

    public void testSubmit() {
        done();
    }

    public Identifier testKey() { return key; }

    /** Is this a look of the player, and not a painting that the server asked for? */
    boolean isCustom() { return custom > 0; }

    public boolean isShape() { return shape != null; }

    /** Edit just face f, then link the others as if shift-clicked. */
    public void testLinkFaces(int f, int... more) {
        face = f;
        Arrays.fill(linked, false);
        linked[f] = true;
        for (int m : more) toggleFace(m);
    }

    public void testPiece(int pc) { selectPiece(pc); }

    /** A coloured border round every face, with the middle left clear. */
    public void testFrame(int a) {
        for (int i = 0; i < pixels.length; i++) {
            int x = i % N, y = (i % P) / N;
            pixels[i] = x < 3 || x > 12 || y < 3 || y > 12 ? a : 0;
        }
    }

    /** Fills one piece (or everything for -1) with a colour, like the Fill button. */
    public void testShapeFill(int pc, int c) {
        selectPiece(pc);
        int old = color;
        color = c;
        fillFace();
        color = old;
    }

    /** Clicks the middle of the 3D view with a big brush. @return how many pixels changed */
    public int testShapeClick(int c, float yaw, float pitch) {
        sYaw = yaw;
        sPitch = pitch;
        setColor(c);
        tool = Tool.BRUSH;
        brushSize = 3;
        int[] before = pixels.clone();
        double mx = viewX + viewSize / 2.0, my = viewY + viewSize / 2.0;
        var click = Input.leftClick(mx, my);
        mouseClicked(click, false);
        mouseReleased(click);
        int changed = 0;
        for (int i = 0; i < pixels.length; i++) if (pixels[i] != before[i]) changed++;
        return changed;
    }

    /** A 2-pixel-wide diagonal stick shape on a see-through background. */
    public void testStick(int a, int b) {
        Arrays.fill(pixels, 0);
        for (int i = 1; i < N - 1; i++) {
            pixels[(N - 1 - i) * N + i] = i % 2 == 0 ? a : b;
            pixels[(N - 1 - i) * N + i + 1] = b;
        }
    }

    public boolean isFresh() {
        return !submitted;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
