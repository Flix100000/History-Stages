package net.bananemdnsa.historystages.client.editor.graph.preview;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.opengl.GL11;

import java.util.List;
import java.util.function.Consumer;

/**
 * The preview area of a look editor: panning and zooming, the frame around the part a setting
 * belongs to, and the acted-out {@link PreviewDemo demos}. What is drawn comes from a {@link Scene}.
 */
public final class PreviewPane {

    /** Movement below this, in pixels, still counts as a click rather than a drag. */
    private static final int CLICK_SLOP = 4;
    /** A second click within this time is a double click, so a single one waits that long. */
    private static final long DOUBLE_CLICK_MS = 250;
    private static final int FRAME = 0xFFFFCC00;

    public interface Scene {

        /** @param saved draw what is saved instead of what is being edited */
        void render(GuiGraphics g, Font font, boolean saved, int x, int y, int w, int h,
                    int mouseX, int mouseY, float partialTick);

        /** The editor tab the thing under the point belongs to, or null. */
        default String partAt(double mx, double my) {
            return null;
        }

        /** The boxes ({x, y, w, h}) a tab's settings change, as last drawn. */
        default List<int[]> partRects(String tab) {
            return List.of();
        }

        /** Where a demonstrated mouse pointer goes ({x, y}), or null while that is out of sight. */
        default int[] pointAt() {
            return null;
        }

        /** Holds the map at this zoom from now on; NaN goes back to where it was. */
        default void sweep(float zoom) {
        }

        default void pan(double dx, double dy) {
        }

        default void settle() {
        }

        default void zoom(double mx, double my, double notches) {
        }

        /** Fits the whole sample into view again. */
        default void fit() {
        }
    }

    private final Scene scene;
    private final Consumer<String> onPart;

    private boolean large;
    private boolean saved;
    private String highlight;
    private PreviewDemo demo = PreviewDemo.NONE;
    private int demoThreshold;
    private long demoStart;

    private int x, y, w, h;
    private boolean pressed;
    private boolean dragged;
    private double pressX, pressY;
    private long lastClick;
    private String pendingPart;

    /** @param onPart told the tab of a part the author clicked */
    public PreviewPane(Scene scene, Consumer<String> onPart) {
        this.scene = scene;
        this.onPart = onPart;
    }

    /** Whether the preview takes the whole window and the settings are out of the way. */
    public boolean isLarge() {
        return large;
    }

    public void setLarge(boolean large) {
        this.large = large;
    }

    public boolean showsSaved() {
        return saved;
    }

    public void setSaved(boolean saved) {
        this.saved = saved;
    }

    /** Frames the parts this tab's settings change; null for no frame. */
    public void setHighlight(String tab) {
        this.highlight = tab;
    }

    /** @param threshold the zoom limit in percent a {@link PreviewDemo#ZOOM_SWEEP} crosses */
    public void setDemo(PreviewDemo demo, int threshold) {
        PreviewDemo next = demo == null ? PreviewDemo.NONE : demo;
        if (next != this.demo) demoStart = System.currentTimeMillis();
        this.demo = next;
        this.demoThreshold = threshold;
    }

    public void render(GuiGraphics g, Font font, int x, int y, int w, int h, int mouseX, int mouseY, float partialTick) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        long now = System.currentTimeMillis();
        if (pendingPart != null && now - lastClick >= DOUBLE_CLICK_MS) {
            String part = pendingPart;
            pendingPart = null;
            onPart.accept(part);
        }

        // The author's own mouse always wins over a demonstration.
        boolean acting = !pressed && !contains(mouseX, mouseY);
        scene.sweep(acting && demo == PreviewDemo.ZOOM_SWEEP
                ? PreviewDemo.sweepZoom(demoThreshold, now - demoStart) : Float.NaN);
        int[] pointer = acting && demo == PreviewDemo.POINT_AT_STAGE ? scene.pointAt() : null;
        scene.render(g, font, saved, x, y, w, h, pointer != null ? pointer[0] : mouseX,
                pointer != null ? pointer[1] : mouseY, partialTick);

        g.enableScissor(x, y, x + w, y + h);
        g.pose().pushPose();
        // Above the item icons, the legend and the stage tooltip.
        g.pose().translate(0, 0, 500);
        if (highlight != null && !saved) {
            for (int[] r : scene.partRects(highlight)) frame(g, r);
        }
        if (pointer != null) pointer(g, pointer[0], pointer[1]);
        g.pose().popPose();
        // Pickers and dialogs opening over the preview lie lower than its item icons.
        forgetDepth(g);
        g.disableScissor();
    }

    /**
     * Puts everything drawn so far behind whatever comes next. Item and creature models sit at a
     * raised depth and would punch through it. Call inside a clip: only that area is affected.
     */
    public static void forgetDepth(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private void frame(GuiGraphics g, int[] r) {
        int x0 = Math.max(x, r[0]), y0 = Math.max(y, r[1]);
        int x1 = Math.min(x + w, r[0] + r[2]), y1 = Math.min(y + h, r[1] + r[3]);
        if (x1 - x0 < 3 || y1 - y0 < 3) return;
        g.fill(x0, y0, x1, y0 + 1, FRAME);
        g.fill(x0, y1 - 1, x1, y1, FRAME);
        g.fill(x0, y0, x0 + 1, y1, FRAME);
        g.fill(x1 - 1, y0, x1, y1, FRAME);
    }

    /** A small arrow with its tip at the point. */
    private static void pointer(GuiGraphics g, int px, int py) {
        for (int i = 0; i < 11; i++) {
            int len = i < 8 ? i + 1 : 11 - i;
            g.fill(px - 1, py + i, px + len + 1, py + i + 1, 0xFF000000);
        }
        for (int i = 1; i < 9; i++) {
            int len = i < 7 ? i : 9 - i;
            g.fill(px, py + i, px + len, py + i + 1, 0xFFFFFFFF);
        }
    }

    // --- Input ---------------------------------------------------------------------------------

    public boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Forgets where it was drawn, for a window that has no room for it. */
    public void hide() {
        w = 0;
        h = 0;
    }

    public boolean mouseClicked(double mx, double my) {
        if (!contains(mx, my)) return false;
        pressed = true;
        dragged = false;
        pressX = mx;
        pressY = my;
        return true;
    }

    public boolean mouseDragged(double mx, double my, double dx, double dy) {
        if (!pressed) return false;
        if (dragged) {
            scene.pan(dx, dy);
        } else if (Math.hypot(mx - pressX, my - pressY) >= CLICK_SLOP) {
            dragged = true;
            scene.pan(mx - pressX, my - pressY);
        }
        return true;
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (!pressed) return false;
        pressed = false;
        if (dragged) {
            scene.settle();
            return true;
        }
        if (button != 0) return true;
        long now = System.currentTimeMillis();
        if (now - lastClick < DOUBLE_CLICK_MS) {
            pendingPart = null;
            lastClick = 0;
            scene.fit();
        } else {
            lastClick = now;
            pendingPart = scene.partAt(mx, my);
        }
        return true;
    }

    public boolean mouseScrolled(double mx, double my, double notches) {
        if (!contains(mx, my)) return false;
        scene.zoom(mx, my, notches);
        return true;
    }
}
