package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.mixin.DrawContextAccessor;
import com.paintedvoid.client.mixin.SpriteContentsAccessor;
import com.paintedvoid.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * The pixel editor that opens when you break something nobody has painted yet.
 * Blocks have six faces, each painted separately (or all at once), with a 3D preview you can spin.
 */
public class PaintScreen extends Screen {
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
    private static final float[][] NORMALS = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
    private static final List<Integer> RECENT = new ArrayList<>();

    private enum Tool { BRUSH, ERASER, FILL, PICKER }

    private final Identifier key;
    private final int faces;
    /** Armour / shields: painted straight onto their 3D shape instead of a flat canvas. */
    private final ShapeModel shape;
    private int piece = -1; // shape piece being shown (-1 = all)
    private float sYaw = 25f, sPitch = 12f;
    private int viewX, viewY, viewSize;
    private final List<ButtonWidget> pieceTabs = new ArrayList<>();
    private final int[] pixels;
    private final int[] reference; // vanilla texture(s) for tracing, may be null
    private final Deque<int[]> undo = new ArrayDeque<>();

    private Tool tool = Tool.BRUSH;
    private boolean mirror, trace, submitted, confirming;
    /** Faces painted together: whatever you paint on the canvas goes on all of them. */
    private final boolean[] linked = {true, true, true, true, true, true};
    private int face = 1; // the face on the canvas (Direction ordinal)
    private int brushSize = 1;
    private float hue = 0.33f, sat = 0.6f, val = 0.7f;
    private int color = 0xFF000000;
    private final boolean liquid;
    private float opacity = 1f; // liquids only: how see-through the brush paints
    private float yaw = -35f, pitch = 28f;

    // layout
    private int cell, canvasX, canvasY, pickX, pickY, pickSize, hueY, palY, prevX, prevY, prevSize, tabY;
    private int dragging; // 0 none, 1 canvas, 2 sv, 3 hue, 4 preview, 5 opacity
    private int alphaY, extra;
    private double pressX, pressY;
    private boolean previewMoved;

    private final List<ButtonWidget> toolButtons = new ArrayList<>();
    private final ButtonWidget[] tabs = new ButtonWidget[6];
    private ButtonWidget mirrorBtn, traceBtn, sizeBtn, doneBtn, allBtn, fillBtn;
    private TextFieldWidget hexField;
    private boolean updatingHex;

    public PaintScreen(Identifier key) {
        super(Text.literal("Paint"));
        this.key = key;
        this.faces = PaintKeys.faces(key);
        this.shape = ShapeModel.of(key);
        this.pixels = new int[PaintKeys.pixels(key)];
        // starts fully see-through (int arrays are already 0 = transparent)
        if (faces == 1) face = 0;
        this.liquid = PaintKeys.isLiquid(key);
        if (liquid) opacity = 0.6f;
        this.reference = shape != null ? loadShapeReference(key) : loadReference(key, faces);
        setColorFromHsv();
    }

    // ------------------------------------------------------------------ reference texture

