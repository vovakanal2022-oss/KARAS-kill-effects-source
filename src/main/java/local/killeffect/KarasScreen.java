package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Settings screen of KARAS-kill-effects: fully custom drawn, mouse driven. */
public final class KarasScreen
extends Screen {
    private static final int ACCENT = 0xFFFF7A1A;
    private static final int ACCENT_DIM = 0xFF9A4A10;
    private static final int PANEL = 0xF2101317;
    private static final int PANEL_EDGE = 0xFF2B313A;
    private static final int ROW = 0xFF1A1F26;
    private static final int ROW_HOVER = 0xFF252C36;
    private static final int TEXT = 0xFFE8ECF1;
    private static final int TEXT_DIM = 0xFF8D97A5;
    private static final int GOOD = 0xFF5BD46A;
    private static final int BAD = 0xFFE0564A;
    private static final String[] EFFECT_KEYS = new String[]{"shahed", "ballistic", "fpv", "karas", "shark", "tck", "random"};
    private static final String[] TAB_KEYS = new String[]{"effect", "graphics", "sound"};

    private final Screen parent;
    private final List<Control> controls = new ArrayList<Control>();
    private Control dragging;
    private int mouseX;
    private int mouseY;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private long openedAt;
    private static int tab;
    private boolean rebuild;
    private int[] previewBox;
    private int statsY = -1;
    private int[] previewColor = new int[0];
    private float[] previewDepth = new float[0];
    private final double[] previewX = new double[4];
    private final double[] previewY = new double[4];

    public KarasScreen(Screen parent) {
        super(Component.literal(Karas.NAME));
        this.parent = parent;
    }

    /** Opens the settings screen; {@code parent} is shown again when it closes (may be null). */
    public static void open(Screen parent) {
        Ui.setScreen(new KarasScreen(parent));
    }

    @Override
    protected void init() {
        this.openedAt = System.nanoTime();
        this.panelWidth = Math.min(404, this.width - 12);
        this.panelHeight = Math.min(236, this.height - 8);
        this.left = (this.width - this.panelWidth) / 2;
        this.top = (this.height - this.panelHeight) / 2;
        this.build();
    }

    /** (Re)creates the controls of the current tab. */
    private void build() {
        this.controls.clear();
        this.dragging = null;
        this.previewBox = null;
        this.statsY = -1;
        int pad = 8;
        int gap = 4;
        int x = this.left + pad;
        int width = this.panelWidth - pad * 2;
        int tabWidth = Math.min(84, (width - gap * 2) / 3);
        for (int i = 0; i < 3; ++i) {
            int index = i;
            this.controls.add(new Tab(x + (tabWidth + gap) * i, this.top + 29, tabWidth, 15, TAB_KEYS[i], () -> tab == index, () -> {
                tab = index;
                this.rebuild = true;
            }));
        }
        int y = this.top + 50;
        int rowHeight = 16;
        int step = 18;
        int columnGap = 8;
        int column = (width - columnGap) / 2;
        int x2 = x + column + columnGap;
        switch (tab) {
            case 0 -> {
                int tileWidth = (column - gap) / 2;
                for (int i = 0; i < EFFECT_KEYS.length; ++i) {
                    int choice = i;
                    this.controls.add(new Tile(x + (tileWidth + gap) * (i % 2), y + 29 * (i / 2), i % 2 == 0 ? tileWidth : column - tileWidth - gap, 26, EFFECT_KEYS[i], () -> KarasConfig.effect == choice, () -> KarasConfig.effect = choice));
                }
                this.controls.add(new Chips(x, y + 29 * 4 + 2, column, rowHeight));
                int previewHeight = Math.max(40, Math.min(84, this.panelHeight - 152));
                this.previewBox = new int[]{x2, y, column, previewHeight};
                int row = y + previewHeight + 4;
                this.controls.add(new Toggle(x2, row, column, rowHeight, "enabled", () -> KarasConfig.enabled, value -> KarasConfig.enabled = value));
                this.controls.add(new Cycle(x2, row += step, column, rowHeight, "targets", 2, () -> KarasConfig.targets, value -> KarasConfig.targets = value));
                this.controls.add(new Toggle(x2, row += step, column, rowHeight, "own_death", () -> KarasConfig.ownDeath, value -> KarasConfig.ownDeath = value));
            }
            case 1 -> {
                int presetWidth = (width - gap * 2) / 3;
                for (int i = 0; i < 3; ++i) {
                    int preset = i;
                    this.controls.add(new Action(x + (presetWidth + gap) * i, y, i == 2 ? width - (presetWidth + gap) * 2 : presetWidth, rowHeight, "preset" + i, false, () -> {
                        KarasConfig.applyPreset(preset);
                        KarasConfig.save();
                    }));
                }
                int row = y + 21;
                this.controls.add(new Cycle(x, row, column, rowHeight, "quality", 6, () -> KarasConfig.quality, value -> KarasConfig.quality = value));
                this.controls.add(new Slider(x, row += step, column, rowHeight, "max", 1, 16, 1, "", () -> KarasConfig.maxEffects, value -> KarasConfig.maxEffects = value));
                this.controls.add(new Slider(x, row += step, column, rowHeight, "distance", 32, 256, 16, "", () -> KarasConfig.renderDistance, value -> KarasConfig.renderDistance = value));
                this.controls.add(new Slider(x, row += step, column, rowHeight, "blast_size", 50, 200, 10, "%", () -> KarasConfig.blastSize, value -> KarasConfig.blastSize = value));
                row = y + 21;
                this.controls.add(new Toggle(x2, row, column, rowHeight, "scorch", () -> KarasConfig.groundScorch, value -> KarasConfig.groundScorch = value));
                this.controls.add(new Toggle(x2, row += step, column, rowHeight, "debris", () -> KarasConfig.debris, value -> KarasConfig.debris = value));
                this.controls.add(new Toggle(x2, row += step, column, rowHeight, "smoke", () -> KarasConfig.smoke, value -> KarasConfig.smoke = value));
                this.controls.add(new Toggle(x2, row += step, column, rowHeight, "replay", () -> KarasConfig.victimReplay, value -> KarasConfig.victimReplay = value));
                this.statsY = row + step + 4;
            }
            default -> {
                int row = y;
                this.controls.add(new Slider(x, row, width, rowHeight, "volume", 0, 100, 5, "%", () -> KarasConfig.volume, value -> KarasConfig.volume = value));
                this.controls.add(new Slider(x, row += step, width, rowHeight, "volume_approach", 0, 100, 5, "%", () -> KarasConfig.volumeApproach, value -> KarasConfig.volumeApproach = value));
                this.controls.add(new Slider(x, row += step, width, rowHeight, "volume_blast", 0, 100, 5, "%", () -> KarasConfig.volumeBlast, value -> KarasConfig.volumeBlast = value));
                this.controls.add(new Toggle(x, row += step, width, rowHeight, "debris_sounds", () -> KarasConfig.debrisSounds, value -> KarasConfig.debrisSounds = value));
            }
        }
        int buttonY = this.top + this.panelHeight - 24;
        int buttonWidth = (width - gap * 2) / 3;
        this.controls.add(new Action(x, buttonY, buttonWidth, 18, "test", true, () -> {
            KarasConfig.save();
            Ui.setScreen(null);
            Port26Client.preview(Minecraft.getInstance());
        }));
        this.controls.add(new Action(x + buttonWidth + gap, buttonY, buttonWidth, 18, "reset", false, KarasConfig::reset));
        this.controls.add(new Action(x + (buttonWidth + gap) * 2, buttonY, width - (buttonWidth + gap) * 2, 18, "done", false, this::onClose));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (this.rebuild) {
            this.rebuild = false;
            this.build();
        }
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (this.dragging != null) {
            this.dragging.drag(mouseX);
        }
        int x = this.left;
        int y = this.top;
        int w = this.panelWidth;
        int h = this.panelHeight;
        // drop shadow, body, frame
        Ui.fill(g, x + 3, y + 4, x + w + 3, y + h + 4, 0x66000000);
        Ui.fill(g, x, y, x + w, y + h, PANEL);
        Ui.frame(g, x, y, x + w, y + h, PANEL_EDGE);
        // header with an animated accent line
        Ui.gradient(g, x + 1, y + 1, x + w - 1, y + 24, 0xFF2C1B0D, 0xFF14181D);
        double seconds = (double)(System.nanoTime() - this.openedAt) * 1.0E-9;
        float pulse = 0.5f + 0.5f * (float)Math.sin(seconds * 2.2);
        Ui.fill(g, x + 1, y + 24, x + w - 1, y + 25, Ui.mix(ACCENT_DIM, ACCENT, pulse));
        Ui.fill(g, x + 8, y + 7, x + 11, y + 18, ACCENT);
        Ui.text(g, this.font, Component.literal(Karas.NAME), x + 16, y + 8, 0xFFFFFFFF);
        Ui.right(g, this.font, Component.translatable("karas.subtitle"), x + w - 8, y + 8, TEXT_DIM);
        Ui.fill(g, x + 8, y + 45, x + w - 8, y + 46, PANEL_EDGE);
        Control hovered = null;
        for (Control control : this.controls) {
            boolean hover = this.dragging == null ? control.contains(mouseX, mouseY) : control == this.dragging;
            control.draw(g, hover);
            if (hover) {
                hovered = control;
            }
        }
        try {
            if (this.previewBox != null) {
                this.drawPreview(g, seconds);
            }
            if (this.statsY >= 0) {
                this.drawStats(g);
            }
        } catch (Throwable throwable) {
            // decorative parts must never take the menu down
            this.previewBox = null;
            this.statsY = -1;
        }
        // hint line for the control under the cursor
        int hintY = this.top + this.panelHeight - 37;
        Component hint = hovered == null ? Component.translatable("karas.hint") : Component.translatable(hovered.hintKey());
        Ui.centered(g, this.font, hint, x + w / 2, hintY, TEXT_DIM);
    }

    /** Slowly rotating 3D view of the selected model, drawn as a depth-sorted cloud of shaded points. */
    private void drawPreview(GuiGraphicsExtractor g, double seconds) {
        int bx = this.previewBox[0];
        int by = this.previewBox[1];
        int bw = this.previewBox[2];
        int bh = this.previewBox[3];
        Ui.gradient(g, bx, by, bx + bw, by + bh, 0xFF5E7894, 0xFF27313D);
        Ui.frame(g, bx, by, bx + bw, by + bh, PANEL_EDGE);
        StrikeKind[] kinds = StrikeKind.values();
        int choice = KarasConfig.effect;
        StrikeKind kind = choice >= 0 && choice < kinds.length ? kinds[choice] : kinds[(int)(seconds / 2.5) % kinds.length];
        FaceBatch batch;
        try {
            batch = kind.airframeBatch();
        } catch (Throwable throwable) {
            return;
        }
        // tiny software rasteriser: flat shaded faces into a z-buffered grid of GUI pixels
        int gw = bw - 2;
        int gh = bh - 2;
        if (this.previewColor.length < gw * gh) {
            this.previewColor = new int[gw * gh];
            this.previewDepth = new float[gw * gh];
        }
        int[] colors = this.previewColor;
        float[] depths = this.previewDepth;
        java.util.Arrays.fill(colors, 0, gw * gh, 0);
        java.util.Arrays.fill(depths, 0, gw * gh, Float.NEGATIVE_INFINITY);
        int count = batch.count;
        double extent = 0.0;
        for (int i = 0; i < count * 12; i += 3) {
            double vx = batch.vertices[i], vy = batch.vertices[i + 1], vz = batch.vertices[i + 2];
            extent = Math.max(extent, vx * vx + vy * vy + vz * vz);
        }
        extent = Math.sqrt(extent);
        if (extent <= 0.0) {
            return;
        }
        double yaw = seconds * 0.7;
        double pitch = 0.42;
        double cosY = Math.cos(yaw), sinY = Math.sin(yaw), cosP = Math.cos(pitch), sinP = Math.sin(pitch);
        double scale = Math.min((double)gw * 0.48, (double)gh * 0.9) / extent;
        double centerX = (double)gw * 0.5;
        double centerY = (double)gh * 0.5;
        Vec3 light = ShahedVisual.LIGHT;
        double[] sx = this.previewX;
        double[] sy = this.previewY;
        for (int i = 0; i < count; ++i) {
            double depth = 0.0;
            for (int k = 0; k < 4; ++k) {
                int v = i * 12 + k * 3;
                double px = batch.vertices[v], py = batch.vertices[v + 1], pz = batch.vertices[v + 2];
                double rx = px * cosY + pz * sinY;
                double rz = -px * sinY + pz * cosY;
                sx[k] = centerX + rx * scale;
                sy[k] = centerY - (py * cosP - rz * sinP) * scale;
                depth += py * sinP + rz * cosP;
            }
            float z = (float)(depth * 0.25);
            double nx0 = batch.normals[i * 3], ny0 = batch.normals[i * 3 + 1], nz0 = batch.normals[i * 3 + 2];
            double nrx = nx0 * cosY + nz0 * sinY;
            double nrz = -nx0 * sinY + nz0 * cosY;
            double ny = ny0 * cosP - nrz * sinP;
            double nz = ny0 * sinP + nrz * cosP;
            int c = i * 3;
            int color = ShahedPaint.shade(batch.dust[i], batch.seams[i], 0.0, batch.material[i], 0, batch.centers[c], batch.centers[c + 1], batch.centers[c + 2], nrx, ny, nz, 0.0, 0.0, 1.0, light.x, light.y, light.z, false, 1.0, 255, -1.0, 0.0, 0.0, 0.0, 0.0);
            // lift the darkest paints a little so black airframes stay readable, and merge near-equal colours
            int r = Math.min(255, (color >> 16 & 0xFF) + 14) & 0xF8;
            int gr = Math.min(255, (color >> 8 & 0xFF) + 14) & 0xF8;
            int b = Math.min(255, (color & 0xFF) + 16) & 0xF8;
            color = 0xFF000000 | r << 16 | gr << 8 | b;
            KarasScreen.triangle(colors, depths, gw, gh, sx[0], sy[0], sx[1], sy[1], sx[2], sy[2], z, color);
            KarasScreen.triangle(colors, depths, gw, gh, sx[0], sy[0], sx[2], sy[2], sx[3], sy[3], z, color);
        }
        for (int row = 0; row < gh; ++row) {
            int start = 0;
            int base = row * gw;
            while (start < gw) {
                int color = colors[base + start];
                int end = start + 1;
                while (end < gw && colors[base + end] == color) {
                    ++end;
                }
                if (color != 0) {
                    Ui.fill(g, bx + 1 + start, by + 1 + row, bx + 1 + end, by + 2 + row, color);
                }
                start = end;
            }
        }
        Ui.text(g, this.font, Component.translatable("karas.effect." + kind.key), bx + 5, by + 4, 0xFFFFFFFF);
    }

    private static void triangle(int[] colors, float[] depths, int w, int h, double ax, double ay, double bx, double by, double cx, double cy, float z, int color) {
        double area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        if (Math.abs(area) < 1.0E-9) {
            return;
        }
        int minX = Math.max(0, (int)Math.floor(Math.min(ax, Math.min(bx, cx))));
        int maxX = Math.min(w - 1, (int)Math.ceil(Math.max(ax, Math.max(bx, cx))));
        int minY = Math.max(0, (int)Math.floor(Math.min(ay, Math.min(by, cy))));
        int maxY = Math.min(h - 1, (int)Math.ceil(Math.max(ay, Math.max(by, cy))));
        double sign = area > 0.0 ? 1.0 : -1.0;
        for (int y = minY; y <= maxY; ++y) {
            double py = (double)y + 0.5;
            for (int x = minX; x <= maxX; ++x) {
                double px = (double)x + 0.5;
                double e0 = ((bx - ax) * (py - ay) - (by - ay) * (px - ax)) * sign;
                double e1 = ((cx - bx) * (py - by) - (cy - by) * (px - bx)) * sign;
                double e2 = ((ax - cx) * (py - cy) - (ay - cy) * (px - cx)) * sign;
                if (e0 < 0.0 || e1 < 0.0 || e2 < 0.0) continue;
                int index = y * w + x;
                if (z <= depths[index]) continue;
                depths[index] = z;
                colors[index] = color;
            }
        }
    }

    /** Live load read-out on the graphics tab. */
    private void drawStats(GuiGraphicsExtractor g) {
        int x = this.left + 8;
        int w = this.panelWidth - 16;
        int y = this.statsY;
        if (y + 14 > this.top + this.panelHeight - 40) {
            return;
        }
        Ui.fill(g, x, y, x + w, y + 14, 0xFF161A20);
        Ui.fill(g, x, y, x + 2, y + 14, GOOD);
        double frame = KillEffectRenderer.frameMillis();
        int fps = frame > 0.0 ? (int)Math.round(1000.0 / frame) : 0;
        int cx = x + 7;
        cx = this.stat(g, "karas.stat.fps", Integer.toString(fps), cx, y + 3);
        cx = this.stat(g, "karas.stat.mod", String.format(java.util.Locale.ROOT, "%.2f", KillEffectRenderer.modMillis()), cx, y + 3);
        cx = this.stat(g, "karas.stat.active", KillEffectRenderer.drawnCount() + "/" + KillEffectRenderer.activeCount(), cx, y + 3);
        this.stat(g, "karas.stat.fire", Math.round(KarasConfig.fireQuality() * 100.0f) + "%", cx, y + 3);
    }

    private int stat(GuiGraphicsExtractor g, String key, String value, int x, int y) {
        Component label = Component.translatable(key);
        Ui.text(g, this.font, label, x, y, TEXT_DIM);
        x += Ui.width(this.font, label) + 4;
        Component number = Component.literal(value);
        Ui.text(g, this.font, number, x, y, 0xFFFFC38A);
        return x + Ui.width(this.font, number) + 12;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Control control : this.controls) {
            if (!control.contains(this.mouseX, this.mouseY)) continue;
            control.click(this.mouseX);
            if (control instanceof Slider) {
                this.dragging = control;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dragging != null) {
            this.dragging = null;
            KarasConfig.save();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        for (Control control : this.controls) {
            if (!control.contains(this.mouseX, this.mouseY)) continue;
            control.scroll(vertical > 0.0 ? 1 : (vertical < 0.0 ? -1 : 0));
            return true;
        }
        return false;
    }

    @Override
    public void removed() {
        KarasConfig.save();
        super.removed();
    }

    @Override
    public void onClose() {
        KarasConfig.save();
        if (!Ui.setScreen(this.parent)) {
            super.onClose();
        }
    }

    public boolean isPauseScreen() {
        return false;
    }

    private abstract class Control {
        final int x;
        final int y;
        final int w;
        final int h;
        final String key;

        Control(int x, int y, int w, int h, String key) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.key = key;
        }

        boolean contains(int mx, int my) {
            return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
        }

        String hintKey() {
            return "karas.opt." + this.key + ".tip";
        }

        abstract void draw(GuiGraphicsExtractor g, boolean hover);

        abstract void click(int mx);

        void drag(int mx) {
        }

        void scroll(int direction) {
        }

        void row(GuiGraphicsExtractor g, boolean hover) {
            Ui.fill(g, this.x, this.y, this.x + this.w, this.y + this.h, hover ? ROW_HOVER : ROW);
            Ui.fill(g, this.x, this.y, this.x + 2, this.y + this.h, hover ? ACCENT : PANEL_EDGE);
            Ui.text(g, KarasScreen.this.font, Component.translatable("karas.opt." + this.key), this.x + 7, this.y + (this.h - 8) / 2, TEXT);
        }
    }

    private final class Tile
    extends Control {
        private final BooleanSupplier selected;
        private final Runnable select;

        Tile(int x, int y, int w, int h, String key, BooleanSupplier selected, Runnable select) {
            super(x, y, w, h, key);
            this.selected = selected;
            this.select = select;
        }

        @Override
        String hintKey() {
            return "karas.effect." + this.key + ".tip";
        }

        @Override
        void draw(GuiGraphicsExtractor g, boolean hover) {
            boolean on = this.selected.getAsBoolean();
            if (on) {
                Ui.gradient(g, this.x, this.y, this.x + this.w, this.y + this.h, 0xFF4A2A0E, 0xFF2A1A0C);
            } else {
                Ui.fill(g, this.x, this.y, this.x + this.w, this.y + this.h, hover ? ROW_HOVER : ROW);
            }
            Ui.frame(g, this.x, this.y, this.x + this.w, this.y + this.h, on ? ACCENT : (hover ? ACCENT_DIM : PANEL_EDGE));
            Ui.fill(g, this.x + 5, this.y + 5, this.x + 8, this.y + this.h - 5, on ? ACCENT : PANEL_EDGE);
            Ui.text(g, KarasScreen.this.font, Component.translatable("karas.effect." + this.key), this.x + 13, this.y + 4, on ? 0xFFFFFFFF : TEXT);
            Ui.text(g, KarasScreen.this.font, Component.translatable("karas.effect." + this.key + ".desc"), this.x + 13, this.y + 14, on ? 0xFFFFC38A : TEXT_DIM);
        }

        @Override
        void click(int mx) {
            this.select.run();
            KarasConfig.save();
        }
    }

    private final class Tab
    extends Control {
        private final BooleanSupplier selected;
        private final Runnable select;

        Tab(int x, int y, int w, int h, String key, BooleanSupplier selected, Runnable select) {
            super(x, y, w, h, key);
            this.selected = selected;
            this.select = select;
        }

        @Override
        String hintKey() {
            return "karas.tab." + this.key + ".tip";
        }

        @Override
        void draw(GuiGraphicsExtractor g, boolean hover) {
            boolean on = this.selected.getAsBoolean();
            Ui.fill(g, this.x, this.y, this.x + this.w, this.y + this.h, on ? 0xFF2A1A0C : (hover ? ROW_HOVER : ROW));
            Ui.fill(g, this.x, this.y + this.h - 2, this.x + this.w, this.y + this.h, on ? ACCENT : (hover ? ACCENT_DIM : PANEL_EDGE));
            Ui.centered(g, KarasScreen.this.font, Component.translatable("karas.tab." + this.key), this.x + this.w / 2, this.y + 3, on ? 0xFFFFFFFF : TEXT_DIM);
        }

        @Override
        void click(int mx) {
            this.select.run();
        }
    }

    /** Which effects take part in the random choice: three clickable chips in one row. */
    private final class Chips
    extends Control {
        Chips(int x, int y, int w, int h) {
            super(x, y, w, h, "pool");
        }

        private static final int CHIP = 16;
        private static final int COUNT = 6;

        private int chipLeft(int index) {
            return this.x + this.w - 4 - (CHIP + 3) * (COUNT - index) + 3;
        }

        private boolean get(int index) {
            return switch (index) {
                case 0 -> KarasConfig.poolShahed;
                case 1 -> KarasConfig.poolBallistic;
                case 2 -> KarasConfig.poolFpv;
                case 3 -> KarasConfig.poolKaras;
                case 4 -> KarasConfig.poolShark;
                default -> KarasConfig.poolVan;
            };
        }

        @Override
        void draw(GuiGraphicsExtractor g, boolean hover) {
            this.row(g, hover);
            for (int i = 0; i < COUNT; ++i) {
                boolean on = this.get(i);
                int cx = this.chipLeft(i);
                Ui.fill(g, cx, this.y + 2, cx + CHIP, this.y + this.h - 2, on ? 0xFF4A2A0E : 0xFF20252C);
                Ui.frame(g, cx, this.y + 2, cx + CHIP, this.y + this.h - 2, on ? ACCENT : PANEL_EDGE);
                Ui.centered(g, KarasScreen.this.font, Component.translatable("karas.opt.pool." + i), cx + CHIP / 2 + 1, this.y + 4, on ? 0xFFFFFFFF : TEXT_DIM);
            }
        }

        @Override
        void click(int mx) {
            for (int i = 0; i < COUNT; ++i) {
                int cx = this.chipLeft(i);
                if (mx < cx || mx >= cx + CHIP) continue;
                switch (i) {
                    case 0 -> KarasConfig.poolShahed = !KarasConfig.poolShahed;
                    case 1 -> KarasConfig.poolBallistic = !KarasConfig.poolBallistic;
                    case 2 -> KarasConfig.poolFpv = !KarasConfig.poolFpv;
                    case 3 -> KarasConfig.poolKaras = !KarasConfig.poolKaras;
                    case 4 -> KarasConfig.poolShark = !KarasConfig.poolShark;
                    default -> KarasConfig.poolVan = !KarasConfig.poolVan;
                }
                KarasConfig.save();
            }
        }
    }

    private final class Toggle
    extends Control {
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;

        Toggle(int x, int y, int w, int h, String key, BooleanSupplier get, Consumer<Boolean> set) {
            super(x, y, w, h, key);
            this.get = get;
            this.set = set;
        }

        @Override
        void draw(GuiGraphicsExtractor g, boolean hover) {
            this.row(g, hover);
            boolean on = this.get.getAsBoolean();
            int sw = 22;
            int sx = this.x + this.w - sw - 5;
            int sy = this.y + (this.h - 8) / 2;
            Ui.fill(g, sx, sy, sx + sw, sy + 8, on ? 0xFF245C2C : 0xFF4A2522);
            Ui.frame(g, sx, sy, sx + sw, sy + 8, on ? GOOD : BAD);
            int knob = on ? sx + sw - 9 : sx + 1;
            Ui.fill(g, knob, sy + 1, knob + 8, sy + 7, on ? GOOD : BAD);
        }

        @Override
        void click(int mx) {
            this.set.accept(!this.get.getAsBoolean());
            KarasConfig.save();
        }
    }

    private final class Cycle
    extends Control {
        private final int count;
        private final IntSupplier get;
        private final IntConsumer set;

        Cycle(int x, int y, int w, int h, String key, int count, IntSupplier get, IntConsumer set) {
            super(x, y, w, h, key);
            this.count = count;
            this.get = get;
            this.set = set;
        }

        @Override
        void draw(GuiGraphicsExtractor g, boolean hover) {
            this.row(g, hover);
            int value = Math.clamp(this.get.getAsInt(), 0, this.count - 1);
            Ui.right(g, KarasScreen.this.font, Component.translatable("karas.opt." + this.key + "." + value), this.x + this.w - 6, this.y + (this.h - 8) / 2, 0xFFFFC38A);
        }

        @Override
        void click(int mx) {
            this.scroll(1);
        }

        @Override
        void scroll(int direction) {
            this.set.accept(Math.floorMod(this.get.getAsInt() + direction, this.count));
            KarasConfig.save();
        }
    }

    private final class Slider
    extends Control {
        private final int min;
        private final int max;
        private final int step;
        private final String suffix;
        private final IntSupplier get;
        private final IntConsumer set;

        Slider(int x, int y, int w, int h, String key, int min, int max, int step, String suffix, IntSupplier get, IntConsumer set) {
            super(x, y, w, h, key);
            this.min = min;
            this.max = max;
            this.step = step;
            this.suffix = suffix;
            this.get = get;
            this.set = set;
        }

        private int trackLeft() {
            return this.x + this.w - 98;
        }

        private int trackRight() {
            return this.x + this.w - 36;
        }

        @Override
        void draw(GuiGraphicsExtractor g, boolean hover) {
            this.row(g, hover);
            int value = Math.clamp(this.get.getAsInt(), this.min, this.max);
            int tl = this.trackLeft();
            int tr = this.trackRight();
            int ty = this.y + this.h / 2 - 1;
            int fill = tl + (tr - tl) * (value - this.min) / (this.max - this.min);
            Ui.fill(g, tl, ty, tr, ty + 2, 0xFF3A424E);
            Ui.fill(g, tl, ty, fill, ty + 2, ACCENT);
            Ui.fill(g, fill - 2, ty - 3, fill + 2, ty + 5, hover ? 0xFFFFFFFF : 0xFFFFC38A);
            Ui.right(g, KarasScreen.this.font, Component.literal(value + this.suffix), this.x + this.w - 5, this.y + (this.h - 8) / 2, 0xFFFFC38A);
        }

        @Override
        void click(int mx) {
            this.drag(mx);
        }

        @Override
        void drag(int mx) {
            int tl = this.trackLeft();
            int tr = this.trackRight();
            float t = Math.clamp((float)(mx - tl) / (float)(tr - tl), 0.0f, 1.0f);
            int raw = this.min + Math.round(t * (float)(this.max - this.min));
            int snapped = this.min + Math.round((float)(raw - this.min) / (float)this.step) * this.step;
            this.set.accept(Math.clamp(snapped, this.min, this.max));
        }

        @Override
        void scroll(int direction) {
            this.set.accept(Math.clamp(this.get.getAsInt() + direction * this.step, this.min, this.max));
            KarasConfig.save();
        }
    }

    private final class Action
    extends Control {
        private final boolean primary;
        private final Runnable action;

        Action(int x, int y, int w, int h, String key, boolean primary, Runnable action) {
            super(x, y, w, h, key);
            this.primary = primary;
            this.action = action;
        }

        @Override
        String hintKey() {
            return "karas.btn." + this.key + ".tip";
        }

        @Override
        void draw(GuiGraphicsExtractor g, boolean hover) {
            if (this.primary) {
                Ui.gradient(g, this.x, this.y, this.x + this.w, this.y + this.h, hover ? 0xFFFF8E3A : ACCENT, hover ? 0xFFD9600F : 0xFFB8500C);
            } else {
                Ui.fill(g, this.x, this.y, this.x + this.w, this.y + this.h, hover ? ROW_HOVER : ROW);
            }
            Ui.frame(g, this.x, this.y, this.x + this.w, this.y + this.h, this.primary ? 0xFFFFB070 : (hover ? ACCENT : PANEL_EDGE));
            Ui.centered(g, KarasScreen.this.font, Component.translatable("karas.btn." + this.key), this.x + this.w / 2, this.y + (this.h - 8) / 2, this.primary ? 0xFF1A0E04 : TEXT);
        }

        @Override
        void click(int mx) {
            this.action.run();
        }
    }
}
