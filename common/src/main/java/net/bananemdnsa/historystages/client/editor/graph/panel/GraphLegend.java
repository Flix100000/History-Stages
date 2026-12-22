package net.bananemdnsa.historystages.client.editor.graph.panel;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.graph.GraphCanvas;
import net.bananemdnsa.historystages.client.editor.graph.edge.EdgeSettings;
import net.bananemdnsa.historystages.client.editor.graph.node.NodeShapes;
import net.bananemdnsa.historystages.client.editor.graph.style.CanvasSettings;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.client.editor.graph.style.LookConfig;
import net.bananemdnsa.historystages.client.editor.graph.style.LookPainter;
import net.bananemdnsa.historystages.client.editor.graph.style.StageGraphConfig;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Collapsible legend for {@link StageGraphScreen}: explains the three node states, that
 * individual stages are drawn with a different shape than global ones, and the two dependency
 * edge kinds. Pinned to the bottom-right corner of whatever area it is given ({@link #setBounds}),
 * with its body growing upward from a header that never moves.
 *
 * <p>Behaviour (fixed header, upward-growing body, click-swallowing while open) is salvaged from
 * the old {@code DependencyGraphScreen}'s legend. Every swatch is drawn through
 * {@link StageGraphConfig#styleFor} so it always matches what {@link GraphCanvas} actually
 * renders — a legend that disagrees with the canvas would be worse than no legend at all.
 */
public final class GraphLegend {

    private static final int HEADER_H = 15;
    private static final int ROW_H = 13;
    private static final int SUB_H = 12;
    private static final int PAD = 5;
    /** Gap kept between the legend and the edges of its allowed area. */
    private static final int MARGIN = 4;

    private static final int SWATCH_R = 5;
    private static final int COL1_DX = 13;   // global-shape swatch centre, relative to lx
    private static final int COL2_DX = 27;   // individual-shape swatch centre
    private static final int LABEL_DX = 40;  // node-row label text start
    private static final int EDGE_SAMPLE_DX = 13; // edge-row line sample centre
    private static final int EDGE_LABEL_DX = 26;  // edge-row label text start

    private static final int HEADER_BG = 0x18FFFFFF;
    private static final int HEADER_BG_HOVER = 0x28FFFFFF;
    private static final int SEPARATOR_COLOR = 0x30FFFFFF;

    /**
     * Stage id used only to resolve the "no per-stage override" base style — not a real stage,
     * so {@code GraphStageData} never has an entry for it and {@link StageGraphConfig#styleFor}
     * always returns the plain {@code graph.toml} configuration.
     */
    private static final String PLACEHOLDER_STAGE_ID = "";

    private boolean expanded;
    private ViewLook look;
    /** Eased 0..1 body-reveal progress; only advanced when {@code animations} is on. */
    private final Anim reveal = new Anim();

    // Allowed area (usually the canvas viewport, deliberately excluding the detail panel strip
    // so the legend never fights it for space) the legend anchors itself into, bottom-right.
    private int boundsX, boundsY, boundsWidth, boundsHeight;

    // Cached from the last render(), so mouseClicked can hit-test without needing a Font of its
    // own — mirrors how a screen always renders a frame before it can receive the next click.
    private int lastLx, lastHy, lastCurW, lastBodyH;

    public GraphLegend() {
        this.expanded = GraphConfig.GRAPH.legendOpen.get();
    }

    public void setBounds(int x, int y, int width, int height) {
        this.boundsX = x;
        this.boundsY = y;
        this.boundsWidth = width;
        this.boundsHeight = height;
    }

    // --- Rendering --------------------------------------------------------------------------

    public void setLook(ViewLook look) {
        this.look = look;
    }

    private CanvasSettings settings;
    private EdgeSettings edges;
    private GraphStyleSource styles = GraphStyleSource.SAVED;

    /** A preview's unsaved values; null for any of them goes back to what is saved. */
    public void setPreview(CanvasSettings settings, EdgeSettings edges, GraphStyleSource styles) {
        this.settings = settings;
        this.edges = edges;
        this.styles = styles == null ? GraphStyleSource.SAVED : styles;
    }

    public void setOpen(boolean open) {
        this.expanded = open;
    }

    private ViewLook look() {
        if (look == null) look = LookConfig.get().view();
        return look;
    }

    private float scale() {
        return look().legendSize() == Look.LegendSize.SMALL ? 0.75f : 1f;
    }

    private boolean atTop() {
        return look().legendPos() == Look.LegendPos.TOP_RIGHT;
    }

    private boolean atLeft() {
        return look().legendPos() == Look.LegendPos.BOTTOM_LEFT;
    }

    /** The corner the legend hangs from; it is scaled about this point, so it never drifts. */
    private int anchorX() {
        return atLeft() ? boundsX + MARGIN : boundsX + boundsWidth - MARGIN;
    }

    private int anchorY() {
        return atTop() ? boundsY + MARGIN : boundsY + boundsHeight - MARGIN;
    }

    public void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (boundsWidth <= 0 || boundsHeight <= 0) return;
        ViewLook l = look();
        boolean free = l.legendBox() == Look.LegendBox.FREE;

        boolean animate = settings != null ? settings.animations() : GraphConfig.GRAPH.animations.get();
        float revealT = animate
                ? Ease.outCubic(reveal.ramp(expanded, Timing.REVEAL_MS, Timing.REVEAL_MS))
                : (expanded ? 1f : 0f);

        boolean wide = expanded || revealT > 0.02f;
        int curW = wide ? bodyWidth(font) : headerWidth(font);
        int ax = anchorX();
        int ay = anchorY();
        float s = scale();
        int lx = atLeft() ? ax : ax - curW;
        int hy = atTop() ? ay : ay - HEADER_H;
        int bodyH = bodyHeight();
        int animH = Math.round(bodyH * revealT);
        // The body grows away from the anchored header: up from the bottom, down from the top.
        int bodyTop = atTop() ? hy + HEADER_H : hy - bodyH;
        int boxTop = atTop() ? hy : hy - animH;
        int boxH = HEADER_H + animH;

        // Above canvas, sidebar and panel content, outside the canvas scissor, fixed on screen.
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.pose().translate(ax, ay, 0);
        g.pose().scale(s, s, 1f);
        g.pose().translate(-ax, -ay, 0);

        if (!free) {
            int fill = 0xFF000000 | l.boxColor();
            LookPainter.box(g, lx, boxTop, curW, boxH, fill, l.borderKind(), l.borderColor(), 1,
                    l.corners(), l.shadow());
        }
        if (animH > 1) {
            int clipTop = atTop() ? hy + HEADER_H : hy - animH;
            int clipBottom = atTop() ? hy + HEADER_H + animH : hy;
            g.enableScissor(screenX(lx, ax, s), screenY(clipTop, ay, s),
                    screenX(lx + curW, ax, s), screenY(clipBottom, ay, s));
            renderBody(g, font, lx, bodyTop, curW);
            g.disableScissor();
        }

        double vx = ax + (mouseX - ax) / s;
        double vy = ay + (mouseY - ay) / s;
        boolean hoverHeader = vx >= lx && vx <= lx + curW && vy >= hy && vy <= hy + HEADER_H;
        int accent = 0xFF000000 | l.accent();
        if (!free) {
            int inset = l.corners() == Look.Corners.BEVELED ? 1 : 0;
            g.fill(lx + 1 + inset, hy + 1, lx + curW - 1 - inset, hy + HEADER_H - 1,
                    hoverHeader ? HEADER_BG_HOVER : HEADER_BG);
            int lineY = atTop() ? hy : hy + HEADER_H - 1;
            if (!atTop() || animH > 1) g.fill(lx + 1, lineY, lx + curW - 1, lineY + 1, accent);
        } else if (hoverHeader) {
            g.fill(lx, hy, lx + curW, hy + HEADER_H, 0x30000000);
        }
        g.drawString(font, (expanded ? "▼ " : "▶ ") + tr("title"), lx + 5, hy + 4, accent, free);

        g.pose().popPose();

        lastLx = lx;
        lastHy = hy;
        lastCurW = curW;
        lastBodyH = bodyH;
    }

    private static int screenX(int vx, int ax, float s) {
        return Math.round(ax + (vx - ax) * s);
    }

    private static int screenY(int vy, int ay, float s) {
        return Math.round(ay + (vy - ay) * s);
    }

    private void renderBody(GuiGraphics g, Font font, int lx, int by, int curW) {
        int sx1 = lx + COL1_DX;
        int sx2 = lx + COL2_DX;
        int tx = lx + LABEL_DX;
        int y = by + PAD;

        g.drawString(font, tr("nodes"), lx + 6, y, 0xFF000000 | look().dimColor(), look().legendBox() == Look.LegendBox.FREE);
        y += SUB_H;
        y = stateRow(g, font, sx1, sx2, tx, y, NodeState.UNLOCKED);
        y = stateRow(g, font, sx1, sx2, tx, y, NodeState.REACHABLE);
        y = stateRow(g, font, sx1, sx2, tx, y, NodeState.LOCKED);
        y = stateRow(g, font, sx1, sx2, tx, y, NodeState.BLOCKED);

        g.fill(lx + 6, y + 1, lx + curW - 6, y + 2, SEPARATOR_COLOR);
        y += 4;
        g.drawString(font, tr("connections"), lx + 6, y, 0xFF000000 | look().dimColor(), look().legendBox() == Look.LegendBox.FREE);
        y += SUB_H;
        int esx = lx + EDGE_SAMPLE_DX;
        int etx = lx + EDGE_LABEL_DX;
        for (String kind : edgeKinds()) y = edgeRow(g, font, esx, etx, y, kind);
    }

    /**
     * The line kinds this graph draws, in legend order: by state when the lines are coloured by
     * state, otherwise only AND and OR; the junction only while lines are bundled.
     */
    private java.util.List<String> edgeKinds() {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (look().lineColors() == Look.LineColors.STATE) {
            out.add("met");
            out.add("next");
            out.add("open");
        } else {
            out.add("and");
        }
        out.add("or");
        if (look().bundleLines() != Look.Bundling.OFF) out.add("junction");
        return out;
    }

    /**
     * One state row: the global (outer column) and individual (inner column) swatches side by
     * side, both drawn from the same configured colours but different shapes — the visual proof
     * that individual stages are told apart by shape, not colour.
     */
    private int stateRow(GuiGraphics g, Font font, int sx1, int sx2, int tx, int y, NodeState state) {
        int cy = y + 5;
        ResolvedStyle global = styles.style(PLACEHOLDER_STAGE_ID, false, state);
        ResolvedStyle individual = styles.style(PLACEHOLDER_STAGE_ID, true, state);
        drawSwatch(g, sx1, cy, global);
        drawSwatch(g, sx2, cy, individual);
        g.drawString(font, stateLabel(state), tx, y + 1, 0xFF000000 | look().textColor(), look().legendBox() == Look.LegendBox.FREE);
        return y + ROW_H;
    }

    private void drawSwatch(GuiGraphics g, int cx, int cy, ResolvedStyle style) {
        drawShape(g, style.shape(), cx, cy, SWATCH_R, fillColor(style), style.border(),
                Math.max(1, style.borderWidth()));
    }

    private static void drawShape(GuiGraphics g, String shape, int cx, int cy, int r,
                                   int fill, int border, int bw) {
        NodeShapes.drawPreview(g, shape, cx, cy, r, fill, border, bw);
    }

    /** Mirrors {@code GraphCanvas.fillColor}: opacity applied, never fully transparent (see there). */
    private static int fillColor(ResolvedStyle style) {
        double opacity = Math.max(0.0, Math.min(1.0, style.fillOpacity()));
        int a = Math.max(1, Math.round(0xFF * (float) opacity));
        return (a << 24) | style.fill();
    }

    /**
     * One edge-kind row. Style and colour both come from {@code graph.toml}'s edge settings —
     * the "met" look is used for both rows since an edge kind has no state of its own; only
     * whether it belongs to an OR group changes which style value applies (see
     * {@code GraphCanvas.drawEdge}).
     */
    private int edgeRow(GuiGraphics g, Font font, int sx, int tx, int y, String kind) {
        EdgeSettings cfg = edges != null ? edges : EdgeSettings.fromConfig();
        int color = switch (kind) {
            case "next" -> cfg.colorNext();
            case "open" -> cfg.colorOpen();
            case "junction" -> cfg.colorMet();
            default -> cfg.colorMet();
        };
        GraphConfig.EdgeStyle styleEnum = switch (kind) {
            case "or" -> cfg.orGroupStyle();
            case "open" -> cfg.styleOpen();
            default -> cfg.styleMet();
        };
        if (kind.equals("junction")) {
            g.fill(sx - 6, y + 5, sx + 7, y + 7, color);
            g.fill(sx - 2, y + 3, sx + 3, y + 9, color);
        } else if (styleEnum == GraphConfig.EdgeStyle.DASHED) {
            for (int dx = -6; dx < 7; dx += 4) {
                g.fill(sx + dx, y + 5, sx + dx + 2, y + 7, color);
            }
        } else {
            // The next step is drawn heavier on the map, and so here.
            int top = kind.equals("next") ? y + 4 : y + 5;
            g.fill(sx - 6, top, sx + 7, y + 7, color);
        }
        g.drawString(font, tr(kind), tx, y + 1, 0xFF000000 | look().textColor(), look().legendBox() == Look.LegendBox.FREE);
        return y + ROW_H;
    }

    // --- Geometry -----------------------------------------------------------------------------

    private int headerWidth(Font font) {
        return font.width("▶ " + tr("title")) + 12;
    }

    /**
     * Widest of the header, the node-row content and the edge-row content — computed from the
     * actual translated strings so a longer language (German runs noticeably longer than
     * English here) never gets clipped.
     */
    private int bodyWidth(Font font) {
        int nodeLabelW = Math.max(font.width(stateLabel(NodeState.UNLOCKED)),
                Math.max(font.width(stateLabel(NodeState.REACHABLE)),
                        Math.max(font.width(stateLabel(NodeState.LOCKED)), font.width(stateLabel(NodeState.BLOCKED)))));
        int edgeLabelW = 0;
        for (String kind : edgeKinds()) edgeLabelW = Math.max(edgeLabelW, font.width(tr(kind)));
        int nodeRowW = LABEL_DX + nodeLabelW + PAD;
        int edgeRowW = EDGE_LABEL_DX + edgeLabelW + PAD;
        return Math.max(headerWidth(font), Math.max(nodeRowW, edgeRowW));
    }

    private int bodyHeight() {
        // Counted from what renderBody draws: when the blocked row came in, the old fixed count
        // of three stayed and the last edge row was cut off.
        int nodeRows = NodeState.values().length;
        int edgeRows = edgeKinds().size();
        return PAD * 2 + SUB_H * 2 + ROW_H * (nodeRows + edgeRows) + 4;
    }

    /** Screen box ({x, y, w, h}) of the legend as last drawn, header and open body; null before the first frame. */
    public int[] lastBox() {
        if (boundsWidth <= 0 || boundsHeight <= 0 || lastCurW <= 0) return null;
        float s = scale();
        int body = expanded ? lastBodyH : 0;
        int top = atTop() ? lastHy : lastHy - body;
        int x0 = screenX(lastLx, anchorX(), s), x1 = screenX(lastLx + lastCurW, anchorX(), s);
        int y0 = screenY(top, anchorY(), s), y1 = screenY(top + HEADER_H + body, anchorY(), s);
        return new int[]{x0, y0, x1 - x0, y1 - y0};
    }

    /** True over the legend as last drawn, header and open body. */
    public boolean containsPoint(double mx, double my) {
        if (boundsWidth <= 0 || boundsHeight <= 0) return false;
        float s = scale();
        double vx = anchorX() + (mx - anchorX()) / s;
        double vy = anchorY() + (my - anchorY()) / s;
        if (vx < lastLx || vx > lastLx + lastCurW) return false;
        int body = expanded ? lastBodyH : 0;
        int top = atTop() ? lastHy : lastHy - body;
        int bottom = atTop() ? lastHy + HEADER_H + body : lastHy + HEADER_H;
        return vy >= top && vy <= bottom;
    }

    // --- Input ----------------------------------------------------------------------------------

    /**
     * Toggles on a header click, and otherwise swallows any click landing on the open body so
     * nodes behind the legend are never selected through it.
     */
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || boundsWidth <= 0 || boundsHeight <= 0) return false;

        // Hit-tested in the legend's own unscaled space, the same one it was drawn in.
        float s = scale();
        double vx = anchorX() + (mx - anchorX()) / s;
        double vy = anchorY() + (my - anchorY()) / s;
        boolean overHeader = vx >= lastLx && vx <= lastLx + lastCurW
                && vy >= lastHy && vy <= lastHy + HEADER_H;
        if (overHeader) {
            expanded = !expanded;
            return true;
        }

        if (vx < lastLx || vx > lastLx + lastCurW) return false;
        if (!expanded) return false;
        int top = atTop() ? lastHy : lastHy - lastBodyH;
        int bottom = atTop() ? lastHy + HEADER_H + lastBodyH : lastHy + HEADER_H;
        return vy >= top && vy <= bottom;
    }

    // --- Text -----------------------------------------------------------------------------------

    private static String tr(String key) {
        return Component.translatable("editor.historystages.graph.legend." + key).getString();
    }

    private static String stateLabel(NodeState state) {
        String key = switch (state) {
            case UNLOCKED -> "editor.historystages.graph.state.unlocked";
            case REACHABLE -> "editor.historystages.graph.state.reachable";
            case LOCKED -> "editor.historystages.graph.state.locked";
            case BLOCKED -> "editor.historystages.graph.state.blocked";
        };
        return Component.translatable(key).getString();
    }
}