    private static void copySprite(Sprite s, int[] out, int offset) {
        NativeImage img = ((SpriteContentsAccessor) s.getContents()).paintedvoid$getImage();
        int w = s.getContents().getWidth(), h = s.getContents().getHeight();
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++)
                out[offset + y * N + x] = img.getColorArgb(x * w / N, y * h / N);
    }

    private static int[] loadReference(Identifier key, int faces) {
        try {
            var mc = MinecraftClient.getInstance();
            int[] out = new int[faces * P];
            if (PaintKeys.isItemKey(key)) {
                Identifier tex = Identifier.of(key.getNamespace(), key.getPath());
                Sprite s = mc.getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).apply(tex);
                if (!s.getContents().getId().equals(tex)) return null;
                copySprite(s, out, 0);
                return out;
            }
            List<BlockModelPart> parts = PaintedBlockModel.defaultParts(key);
            Sprite particle = null;
            Sprite[] perFace = new Sprite[6];
            for (BlockModelPart p : parts) {
                if (particle == null) particle = p.particleSprite();
                for (Direction d : Direction.values()) {
                    for (BakedQuad q : p.getQuads(d)) if (perFace[q.face().ordinal()] == null) perFace[q.face().ordinal()] = q.sprite();
                }
                for (BakedQuad q : p.getQuads(null)) if (perFace[q.face().ordinal()] == null) perFace[q.face().ordinal()] = q.sprite();
            }
            if (particle == null) return null;
            for (int f = 0; f < faces; f++) {
                Sprite s = faces == 1 ? particle : (perFace[f] != null ? perFace[f] : particle);
                copySprite(s, out, f * P);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** The normal armour / shield texture, in the same 64x64 layout as the painting (for tracing). */
    private static int[] loadShapeReference(Identifier key) {
        int[] out = new int[PaintKeys.MAX_PIXELS];
        boolean any;
        if (PaintKeys.isArmorKey(key)) {
            String asset = key.getPath().substring("armor/".length());
            any = readInto(out, Identifier.of(key.getNamespace(), "textures/entity/equipment/humanoid/" + asset + ".png"), 0, 32)
                    | readInto(out, Identifier.of(key.getNamespace(), "textures/entity/equipment/humanoid_leggings/" + asset + ".png"), 32, 32);
        } else if (PaintKeys.isBedKey(key)) {
            var bed = (net.minecraft.block.BedBlock) net.minecraft.registry.Registries.BLOCK.get(key);
            any = readInto(out, Identifier.ofVanilla("textures/entity/bed/" + bed.getColor().asString() + ".png"), 0, 64);
        } else {
            any = readInto(out, Identifier.ofVanilla("textures/entity/shield_base_nopattern.png"), 0, 64);
        }
        return any ? out : null;
    }

    private static boolean readInto(int[] out, Identifier tex, int v0, int h) {
        try (var in = MinecraftClient.getInstance().getResourceManager().getResourceOrThrow(tex).getInputStream();
             NativeImage img = NativeImage.read(in)) {
            for (int y = 0; y < h; y++)
                for (int x = 0; x < 64; x++)
                    out[(v0 + y) * 64 + x] = img.getColorArgb(x * img.getWidth() / 64, y * img.getHeight() / h);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        toolButtons.clear();
        pieceTabs.clear();
        boolean block = faces > 1;
        boolean shapeTabs = shape != null && shape.pieces.length > 1;
        tabY = 30;
        canvasY = block || shapeTabs ? 50 : 30;
        cell = Math.max(4, Math.min(14, Math.min((height - canvasY - 8) / N, (width - 316) / N)));
        int canvasW = cell * N;
        int total = 70 + 8 + canvasW + 10 + 104 + 12 + 100;
        int left = Math.max(2, (width - total) / 2);
        canvasX = left + 78;
        viewX = canvasX;
        viewY = canvasY;
        viewSize = canvasW;
        pickX = canvasX + canvasW + 10;
        pickY = canvasY;
        pickSize = 76;
        hueY = pickY + pickSize + 4;
        prevX = pickX + 104 + 12;
        prevY = canvasY + 12;
        // Done / Later sit at the bottom of the preview column
        int doneY = height - 48;
        prevSize = Math.max(50, Math.min(100, doneY - 40 - prevY));

        int bx = left, by = canvasY, bw = 70, bh = 18;
        String[] names = {"Brush [B]", "Eraser [E]", "Fill [F]", "Picker [I]"};
        for (int i = 0; i < 4; i++) {
            Tool t = Tool.values()[i];
            ButtonWidget b = ButtonWidget.builder(Text.literal(names[i]), btn -> { tool = t; refreshButtons(); })
                    .dimensions(bx, by + i * (bh + 2), bw, bh).build();
            toolButtons.add(addDrawableChild(b));
        }
        by += 4 * (bh + 2) + 6;
        sizeBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> { brushSize = brushSize % 3 + 1; refreshButtons(); })
                .dimensions(bx, by, bw, bh).build());
        mirrorBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> { mirror = !mirror; refreshButtons(); })
                .dimensions(bx, by + (bh + 2), bw, bh).build());
        traceBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> { trace = !trace; refreshButtons(); })
                .dimensions(bx, by + 2 * (bh + 2), bw, bh).build());
        traceBtn.active = reference != null;
        addDrawableChild(ButtonWidget.builder(Text.literal("Undo [^Z]"), b -> undo())
                .dimensions(bx, by + 3 * (bh + 2), bw, bh).build());
        fillBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> fillFace())
                .dimensions(bx, by + 4 * (bh + 2), bw, bh).build());

        if (block) {
            allBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> setAllFaces(!allFaces()))
                    .dimensions(bx, by + 5 * (bh + 2) + 6, bw, bh).build());
            int tw = (canvasW - 5 * 2) / 6;
            for (int i = 0; i < 6; i++) {
                int f = TAB_FACES[i];
                String label = tw >= 38 ? PaintKeys.FACE_NAMES[f] : tw >= 22 ? MID[f] : TINY[f];
                tabs[i] = addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> selectFace(f))
                        .dimensions(canvasX + i * (tw + 2), tabY, tw, 16).build());
            }
        }
        if (shapeTabs) {
            int n = shape.pieces.length + 1;
            int tw = (canvasW - (n - 1) * 2) / n;
            for (int i = 0; i < n; i++) {
                int pc = i - 1;
                String label = pc < 0 ? "All" : shape.pieces[pc];
                if (tw < 38) label = label.substring(0, Math.min(label.length(), tw < 24 ? 1 : 4));
                pieceTabs.add(addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> selectPiece(pc))
                        .dimensions(canvasX + i * (tw + 2), tabY, tw, 16).build()));
            }
        }

        alphaY = hueY + 12;
        extra = liquid ? 12 : 0;
        hexField = new TextFieldWidget(textRenderer, pickX + 26, hueY + 14 + extra, pickSize - 26, 14, Text.literal("hex"));
        hexField.setMaxLength(7);
        hexField.setChangedListener(this::onHexTyped);
        addDrawableChild(hexField);
        palY = hueY + 34 + extra;

        doneBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> done())
                .dimensions(prevX, doneY, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Later"), b -> close())
                .dimensions(prevX, doneY + 22, 100, 20).build());
        refreshButtons();
        updateHexField();
    }

    private void refreshButtons() {
        for (int i = 0; i < toolButtons.size(); i++) {
            String base = toolButtons.get(i).getMessage().getString().replace("> ", "");
            toolButtons.get(i).setMessage(Text.literal(Tool.values()[i] == tool ? "> " + base : base));
        }
        sizeBtn.setMessage(Text.literal("Size: " + brushSize));
        mirrorBtn.setMessage(Text.literal("Mirror: " + (mirror ? "ON" : "off")));
        traceBtn.setMessage(Text.literal("Trace: " + (trace ? "ON" : "off")));
        fillBtn.setMessage(Text.literal(shape != null ? (piece < 0 ? "Fill all" : "Fill " + shape.pieces[piece])
                : faces > 1 && !allFaces() ? (linkedCount() > 1 ? "Fill faces" : "Fill face") : "Fill all"));
        if (allBtn != null) {
            allBtn.setMessage(allFaces() ? Text.literal("All faces: ON").formatted(Formatting.GREEN) : Text.literal("All faces: off"));
        }
        doneBtn.setMessage(confirming
                ? Text.literal("Sure? Forever!").formatted(Formatting.GOLD)
                : Text.literal("Done"));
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
        if (hasShiftDown()) { toggleFace(f); return; }
        face = f;
        Arrays.fill(linked, false);
        linked[f] = true;
        refreshButtons();
    }

    /** Adding a face copies the face you're looking at onto it, so they match from then on. */
    private void toggleFace(int f) {
        if (linked[f]) {
            if (linkedCount() == 1) return;
            linked[f] = false;
            if (f == face) for (int i = 0; i < 6; i++) if (linked[i]) { face = i; break; }
        } else {
            pushUndo();
            linked[f] = true;
            syncAll();
        }
        refreshButtons();
    }

    /** Turning "All faces" on copies the face you're looking at onto every side. */
    private void setAllFaces(boolean on) {
        if (on && !allFaces()) {
            pushUndo();
            Arrays.fill(linked, true);
            syncAll();
        } else if (!on) {
            Arrays.fill(linked, false);
            linked[face] = true;
        }
        refreshButtons();
    }

    private void syncAll() {
        if (faces == 1) return;
        for (int f = 0; f < faces; f++) if (f != face && linked[f]) System.arraycopy(pixels, face * P, pixels, f * P, P);
    }

    /** "Top + North" etc. */
    private String linkedNames() {
        StringBuilder b = new StringBuilder();
        for (int f : TAB_FACES) if (linked[f]) b.append(b.isEmpty() ? "" : " + ").append(PaintKeys.FACE_NAMES[f]);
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

    private void setColor(int argb) {
        if ((argb >>> 24) == 0) return;
        if (liquid) opacity = (argb >>> 24) / 255f;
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
        hexField.setText(String.format("#%06X", color & 0xFFFFFF));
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
        undo.push(pixels.clone());
        while (undo.size() > 64) undo.removeLast();
    }

    private void undo() {
        if (!undo.isEmpty()) System.arraycopy(undo.pop(), 0, pixels, 0, pixels.length);
    }

    private void fillFace() {
        pushUndo();
        if (shape != null) {
            boolean[] used = shape.used(piece);
            for (int i = 0; i < used.length; i++) if (used[i]) pixels[i] = brushColor();
            return;
        }
        Arrays.fill(pixels, off(), off() + P, brushColor());
        syncAll();
    }

    private void plot(int x, int y, int c) {
        int o = off();
        for (int dy = 0; dy < brushSize; dy++)
            for (int dx = 0; dx < brushSize; dx++) {
                int px = x + dx, py = y + dy;
                if (px < 0 || py < 0 || px >= N || py >= N) continue;
                pixels[o + py * N + px] = c;
                if (mirror) pixels[o + py * N + (N - 1 - px)] = c;
            }
        syncAll();
    }

    private void fill(int x, int y, int c) {
        int o = off();
        int target = pixels[o + y * N + x];
        if (target == c) return;
        Deque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{x, y});
        while (!q.isEmpty()) {
            int[] p = q.poll();
            if (p[0] < 0 || p[1] < 0 || p[0] >= N || p[1] >= N || pixels[o + p[1] * N + p[0]] != target) continue;
            pixels[o + p[1] * N + p[0]] = c;
            q.add(new int[]{p[0] + 1, p[1]}); q.add(new int[]{p[0] - 1, p[1]});
            q.add(new int[]{p[0], p[1] + 1}); q.add(new int[]{p[0], p[1] - 1});
        }
        if (mirror) {
            int mx = N - 1 - x;
            if (pixels[o + y * N + mx] != c) fill(mx, y, c);
        }
        syncAll();
    }

    private void applyTool(int x, int y, boolean start, int button) {
        int here = pixels[off() + y * N + x];
        if (button == 1) { setColor(here); return; } // right click = pick colour
        switch (tool) {
            case BRUSH -> { if (start) { pushUndo(); remember(color); } plot(x, y, brushColor()); }
            case ERASER -> { if (start) pushUndo(); plot(x, y, 0); }
            case FILL -> { if (start) { pushUndo(); remember(color); fill(x, y, brushColor()); } }
            case PICKER -> { if (start) { setColor(here); tool = Tool.BRUSH; refreshButtons(); } }
        }
    }

    private void done() {
        if (!confirming) {
            confirming = true;
            refreshButtons();
            return;
        }
        submitted = true;
        ClientPlayNetworking.send(new Payloads.SubmitPaint(key, pixels.clone()));
        close();
    }

    @Override
    public void removed() {
        if (!submitted) {
            submitted = true;
            if (ClientPlayNetworking.canSend(Payloads.CancelPaint.ID)) ClientPlayNetworking.send(new Payloads.CancelPaint(key));
        }
        super.removed();
    }

    // ------------------------------------------------------------------ 3D preview maths

    /** A point on a face, u/v in 0..1 the same way Minecraft lays textures on a full cube. */
    private static float[] facePoint(int f, float u, float v) {
        return switch (f) {
            case 0 -> new float[]{-.5f + u, -.5f, .5f - v};   // bottom
            case 1 -> new float[]{-.5f + u, .5f, -.5f + v};   // top
            case 2 -> new float[]{.5f - u, .5f - v, -.5f};    // north
            case 3 -> new float[]{-.5f + u, .5f - v, .5f};    // south
            case 4 -> new float[]{-.5f, .5f - v, -.5f + u};   // west
            default -> new float[]{.5f, .5f - v, .5f - u};    // east
        };
    }

    /** 3D -> screen. Returns {x, y, depth (bigger = nearer)}. */
    private float[] project(float[] p) {
        double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
        double cy = Math.cos(ry), sy = Math.sin(ry), cp = Math.cos(rp), sp = Math.sin(rp);
        double x1 = p[0] * cy + p[2] * sy, z1 = -p[0] * sy + p[2] * cy;
        double y2 = p[1] * cp - z1 * sp, z2 = p[1] * sp + z1 * cp;
        float scale = prevSize * 0.55f;
        return new float[]{(float) (prevX + prevSize / 2f + x1 * scale), (float) (prevY + prevSize / 2f - y2 * scale), (float) z2};
    }

    private boolean faceVisible(int f) {
        float[] n = NORMALS[f];
        double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
        double z1 = -n[0] * Math.sin(ry) + n[2] * Math.cos(ry);
        return n[1] * Math.sin(rp) + z1 * Math.cos(rp) > 0.01;
    }

    private float[][] faceCorners(int f) {
        return new float[][]{project(facePoint(f, 0, 0)), project(facePoint(f, 1, 0)),
                project(facePoint(f, 1, 1)), project(facePoint(f, 0, 1))};
    }

    /** Which visible face of the preview is under the mouse, or -1. */
    private int faceAt(double mx, double my) {
        if (faces == 1) return -1;
        for (int f = 0; f < 6; f++) {
            if (!faceVisible(f)) continue;
            float[][] c = faceCorners(f);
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

    // ------------------------------------------------------------------ 3D shape painting

    private void selectPiece(int pc) {
        piece = pc;
        refreshButtons();
    }

    private boolean shows(ShapeModel.Face f) {
        return piece < 0 || f.piece == piece;
    }

    /** Centre and radius of what's shown, so it fills the view whichever way it's turned. */
    private float[] shapeBounds() {
        float[] lo = {1e9f, 1e9f, 1e9f}, hi = {-1e9f, -1e9f, -1e9f};
        for (ShapeModel.Face f : shape.faces) {
            if (!shows(f)) continue;
            for (float[] c : f.p) for (int i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], c[i]); hi[i] = Math.max(hi[i], c[i]); }
        }
        float[] mid = {(lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2};
        float r = 0;
        for (ShapeModel.Face f : shape.faces) {
            if (!shows(f)) continue;
            for (float[] c : f.p) {
                float dx = c[0] - mid[0], dy = c[1] - mid[1], dz = c[2] - mid[2];
                r = Math.max(r, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        return new float[]{mid[0], mid[1], mid[2], Math.max(r, 1)};
    }

    /** A view of the shape: where it's drawn on screen and which way it's turned. */
    private record View(int x, int y, int size, float yaw, float pitch, float[] bounds) {
        float[] project(float[] p) {
            double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
            double px = p[0] - bounds[0], py = p[1] - bounds[1], pz = p[2] - bounds[2];
            double x1 = px * Math.cos(ry) + pz * Math.sin(ry), z1 = -px * Math.sin(ry) + pz * Math.cos(ry);
            double y2 = py * Math.cos(rp) - z1 * Math.sin(rp), z2 = py * Math.sin(rp) + z1 * Math.cos(rp);
            float scale = size * 0.47f / bounds[3];
            return new float[]{(float) (x + size / 2f + x1 * scale), (float) (y + size / 2f - y2 * scale), (float) z2};
        }

        float depth(float[] p) { return project(p)[2]; }

        boolean contains(double mx, double my) { return mx >= x && mx < x + size && my >= y && my < y + size; }
    }

    private View mainView() {
        return new View(viewX, viewY, viewSize, sYaw, sPitch, shapeBounds());
    }

    private static float[] centre(float[][] pts) {
        float[] c = new float[3];
        for (float[] p : pts) for (int i = 0; i < 3; i++) c[i] += p[i] / pts.length;
        return c;
    }

    /** Sides turned towards you: the side's middle is nearer than the middle of its box. */
    private static boolean facing(View v, ShapeModel.Face f) {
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

    /** The texture pixel under the mouse on the shape: {u, v, face index}, or null. */
    private int[] pickShape(View view, double mx, double my) {
        if (!view.contains(mx, my)) return null;
        int[] best = null;
        float bestDepth = -1e9f;
        for (int i = 0; i < shape.faces.size(); i++) {
            ShapeModel.Face f = shape.faces.get(i);
            if (!shows(f) || !facing(view, f)) continue;
            float[] s0 = view.project(f.p[0]), s1 = view.project(f.p[1]), s2 = view.project(f.p[2]);
            double e1x = s0[0] - s1[0], e1y = s0[1] - s1[1], e2x = s2[0] - s1[0], e2y = s2[1] - s1[1];
            double det = e1x * e2y - e1y * e2x;
            if (Math.abs(det) < 1e-6) continue;
            double dx = mx - s1[0], dy = my - s1[1];
            double a = (dx * e2y - dy * e2x) / det, b = (e1x * dy - e1y * dx) / det;
            if (a < 0 || a > 1 || b < 0 || b > 1) continue;
            float depth = (float) (s1[2] + a * (s0[2] - s1[2]) + b * (s2[2] - s1[2]));
            if (depth <= bestDepth) continue;
            int u = (int) Math.floor(f.u1 + a * (f.u2 - f.u1)), v = (int) Math.floor(f.v1 + b * (f.v2 - f.v1));
            u = Math.clamp(u, f.uMin(), f.uMax() - 1);
            v = Math.clamp(v, f.vMin(), f.vMax() - 1);
            bestDepth = depth;
            best = new int[]{u, v, i};
        }
        return best;
    }

    private void plotShape(int u, int v, ShapeModel.Face f, int c) {
        for (int dy = 0; dy < brushSize; dy++)
            for (int dx = 0; dx < brushSize; dx++) {
                int uu = u + dx, vv = v + dy;
                if (uu < f.uMin() || uu >= f.uMax() || vv < f.vMin() || vv >= f.vMax()) continue;
                pixels[vv * shape.texW + uu] = c;
                if (mirror) pixels[vv * shape.texW + (f.uMin() + f.uMax() - 1 - uu)] = c;
            }
    }

    private void fillShape(int u, int v, ShapeModel.Face f, int c) {
        int w = shape.texW, target = pixels[v * w + u];
        if (target == c) return;
        Deque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{u, v});
        while (!q.isEmpty()) {
            int[] p = q.poll();
            if (p[0] < f.uMin() || p[0] >= f.uMax() || p[1] < f.vMin() || p[1] >= f.vMax() || pixels[p[1] * w + p[0]] != target) continue;
            pixels[p[1] * w + p[0]] = c;
            q.add(new int[]{p[0] + 1, p[1]}); q.add(new int[]{p[0] - 1, p[1]});
            q.add(new int[]{p[0], p[1] + 1}); q.add(new int[]{p[0], p[1] - 1});
        }
        if (mirror) {
            int mu = f.uMin() + f.uMax() - 1 - u;
            if (pixels[v * w + mu] != c) fillShape(mu, v, f, c);
        }
    }

    private void applyShapeTool(int[] hit, boolean start, int button) {
        ShapeModel.Face f = shape.faces.get(hit[2]);
        int here = pixels[hit[1] * shape.texW + hit[0]];
        if (button == 1) { setColor(here); return; }
        switch (tool) {
            case BRUSH -> { if (start) { pushUndo(); remember(color); } plotShape(hit[0], hit[1], f, brushColor()); }
            case ERASER -> { if (start) pushUndo(); plotShape(hit[0], hit[1], f, 0); }
            case FILL -> { if (start) { pushUndo(); remember(color); fillShape(hit[0], hit[1], f, brushColor()); } }
            case PICKER -> { if (start) { setColor(here); tool = Tool.BRUSH; refreshButtons(); } }
        }
    }

    private void drawShape(DrawContext ctx, View view, boolean hover, int mouseX, int mouseY) {
        VertexConsumer vc = ((DrawContextAccessor) ctx).paintedvoid$getVertexConsumers().getBuffer(RenderLayer.getGui());
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        List<ShapeModel.Face> order = new ArrayList<>();
        for (ShapeModel.Face f : shape.faces) if (shows(f)) order.add(f);
        order.sort((a, b) -> Float.compare(view.depth(centre(a.p)), view.depth(centre(b.p))));
        int w = shape.texW;
        for (ShapeModel.Face f : order) {
            boolean front = facing(view, f);
            int u0 = f.uMin(), v0 = f.vMin(), cols = f.uMax() - u0, rows = f.vMax() - v0;
            float[][] grid = new float[(cols + 1) * (rows + 1)][];
            for (int y = 0; y <= rows; y++)
                for (int x = 0; x <= cols; x++) grid[y * (cols + 1) + x] = view.project(f.at(u0 + x, v0 + y));
            for (int y = 0; y < rows; y++)
                for (int x = 0; x < cols; x++) {
                    int i = (v0 + y) * w + u0 + x;
                    int p = pixels[i], col;
                    if ((p >>> 24) != 0) col = shade(p | 0xFF000000, f.shade);
                    else if (trace && reference != null && (reference[i] >>> 24) != 0) col = (shade(reference[i], f.shade) & 0xFFFFFF) | 0x90000000;
                    else if (front) col = 0x1CFFFFFF;
                    else continue;
                    quad(vc, m, grid[y * (cols + 1) + x], grid[y * (cols + 1) + x + 1],
                            grid[(y + 1) * (cols + 1) + x + 1], grid[(y + 1) * (cols + 1) + x], col);
                }
            if (front) {
                float[][] c = {view.project(f.p[0]), view.project(f.p[1]), view.project(f.p[2]), view.project(f.p[3])};
                for (int i = 0; i < 4; i++) line(vc, m, c[i], c[(i + 1) % 4], 1f, 0x50FFFFFF);
            }
        }
        if (hover && dragging == 0) {
            int[] hit = pickShape(view, mouseX, mouseY);
            if (hit != null) {
                ShapeModel.Face f = shape.faces.get(hit[2]);
                int s = tool == Tool.BRUSH || tool == Tool.ERASER ? brushSize : 1;
                int ue = Math.min(hit[0] + s, f.uMax()), ve = Math.min(hit[1] + s, f.vMax());
                float[][] c = {view.project(f.at(hit[0], hit[1])), view.project(f.at(ue, hit[1])),
                        view.project(f.at(ue, ve)), view.project(f.at(hit[0], ve))};
                for (int i = 0; i < 4; i++) line(vc, m, c[i], c[(i + 1) % 4], 1.5f, 0xFFFFFF00);
            }
        }
    }

    // ------------------------------------------------------------------ input

    private int[] canvasCell(double mx, double my) {
        if (shape != null) return null;
        int x = (int) Math.floor((mx - canvasX) / cell), y = (int) Math.floor((my - canvasY) / cell);
        return x >= 0 && y >= 0 && x < N && y < N ? new int[]{x, y} : null;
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

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (confirming) { confirming = false; refreshButtons(); }
        if (shape != null && mainView().contains(mx, my)) {
            int[] hit = pickShape(mainView(), mx, my);
            pressX = mx;
            pressY = my;
            previewMoved = false;
            if (hit != null && button == 0) {
                dragging = 1;
                applyShapeTool(hit, true, button);
            } else {
                dragging = 6; // spin (right-click without moving = pick colour)
            }
            return true;
        }
        int[] c = canvasCell(mx, my);
        if (c != null) {
            dragging = 1;
            applyTool(c[0], c[1], true, button);
            return true;
        }
        if (faces > 1 && inPreview(mx, my)) {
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
        for (int i = 0; i < PALETTE.length; i++) {
            int x = pickX + (i % 6) * (sw + 1), y = palY + (i / 6) * (sw + 1);
            if (mx >= x && mx < x + sw && my >= y && my < y + sw) { setColor(PALETTE[i]); return true; }
        }
        int ry = palY + 4 * (sw + 1) + 12;
        for (int i = 0; i < RECENT.size(); i++) {
            int x = pickX + (i % 6) * (sw + 1), y = ry + (i / 6) * (sw + 1);
            if (mx >= x && mx < x + sw && my >= y && my < y + sw) { setColor(RECENT.get(i)); return true; }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == 1 && shape != null) {
            int[] hit = pickShape(mainView(), mx, my);
            if (hit != null && (tool == Tool.BRUSH || tool == Tool.ERASER) && button == 0) applyShapeTool(hit, false, button);
            return true;
        }
        if (dragging == 6) {
            if (Math.abs(mx - pressX) + Math.abs(my - pressY) > 3) previewMoved = true;
            if (previewMoved) {
                sYaw += (float) dx * 1.5f;
                sPitch = Math.clamp(sPitch + (float) dy * 1.5f, -89f, 89f);
            }
            return true;
        }
        if (dragging == 1) {
            int[] c = canvasCell(mx, my);
            if (c != null && (tool == Tool.BRUSH || tool == Tool.ERASER) && button == 0) applyTool(c[0], c[1], false, button);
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
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging == 6 && !previewMoved && button == 1) {
            int[] hit = pickShape(mainView(), mx, my);
            if (hit != null) applyShapeTool(hit, true, 1);
        }
        if (dragging == 4 && !previewMoved) {
            int f = faceAt(mx, my);
            if (f >= 0) selectFace(f);
        }
        dragging = 0;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (hexField.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(keyCode, scanCode, modifiers);
        if (keyCode == GLFW.GLFW_KEY_Z && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) { undo(); return true; }
        if (shape != null && !pieceTabs.isEmpty() && keyCode >= GLFW.GLFW_KEY_1 && keyCode < GLFW.GLFW_KEY_1 + pieceTabs.size()) {
            selectPiece(keyCode - GLFW.GLFW_KEY_1 - 1);
            return true;
        }
        if (shape != null) {
            switch (keyCode) {
                case GLFW.GLFW_KEY_LEFT -> { sYaw -= 15; return true; }
                case GLFW.GLFW_KEY_RIGHT -> { sYaw += 15; return true; }
                case GLFW.GLFW_KEY_UP -> { sPitch = Math.clamp(sPitch - 15, -89f, 89f); return true; }
                case GLFW.GLFW_KEY_DOWN -> { sPitch = Math.clamp(sPitch + 15, -89f, 89f); return true; }
                default -> {}
            }
        }
        if (faces > 1 && keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_6) {
            selectFace(TAB_FACES[keyCode - GLFW.GLFW_KEY_1]);
            return true;
        }
        switch (keyCode) {
            case GLFW.GLFW_KEY_B -> tool = Tool.BRUSH;
            case GLFW.GLFW_KEY_E -> tool = Tool.ERASER;
            case GLFW.GLFW_KEY_F -> tool = Tool.FILL;
            case GLFW.GLFW_KEY_I -> tool = Tool.PICKER;
            case GLFW.GLFW_KEY_M -> mirror = !mirror;
            case GLFW.GLFW_KEY_T -> trace = reference != null && !trace;
            case GLFW.GLFW_KEY_A -> { if (faces > 1) setAllFaces(!allFaces()); }
            default -> { return super.keyPressed(keyCode, scanCode, modifiers); }
        }
        refreshButtons();
        return true;
    }

    // ------------------------------------------------------------------ drawing

    private static int shade(int argb, float s) {
        int r = (int) (((argb >> 16) & 255) * s), g = (int) (((argb >> 8) & 255) * s), b = (int) ((argb & 255) * s);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float[] a, float[] b, float[] c, float[] d, int color) {
        // both windings so it shows whichever way it faces
        vc.vertex(m, a[0], a[1], 0).color(color);
        vc.vertex(m, b[0], b[1], 0).color(color);
        vc.vertex(m, c[0], c[1], 0).color(color);
        vc.vertex(m, d[0], d[1], 0).color(color);
        vc.vertex(m, d[0], d[1], 0).color(color);
        vc.vertex(m, c[0], c[1], 0).color(color);
        vc.vertex(m, b[0], b[1], 0).color(color);
        vc.vertex(m, a[0], a[1], 0).color(color);
    }

    private static void line(VertexConsumer vc, Matrix4f m, float[] a, float[] b, float w, int color) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) return;
        float nx = -dy / len * w / 2, ny = dx / len * w / 2;
        quad(vc, m, new float[]{a[0] + nx, a[1] + ny}, new float[]{b[0] + nx, b[1] + ny},
                new float[]{b[0] - nx, b[1] - ny}, new float[]{a[0] - nx, a[1] - ny}, color);
    }

    private void outline(VertexConsumer vc, Matrix4f m, int f, float w, int color) {
        float[][] c = faceCorners(f);
        for (int i = 0; i < 4; i++) line(vc, m, c[i], c[(i + 1) % 4], w, color);
    }

    private void drawCube(DrawContext ctx, int mouseX, int mouseY) {
        VertexConsumer vc = ((DrawContextAccessor) ctx).paintedvoid$getVertexConsumers().getBuffer(RenderLayer.getGui());
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        // faint wireframe of the hidden edges, so a see-through block still shows its shape
        for (int f = 0; f < 6; f++) if (!faceVisible(f)) outline(vc, m, f, 1f, 0x40FFFFFF);
        float step = 1f / N;
        for (int f = 0; f < 6; f++) {
            if (!faceVisible(f)) continue;
            for (int y = 0; y < N; y++)
                for (int x = 0; x < N; x++) {
                    int p = pixels[f * P + y * N + x];
                    if ((p >>> 24) == 0) continue;
                    float u = x * step, v = y * step;
                    quad(vc, m, project(facePoint(f, u, v)), project(facePoint(f, u + step, v)),
                            project(facePoint(f, u + step, v + step)), project(facePoint(f, u, v + step)),
                            shade(p | 0xFF000000, SHADE[f]));
                }
        }
        for (int f = 0; f < 6; f++) if (faceVisible(f)) outline(vc, m, f, 1f, 0x60FFFFFF);
        int hover = dragging == 0 && inPreview(mouseX, mouseY) ? faceAt(mouseX, mouseY) : -1;
        if (hover >= 0 && (allFaces() || hover != face)) outline(vc, m, hover, 1.5f, 0xFFFFFFFF);
        boolean all = allFaces();
        for (int f = 0; f < 6; f++) {
            if (!linked[f] || !faceVisible(f)) continue;
            if (all) outline(vc, m, f, 1.5f, 0xFF55FF55);
            else outline(vc, m, f, f == face ? 2f : 1.5f, f == face ? 0xFFFFFF00 : 0xFF55DDFF);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        Text name = PaintKeys.displayName(key);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Paint: ").append(name.copy().formatted(Formatting.YELLOW)), width / 2, 8, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Every " + name.getString() + " in the world will look like this - forever.")
                .formatted(Formatting.GRAY), width / 2, 18, 0xFFFFFFFF);

        // which face tab is active
        if (faces > 1) {
            boolean all = allFaces();
            for (int i = 0; i < 6; i++) {
                int f = TAB_FACES[i];
                if (linked[f]) {
                    ButtonWidget t = tabs[i];
                    int col = all ? 0xFF55FF55 : f == face ? 0xFFFFFF00 : 0xFF55DDFF;
                    ctx.drawBorder(t.getX() - 1, t.getY() - 1, t.getWidth() + 2, t.getHeight() + 2, col);
                }
            }
        }

        for (int i = 0; i < pieceTabs.size(); i++) {
            if (i - 1 == piece) {
                ButtonWidget t = pieceTabs.get(i);
                ctx.drawBorder(t.getX() - 1, t.getY() - 1, t.getWidth() + 2, t.getHeight() + 2, 0xFFFFFF00);
            }
        }

        // canvas: checkerboard (= see-through), pixels, trace overlay, grid
        int size = cell * N, o = off();
        if (shape != null) {
            ctx.fill(viewX - 2, viewY - 2, viewX + viewSize + 2, viewY + viewSize + 2, 0xFF000000);
            ctx.fill(viewX, viewY, viewX + viewSize, viewY + viewSize, 0xFF2A2F3A);
            drawShape(ctx, mainView(), true, mouseX, mouseY);
        } else {
        ctx.fill(canvasX - 2, canvasY - 2, canvasX + size + 2, canvasY + size + 2, allFaces() || faces == 1 ? 0xFF000000 : 0xFF3A3A00);
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                int px = canvasX + x * cell, py = canvasY + y * cell;
                int p = pixels[o + y * N + x];
                if ((p >>> 24) != 255) {
                    int h = cell / 2;
                    ctx.fill(px, py, px + cell, py + cell, 0xFF9A9A9A);
                    ctx.fill(px, py, px + h, py + h, 0xFF6E6E6E);
                    ctx.fill(px + h, py + h, px + cell, py + cell, 0xFF6E6E6E);
                }
                if ((p >>> 24) != 0) ctx.fill(px, py, px + cell, py + cell, p);
                if (trace && reference != null && (reference[o + y * N + x] >>> 24) != 0) {
                    ctx.fill(px, py, px + cell, py + cell, (reference[o + y * N + x] & 0xFFFFFF) | 0x70000000);
                }
            }
        if (cell >= 8) {
            for (int i = 1; i < N; i++) {
                ctx.fill(canvasX + i * cell, canvasY, canvasX + i * cell + 1, canvasY + size, 0x22000000);
                ctx.fill(canvasX, canvasY + i * cell, canvasX + size, canvasY + i * cell + 1, 0x22000000);
            }
        }
        if (mirror) ctx.fill(canvasX + size / 2, canvasY - 2, canvasX + size / 2 + 1, canvasY + size + 2, 0x88FF00FF);
        int[] hoverCell = canvasCell(mouseX, mouseY);
        if (hoverCell != null) {
            int hx = canvasX + hoverCell[0] * cell, hy = canvasY + hoverCell[1] * cell, s = cell * (tool == Tool.BRUSH || tool == Tool.ERASER ? brushSize : 1);
            ctx.drawBorder(hx, hy, s, s, 0xFFFFFF00);
        }
        }

        // saturation / value square
        for (int i = 0; i < pickSize; i++) {
            float s = i / (float) (pickSize - 1);
            int top = 0xFF000000 | (Color.HSBtoRGB(hue, s, 1f) & 0xFFFFFF);
            ctx.fillGradient(pickX + i, pickY, pickX + i + 1, pickY + pickSize, top, 0xFF000000);
        }
        int cx = pickX + Math.round(sat * (pickSize - 1)), cy = pickY + Math.round((1 - val) * (pickSize - 1));
        ctx.drawBorder(cx - 2, cy - 2, 5, 5, val > 0.5f ? 0xFF000000 : 0xFFFFFFFF);
        // hue bar
        for (int i = 0; i < pickSize; i++) {
            ctx.fill(pickX + i, hueY, pickX + i + 1, hueY + 8, 0xFF000000 | (Color.HSBtoRGB(i / (float) pickSize, 1f, 1f) & 0xFFFFFF));
        }
        int hx = pickX + Math.round(hue * pickSize);
        ctx.fill(hx - 1, hueY - 1, hx + 1, hueY + 9, 0xFFFFFFFF);
        // opacity bar (liquids): checkerboard fading into the colour
        if (liquid) {
            for (int i = 0; i < pickSize; i += 4) {
                ctx.fill(pickX + i, alphaY, pickX + Math.min(i + 4, pickSize), alphaY + 4, (i / 4) % 2 == 0 ? 0xFF9A9A9A : 0xFF6E6E6E);
                ctx.fill(pickX + i, alphaY + 4, pickX + Math.min(i + 4, pickSize), alphaY + 8, (i / 4) % 2 == 0 ? 0xFF6E6E6E : 0xFF9A9A9A);
            }
            for (int i = 0; i < pickSize; i++) {
                int a = Math.round(255f * i / (pickSize - 1));
                ctx.fill(pickX + i, alphaY, pickX + i + 1, alphaY + 8, (a << 24) | (color & 0xFFFFFF));
            }
            int ax = pickX + Math.round(opacity * (pickSize - 1));
            ctx.fill(ax - 1, alphaY - 1, ax + 1, alphaY + 9, 0xFFFFFFFF);
            ctx.drawText(textRenderer, Math.round(opacity * 100) + "%", pickX + pickSize + 3, alphaY, 0xFFAAAAAA, false);
        }
        // current colour swatch
        int swY = hueY + 13 + extra;
        ctx.fill(pickX - 1, swY, pickX + 23, swY + 16, 0xFF000000);
        ctx.fill(pickX, swY + 1, pickX + 22, swY + 15, 0xFF9A9A9A);
        ctx.fill(pickX, swY + 1, pickX + 11, swY + 8, 0xFF6E6E6E);
        ctx.fill(pickX + 11, swY + 8, pickX + 22, swY + 15, 0xFF6E6E6E);
        ctx.fill(pickX, swY + 1, pickX + 22, swY + 15, brushColor());
        // palette + recent colours
        int sw = 12;
        for (int i = 0; i < PALETTE.length; i++) {
            int x = pickX + (i % 6) * (sw + 1), y = palY + (i / 6) * (sw + 1);
            ctx.fill(x, y, x + sw, y + sw, PALETTE[i]);
        }
        int ry = palY + 4 * (sw + 1) + 12;
        if (!RECENT.isEmpty()) ctx.drawText(textRenderer, "Recent", pickX, ry - 10, 0xFFAAAAAA, false);
        for (int i = 0; i < RECENT.size(); i++) {
            int x = pickX + (i % 6) * (sw + 1), y = ry + (i / 6) * (sw + 1);
            ctx.fill(x, y, x + sw, y + sw, RECENT.get(i));
        }

        // preview column
        if (shape != null) {
            ctx.drawText(textRenderer, "Other side", prevX, canvasY, 0xFFAAAAAA, false);
            ctx.fill(prevX, prevY, prevX + prevSize, prevY + prevSize, 0x40000000);
            drawShape(ctx, new View(prevX, prevY, prevSize, sYaw + 180, sPitch, shapeBounds()), false, mouseX, mouseY);
            int ty = prevY + prevSize + 3;
            String[] help = {"Click the model", "to paint on it.", "Drag empty space", "or right-drag", "to spin it."};
            for (int i = 0; i < help.length && ty + i * 9 + 9 <= doneBtn.getY(); i++)
                ctx.drawText(textRenderer, help[i], prevX, ty + i * 9, i < 2 ? 0xFFFFFF55 : 0xFF777777, false);
        } else if (faces > 1) {
            ctx.drawText(textRenderer, "3D preview", prevX, canvasY, 0xFFAAAAAA, false);
            ctx.fill(prevX, prevY, prevX + prevSize, prevY + prevSize, 0x40000000);
            drawCube(ctx, mouseX, mouseY);
            int ty = prevY + prevSize + 3;
            String editing = allFaces() ? "Editing: all faces" : "Editing: " + linkedNames();
            int ly = ty;
            for (var line : textRenderer.wrapLines(Text.literal(editing), Math.max(60, width - prevX - 4))) {
                ctx.drawText(textRenderer, line, prevX, ly, allFaces() ? 0xFF55FF55 : 0xFFFFFF55, false);
                ly += 9;
            }
            String[] help = {"Drag to spin,", "click a face to edit,", "shift-click for several"};
            for (int i = 0; i < help.length && ly + 2 + i * 9 + 9 <= doneBtn.getY(); i++)
                ctx.drawText(textRenderer, help[i], prevX, ly + 2 + i * 9, 0xFF777777, false);
            int hf = dragging == 0 && inPreview(mouseX, mouseY) ? faceAt(mouseX, mouseY) : -1;
            if (hf >= 0) ctx.drawTooltip(textRenderer, Text.literal(PaintKeys.FACE_NAMES[hf] + " face"), mouseX, mouseY);
        } else {
            // tiled preview (3x3) so you can see how it repeats
            ctx.drawText(textRenderer, "Preview", prevX, canvasY, 0xFFAAAAAA, false);
            int pv = 2, tile = N * pv;
            ctx.fill(prevX - 1, prevY - 1, prevX + tile * 3 + 1, prevY + tile * 3 + 1, 0xFF000000);
            if (liquid) {
                // a stripy background so you can see how see-through the liquid will be
                for (int i = 0; i < tile * 3; i += 8)
                    ctx.fill(prevX + i, prevY, prevX + Math.min(i + 4, tile * 3), prevY + tile * 3, 0xFFD0D0D0);
            }
            for (int ty = 0; ty < 3; ty++)
                for (int tx = 0; tx < 3; tx++)
                    for (int y = 0; y < N; y++)
                        for (int x = 0; x < N; x++) {
                            int p = pixels[y * N + x];
                            if ((p >>> 24) == 0) continue;
                            int ox = prevX + tx * tile + x * pv, oy = prevY + ty * tile + y * pv;
                            ctx.fill(ox, oy, ox + pv, oy + pv, p);
                        }
        }

        if (liquid) {
            int ty = prevY + tile3() + 6;
            ctx.drawText(textRenderer, "Drag the bar under", prevX, ty, 0xFF777777, false);
            ctx.drawText(textRenderer, "the colours to set", prevX, ty + 10, 0xFF777777, false);
            ctx.drawText(textRenderer, "how see-through", prevX, ty + 20, 0xFF777777, false);
            ctx.drawText(textRenderer, "it is", prevX, ty + 30, 0xFF777777, false);
        }
        int used = Math.max(canvasY + cell * N + 2, palY + 6 * 13 + 14);
        if (used < height - 11)
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shape != null
                    ? (pieceTabs.isEmpty() ? "Right-click = pick colour  |  arrow keys = turn"
                    : "Right-click = pick colour  |  keys 1-5 = pieces  |  arrow keys = turn")
                    : faces > 1
                    ? "Right-click = pick colour  |  1-6 = faces, shift = several, A = all"
                    : "Right-click a pixel = pick its colour").formatted(Formatting.DARK_GRAY), width / 2, height - 10, 0xFFFFFFFF);
    }

    private static int tile3() {
        return N * 2 * 3;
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
        syncAll();
    }

    /** Fills the canvas with the brush (so the screenshot shows the opacity bar in use). */
    public void testOpacityDrag() {
        opacity = 0.6f;
        Arrays.fill(pixels, brushColor());
    }

    public void testSubmit() {
        confirming = true;
        done();
    }

    public Identifier testKey() { return key; }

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
        mouseClicked(mx, my, 0);
        mouseReleased(mx, my, 0);
        int changed = 0;
        for (int i = 0; i < pixels.length; i++) if (pixels[i] != before[i]) changed++;
        return changed;
    }

    /** A 2-pixel-wide diagonal stick shape on a see-through background. */
    public void testStick(int a, int b) {
        java.util.Arrays.fill(pixels, 0);
        for (int i = 1; i < N - 1; i++) {
            pixels[(N - 1 - i) * N + i] = i % 2 == 0 ? a : b;
            pixels[(N - 1 - i) * N + i + 1] = b;
        }
    }

    public boolean isFresh() {
        return !submitted;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
