package net.bananemdnsa.historystages.client.editor.graph.preview;

import net.bananemdnsa.historystages.client.editor.graph.GraphCanvas;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.card.StageTooltipRenderer;
import net.bananemdnsa.historystages.client.editor.graph.edge.EdgeSettings;
import net.bananemdnsa.historystages.client.editor.graph.panel.GraphLegend;
import net.bananemdnsa.historystages.client.editor.graph.panel.GraphSidebar;
import net.bananemdnsa.historystages.client.editor.graph.style.CanvasSettings;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.client.editor.graph.style.LookPainter;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedCanvasBackground;
import net.bananemdnsa.historystages.data.graph.look.BaseLook;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The player's graph view in small, showing {@link SampleGraph}. Map, sidebar, legend and tooltip
 * are the real ones, fed with the values being edited, so a preview that disagrees with the game
 * would be a bug in that code, not in a second copy of it. Only the bars are drawn here.
 */
public final class ViewScene {

    private static final int BAR_H = 18;
    private static final int BACK_W = 46;
    private static final int ICON_W = 14;
    /** The sidebar never takes more than this share, however narrow the preview is. */
    private static final float SIDEBAR_SHARE = 0.45f;
    private static final int WIDEST_SIDEBAR = 260;

    /**
     * Everything one frame is drawn from.
     *
     * @param value      raw editor values by toml path
     * @param linesOnly  just the map, with nothing in front of the lines
     * @param markStage  marks a stage as picked, for the sidebar's selection
     */
    public record Input(ViewLook look, BaseLook base, Component title, Function<String, String> value,
                        GraphStyleSource styles, boolean linesOnly, boolean markStage) {}

    private StageGraphModel model = SampleGraph.model();
    private final int unlocked;
    private GraphCanvas canvas;
    private GraphSidebar sidebar;
    private GraphLegend legend;

    // The space the map was last fitted into, and whether the author has moved it since.
    private int areaW = -1, areaH = -1;
    private int fitX = -1, fitW = -1, fitH = -1;
    private boolean moved;

    private float sweepZoom = Float.NaN;
    /** The camera before the sweep began, null while none runs. */
    private float[] beforeSweep;

    private String pointedKey = SampleGraph.POINTED_KEY;
    /** Tooltips on the bare map as well, which otherwise has none. */
    private boolean mapTooltips;

    private boolean sidebarShown, legendShown;
    private int[] mapRect;
    private int[] sidebarRect;
    private final List<int[]> bars = new ArrayList<>();
    private final List<int[]> buttons = new ArrayList<>();
    private int[] captionRect;

    public ViewScene() {
        int n = 0;
        for (StageGraphModel.Node node : model.nodes().values()) if (node.state() == NodeState.UNLOCKED) n++;
        unlocked = n;
    }

    /** The stage a demonstrated mouse pointer goes to. */
    void pointAtStage(String key) {
        pointedKey = key;
    }

    /** The same stages in the same places; only names and icons may differ. */
    void setModel(StageGraphModel next) {
        model = next;
        if (canvas == null) return;
        canvas.setModel(next);
        sidebar.setModel(next);
    }

    void showTooltips() {
        mapTooltips = true;
    }

    public void render(GuiGraphics g, Font font, Input in, int x, int y, int w, int h,
                       int mouseX, int mouseY, float partialTick) {
        ViewLook look = in.look();
        if (canvas == null) {
            canvas = new GraphCanvas(model, x, y, w, h, false);
            canvas.setDecorHidden(true);
            canvas.setMinimapScaled(true);
            sidebar = new GraphSidebar(canvas, false);
            sidebar.setLook(look);
            sidebar.setModel(model);
            legend = new GraphLegend();
        }
        CanvasSettings settings = CanvasSettings.from(in.value());
        EdgeSettings edges = EdgeSettings.from(in.value());
        canvas.setLook(look);
        canvas.setEdgeOverride(edges);
        canvas.setStyleSource(in.styles());
        canvas.setBackground(ResolvedCanvasBackground.resolve(in.value().apply("canvas.background"),
                in.value().apply("canvas.backgroundTexture"), in.value().apply("canvas.backgroundColor"), null));
        canvas.setMinimapHidden(in.linesOnly());
        canvas.highlight(in.markStage() ? SampleGraph.POINTED_KEY : null);

        boolean bottomBar = !in.linesOnly() && look.buttonPlacement() == Look.ButtonPlacement.BOTTOM;
        int top = in.linesOnly() ? y : y + BAR_H;
        int bodyH = y + h - top - (bottomBar ? BAR_H : 0);
        sidebarShown = !in.linesOnly() && EdgeSettings.boolOr(in.value().apply("general.showSidebar"), true);
        legendShown = !in.linesOnly() && EdgeSettings.boolOr(in.value().apply("general.showLegend"), true);

        boolean right = look.sidebarSide() == Look.Side.RIGHT;
        int sideW = 0;
        if (sidebarShown) {
            // In proportion to the preview: at full width it would leave no map, and cut off at a
            // limit the wider settings would all look the same.
            float scale = Math.min(1f, w * SIDEBAR_SHARE / WIDEST_SIDEBAR);
            int full = Math.max(40, Math.round(look.sidebarWidth() * scale));
            sidebar.setPreview(settings, in.styles());
            sidebar.setLook(look);
            sidebar.setRightSide(right);
            sidebar.setOpen(EdgeSettings.boolOr(in.value().apply("general.sidebarOpen"), true));
            sidebar.setBounds(right ? x + w - full : x, top, full, bodyH);
            sideW = sidebar.advanceWidth();
            sidebar.setX(right ? x + w - sideW : x);
        }
        sidebarRect = sidebarShown ? new int[]{right ? x + w - sideW : x, top, sideW, bodyH} : null;
        int mapX = right ? x : x + sideW;
        int mapW = w - sideW;
        mapRect = new int[]{mapX, top, mapW, bodyH};
        placeMap(settings, w, h);
        boolean under = sidebarShown && look.sidebarOpacity() < 100;
        canvas.setBounds(under ? x : mapX, top, under ? w : mapW, bodyH);
        applySweep();

        g.enableScissor(x, y, x + w, y + h);
        g.fill(x, y, x + w, y + h, 0xFF101010);
        canvas.avoidForMinimap(legendShown ? legend.lastBox() : null);
        canvas.render(g, font, mouseX, mouseY, partialTick);
        if (sidebarShown) sidebar.render(g, font, mouseX, mouseY);
        if (legendShown) {
            legend.setLook(look);
            legend.setPreview(settings, edges, in.styles());
            legend.setOpen(EdgeSettings.boolOr(in.value().apply("general.legendOpen"), true));
            legend.setBounds(mapX, top, mapW, bodyH);
            legend.render(g, font, mouseX, mouseY);
        }
        bars.clear();
        buttons.clear();
        if (!in.linesOnly()) drawBars(g, font, look, in.title(), x, y, w, h, bottomBar);
        captionRect = canvas.captionBox(SampleGraph.POINTED_KEY, font);

        String hovered = canvas.hoveredKey();
        if ((!in.linesOnly() || mapTooltips) && hovered != null && !overChrome(mouseX, mouseY)) {
            // The bare map points at several stages, and only one of them has these texts.
            boolean texts = !mapTooltips || hovered.equals(SampleGraph.POINTED_KEY);
            StageTooltipRenderer.render(g, font, canvas, hovered, look, in.base(),
                    texts ? SampleGraph.subtitle() : null, texts ? SampleGraph.description() : null, mouseX, mouseY, x, y, x + w, y + h);
        }
        g.disableScissor();
    }

    /** Keeps the whole map in view until the author moves it, and again after a change of size. */
    private void placeMap(CanvasSettings settings, int w, int h) {
        if (w != areaW || h != areaH) {
            areaW = w;
            areaH = h;
            moved = false;
            fitW = -1;
        }
        boolean fits = mapRect[0] == fitX && mapRect[2] == fitW && mapRect[3] == fitH;
        if (!moved && !fits) {
            endSweep();
            canvas.setSettings(settings);
            canvas.setBounds(mapRect[0], mapRect[1], mapRect[2], mapRect[3]);
            canvas.fitToContent();
            fitX = mapRect[0];
            fitW = mapRect[2];
            fitH = mapRect[3];
        } else {
            // Not fitted again: a larger grid has to look larger.
            canvas.setSettings(settings);
        }
    }

    private void applySweep() {
        if (Float.isNaN(sweepZoom)) {
            endSweep();
            return;
        }
        if (beforeSweep == null) beforeSweep = canvas.view();
        else canvas.setView(beforeSweep);
        canvas.forceZoom(sweepZoom);
    }

    private void endSweep() {
        if (beforeSweep != null) canvas.setView(beforeSweep);
        beforeSweep = null;
    }

    /** The map beside the sidebar, as last drawn. */
    public int[] mapRect() {
        return mapRect;
    }

    private boolean overChrome(double mx, double my) {
        return sidebarShown && (sidebar.containsPoint(mx, my) || sidebar.overHandle(mx, my))
                || legendShown && legend.containsPoint(mx, my);
    }

    // --- Bars ----------------------------------------------------------------------------------

    private void drawBars(GuiGraphics g, Font font, ViewLook l, Component title,
                          int x, int y, int w, int h, boolean bottomBar) {
        bar(g, l, x, y, w, false);
        if (bottomBar) bar(g, l, x, y + h - BAR_H, w, true);

        int by = (bottomBar ? y + h - BAR_H : y) + 2;
        button(g, font, l, Component.translatable("editor.historystages.back"), x + 3, by, BACK_W);
        int right = x + w - 3 - ICON_W;
        button(g, font, l, Component.translatable("editor.historystages.graph.button.help"), right, by, ICON_W);
        if (l.zoomButtons()) {
            right -= ICON_W + 2;
            button(g, font, l, Component.literal("+"), right, by, ICON_W);
            right -= ICON_W + 2;
            button(g, font, l, Component.literal("\u2212"), right, by, ICON_W);
        }

        float scale = l.titleSize() == Look.TitleSize.LARGE ? 1.25f : 1f;
        int titleW = Math.round(font.width(title) * scale);
        int tx = l.titleAlign() == Look.Align.LEFT
                ? x + (bottomBar ? 6 : BACK_W + 10) : x + w / 2 - titleW / 2;
        g.pose().pushPose();
        g.pose().translate(tx, y + Math.round((BAR_H - 8 * scale) / 2f), 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, title, 0, 0, 0xFF000000 | l.titleColor(), true);
        g.pose().popPose();

        if (l.progress() == Look.Progress.OFF) return;
        int total = model.nodes().size();
        int px = tx + titleW + 8, mid = y + BAR_H / 2, limit = bottomBar ? x + w : right;
        boolean asBar = l.progress() == Look.Progress.BAR;
        Component text = Component.translatable(asBar ? "editor.historystages.graph.progress_short"
                : "editor.historystages.graph.progress", unlocked, total);
        int barW = asBar ? 40 : 0;
        if (px + barW + font.width(text) + 4 > limit) return;
        if (asBar) {
            g.fill(px, mid - 2, px + 36, mid + 2, 0x40FFFFFF);
            g.fill(px, mid - 2, px + 36 * unlocked / total, mid + 2, 0xFF000000 | l.accent());
        }
        g.drawString(font, text, px + barW, mid - 4, 0xFF000000 | l.dimColor(), false);
    }

    private void bar(GuiGraphics g, ViewLook l, int x, int y, int w, boolean bottom) {
        if (l.barBackground() == Look.BarBackground.BAND) g.fill(x, y, x + w, y + BAR_H, 0xFF000000 | l.barColor());
        int divider = switch (l.divider()) {
            case ACCENT -> 0xFF000000 | l.accent();
            case SUBTLE -> 0x30FFFFFF;
            default -> 0;
        };
        int line = bottom ? y : y + BAR_H - 1;
        if (divider != 0) g.fill(x, line, x + w, line + 1, divider);
        bars.add(new int[]{x, y, w, BAR_H});
    }

    private void button(GuiGraphics g, Font font, ViewLook l, Component text, int x, int y, int w) {
        LookPainter.button(g, font, text, x, y, w, BAR_H - 4, l.buttonKind(), l.buttonColor(), l.accent(),
                l.textColor(), 0f, true);
        buttons.add(new int[]{x, y, w, BAR_H - 4});
    }

    // --- For the pane --------------------------------------------------------------------------

    /** The graph view tab the thing under the point belongs to, or null. */
    public String partAt(double mx, double my) {
        if (canvas == null) return null;
        for (int[] b : buttons) if (inside(b, mx, my)) return "buttons";
        for (int[] b : bars) if (inside(b, mx, my)) return "titlebar";
        if (legendShown && legend.containsPoint(mx, my)) return "legend";
        if (canvas.isOverMinimap(mx, my)) return "minimap";
        if (sidebarShown && (sidebar.containsPoint(mx, my) || sidebar.overHandle(mx, my))) return "sidebar";
        if (canvas.nodeAt(mx, my) != null) return "names";
        if (canvas.overLine(mx, my)) return "lines";
        return canvas.within(mx, my) ? "canvas" : null;
    }

    /** The state of the stage under the point, or null. */
    NodeState stateAt(double mx, double my) {
        String key = canvas == null ? null : canvas.nodeAt(mx, my);
        return key == null ? null : model.nodes().get(key).state();
    }

    /** What a tab of the graph view editor changes, as last drawn. */
    public List<int[]> partRects(String tab) {
        if (canvas == null) return List.of();
        return switch (tab) {
            case "canvas" -> one(mapRect);
            case "names" -> one(captionRect);
            case "titlebar" -> bars.isEmpty() ? List.of() : List.of(bars.get(0));
            case "buttons" -> buttons;
            case "sidebar" -> one(sidebarRect);
            case "legend" -> one(legendShown ? legend.lastBox() : null);
            case "minimap" -> one(canvas.minimapBox());
            // Lines run all over the map; a frame would only point at the map.
            default -> List.of();
        };
    }

    private static List<int[]> one(int[] rect) {
        return rect == null ? List.of() : List.of(rect);
    }

    private static boolean inside(int[] b, double mx, double my) {
        return mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
    }

    /** The middle of the sample's pointed-at stage, or null while it is off the map or covered. */
    public int[] pointAt() {
        if (canvas == null || mapRect == null) return null;
        StageGraphModel.Node node = model.nodes().get(pointedKey);
        int px = canvas.screenX(node.pos().x()), py = canvas.screenY(node.pos().y());
        if (!inside(mapRect, px, py) || overChrome(px, py) || canvas.isOverMinimap(px, py)) return null;
        return new int[]{px, py};
    }

    public void sweep(float zoom) {
        sweepZoom = zoom;
    }

    public void pan(double dx, double dy) {
        if (canvas == null) return;
        endSweep();
        moved = true;
        canvas.pan(dx, dy);
    }

    public void settle() {
        if (canvas != null) canvas.settle();
    }

    public void zoom(double mx, double my, double notches) {
        if (canvas == null) return;
        endSweep();
        if (canvas.mouseScrolled(mx, my, notches)) moved = true;
    }

    /** Whole map in view from the next frame on. */
    public void fit() {
        areaW = -1;
    }
}
