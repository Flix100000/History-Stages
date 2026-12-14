package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.util.TextColors;
import com.mojang.math.Axis;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.data.graph.ResolvedCanvasBackground;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Draws the stage graph: background, grid, edges, nodes, captions and the focus ring, and answers
 * which node sits under a point. Reads the camera and the model; changes neither.
 */
final class GraphRenderer {

    /** Resolved icon items, keyed by the raw id from the stage definition. */
    private final Map<String, ItemStack> iconCache = new HashMap<>();

    /**
     * Largest {@code size} multiplier {@code graph.toml} accepts on a style block. Used only to
     * bound culling — if that range is ever widened, widen this with it or nodes at the very
     * edge of the window will start popping.
     */
    private static final float MAX_STYLE_SIZE = 4.0f;

    /** Extra room below a node for its label when deciding whether it is off screen. */
    private static final int LABEL_CULL_PAD = 24;

    /** Thinnest a line is ever drawn. Sub-pixel is fine now that the quad uses float corners. */
    private static final float MIN_LINE_H = 1.0f;

    /** Alpha of the grid lines — one pixel wide, faint on purpose; the look gives the colour. */
    private static final int GRID_ALPHA = 0x1F;

    /**
     * Smallest gap between drawn grid lines, in screen pixels. Once the cell size falls below
     * this the grid draws every second cell instead, then every fourth, and so on.
     */
    private static final int MIN_GRID_SPACING = 26;

    /** Stage node radius in screen pixels at zoom 1.0, before the style's {@code size} multiplier. */
    static final int BASE_NODE_RADIUS = 15;
    /** Below this zoom, node captions are hidden — matches the legacy graph screen's threshold. */
    private static final float LABEL_HIDE_ZOOM = 0.55f;
    /** Extra pixels added to a node's drawn radius when hit-testing, so an edge click still counts. */
    private static final int HIT_PADDING = 2;
    /** Peak scale-up applied to the hovered node, eased in via {@link Ease#outCubic}. */
    private static final float HOVER_LIFT = 0.18f;
    /** Number of straight sub-segments a CURVED edge is sampled into. */
    private static final int BEZIER_SEGMENTS = 16;
    /** Accent used for the focused-node highlight ring, matching the editor's gold accent. */
    private static final int FOCUS_RING_COLOR = 0xFFFFCC00;

    /** Where lines meet a star, shield or polygon; worked out once per shape and direction. */
    private static final EdgeInsetCache EDGE_INSETS = new EdgeInsetCache(NodeShapeGeometry::edgeInset);

    /**
     * Styles resolved this frame. Every node's style is asked for several times a frame (edges,
     * shape, label, hit test), and the shared cache behind styleFor builds a string key on every
     * call - with a few thousand edges that alone was a noticeable share of the frame.
     */
    private final Map<StageGraphModel.Node, ResolvedStyle> frameStyles = new java.util.IdentityHashMap<>();

    /** Shared hover-lift progress (0..1), applied only to whichever node is under the cursor. */
    private final Anim hoverAnim = new Anim();

    private final GraphCamera camera;
    private ViewLook look;
    /** The stage under the cursor in the last drawn frame, for the screen's hover tooltip. */
    private String lastHoverKey;
    private StageGraphModel model;
    private java.util.Set<String> openLineTargets = java.util.Set.of();
    /** Snapshot of {@code model.nodes()} in insertion (= draw) order, cached for hit testing. */
    private List<Map.Entry<String, StageGraphModel.Node>> drawOrder = List.of();

    GraphRenderer(GraphCamera camera) {
        this.camera = camera;
    }

    /** Editor view only: players have no use for knowing a stage is a pure stepping stone. */
    private boolean markEmpty;
    /** Graph key to "locks nothing"; the model is rebuilt after an edit, which clears this. */
    private final Map<String, Boolean> emptyStages = new HashMap<>();

    void setLook(ViewLook look) {
        this.look = look;
    }

    private ViewLook look() {
        if (look == null) look = LookConfig.get().view();
        return look;
    }

    String hoveredKey() {
        return lastHoverKey;
    }

    void setMarkEmpty(boolean markEmpty) {
        this.markEmpty = markEmpty;
    }

    /**
     * Editor view only: a line hidden through the lines popup stays as a faint trace, or the
     * author could not find it again to switch it back on. Players see nothing.
     */
    private boolean ghostHiddenEdges;

    void setGhostHiddenEdges(boolean ghostHiddenEdges) {
        this.ghostHiddenEdges = ghostHiddenEdges;
    }

    /** True for a stage, in the editor view, that has no entry in any lock category. */
    boolean isEmptyStage(String key) {
        if (!markEmpty || model == null || key == null) return false;
        StageGraphModel.Node node = model.nodes().get(key);
        if (node == null || node.anonymous()) return false;
        return emptyStages.computeIfAbsent(key, k -> {
            var stages = node.individual()
                    ? net.bananemdnsa.historystages.data.StageManager.getIndividualStages()
                    : net.bananemdnsa.historystages.data.StageManager.getStages();
            var entry = stages.get(node.stageId());
            return entry != null && net.bananemdnsa.historystages.data.lock.category
                    .CategoryEntryCounter.totalEntries(entry) == 0;
        });
    }

    void setModel(StageGraphModel model) {
        this.model = model;
        // Once per model, not per frame: which stages still have a prerequisite line open.
        List<GraphPulse.Line> lines = new ArrayList<>();
        for (StageGraphModel.Edge edge : model.edges()) lines.add(new GraphPulse.Line(edge.toKey(), edge.satisfied()));
        openLineTargets = GraphPulse.targetsOfOpenLines(lines);
        emptyStages.clear();
        frameStyles.clear();
        refreshDrawOrder();
    }

    /** After a node was moved or added in the model in place. */
    void refreshDrawOrder() {
        this.drawOrder = model == null ? List.of() : new ArrayList<>(model.nodes().entrySet());
    }

    /**
     * Everything that pans and zooms with the map. {@code selected} nodes get the same ring as the
     * focused one. {@code overlay} runs inside the same clip and camera transform, after the
     * nodes — the interaction draws its drop targets there.
     */
    void renderMap(GuiGraphicsExtractor g, Font font, ResolvedCanvasBackground bg, int mouseX, int mouseY,
                   String focusedKey, Set<String> selected, Runnable overlay) {
        int right = Math.min(camera.viewX() + camera.viewW(), camera.clipRight());
        if (right <= camera.viewX()) return;
        g.enableScissor(camera.viewX(), camera.viewY(), right, camera.viewY() + camera.viewH());
        g.fill(camera.viewX(), camera.viewY(), right, camera.viewY() + camera.viewH(), 0xFF000000 | bg.rgb());

        // Everything in graph space shares one integer pixel grid (see screenX/screenY) and then
        // gets the camera's sub-pixel remainder applied once, here. Letting each node round its
        // own position instead means they cross pixel boundaries at different moments while
        // panning, so they shift by a pixel against each other — the map appears to shiver
        // rather than slide. One grid plus one shared offset keeps them locked together and the
        // motion smooth.
        g.pose().pushMatrix();
        float panX = camera.panX();
        float panY = camera.panY();
        g.pose().translate(panX - (float) Math.floor(panX), panY - (float) Math.floor(panY));

        switch (bg.mode()) {
            case "GRID" -> drawGrid(g);
            case "TEXTURE" -> drawBackgroundTexture(g, bg.texture());
            default -> { /* SOLID: the flat fill drawn above is the whole background */ }
        }
        drawCanvasShade(g, right);

        if (model != null) {
            frameStyles.clear();
            String hoverKey = camera.within(mouseX, mouseY) ? nodeAt(mouseX, mouseY) : null;
            lastHoverKey = hoverKey;
            float hover = animationsEnabled()
                    ? hoverAnim.ramp(hoverKey != null, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS)
                    : (hoverKey != null ? 1f : 0f);

            // Edges first so their lines pass behind the nodes.
            if (look().lineShadow()) {
                // A pass of its own under every line, so no shadow falls across another line.
                for (StageGraphModel.Edge edge : model.edges()) {
                    if (edgeOffScreen(edge)) continue;
                    drawEdge(g, edge, hoverKey, true);
                }
            }
            for (StageGraphModel.Edge edge : model.edges()) {
                if (edgeOffScreen(edge)) continue;
                drawEdge(g, edge, hoverKey, false);
            }
            // Every shadow before any shape, so no stage's shadow falls across a neighbour.
            for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                if (nodeOffScreen(e.getValue())) continue;
                drawNodeShadow(g, e.getValue(), e.getKey().equals(hoverKey) ? hover : 0f);
            }
            for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                if (nodeOffScreen(e.getValue())) continue;
                drawNodeShape(g, e.getValue(), e.getKey().equals(hoverKey) ? hover : 0f);
            }
            if (camera.zoom() >= LABEL_HIDE_ZOOM) {
                for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                    if (nodeOffScreen(e.getValue())) continue;
                    drawLabel(g, font, e.getValue());
                }
            }
            if (markEmpty) {
                for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                    if (nodeOffScreen(e.getValue()) || !isEmptyStage(e.getKey())) continue;
                    drawEmptyMarker(g, font, e.getValue());
                }
            }
            if (focusedKey != null) {
                StageGraphModel.Node focused = model.nodes().get(focusedKey);
                if (focused != null) drawFocusHighlight(g, focused);
            }
            for (String key : selected) {
                if (key.equals(focusedKey)) continue;
                StageGraphModel.Node node = model.nodes().get(key);
                if (node != null && !nodeOffScreen(node)) drawFocusHighlight(g, node);
            }
            overlay.run();
        }

        g.pose().popMatrix();
        g.disableScissor();
    }

    /** Drawn radius of {@code node} at the current zoom, before hover lift. */
    int nodeRadiusFor(StageGraphModel.Node node) {
        return nodeRadius(style(node));
    }

    /** The node's resolved style, looked up once per frame. */
    private ResolvedStyle style(StageGraphModel.Node node) {
        ResolvedStyle style = frameStyles.get(node);
        if (style == null) {
            style = StageGraphConfig.styleFor(node.stageId(), node.individual(), node.state());
            frameStyles.put(node, style);
        }
        return style;
    }

    private static boolean animationsEnabled() {
        return GraphConfig.GRAPH.animations.get();
    }

    /**
     * Tiles the background texture across the viewport, panning and zooming with the
     * graph exactly as the grid does — a background that stayed still while the map moved would
     * read as a window rather than as ground.
     *
     * <p>One quad with a repeating UV range, not one blit per tile. {@code GuiGraphicsExtractor.blit} is
     * not batched: every call is its own draw, so a screenful of tiles cost hundreds of draws a
     * frame and made the whole graph, sidebar included, feel sluggish. This is a single draw at
     * any zoom, with no loop to bound.
     *
     * <p>One tile covers one grid cell, so the texture lines up with the grid instead of drifting
     * against it. Anything unusable — blank, unparseable, or a texture the pack does not ship —
     * leaves the plain fill that is already on screen; a missing-texture chequerboard behind the
     * whole graph would be far worse than a colour.
     */
    private void drawBackgroundTexture(GuiGraphicsExtractor g, String texture) {
        Identifier tex = Identifier.tryParse(texture);
        if (tex == null) return;

        float tile = camera.cellSize() * camera.zoom();
        if (tile < 1.0f) return; // below a pixel per tile there is nothing left to see

        // Floored like screenX/screenY: the fractional part of the pan is supplied by the pose
        // this runs inside, and counting it twice would make the texture crawl under the grid.
        float originX = (int) Math.floor(camera.panX());
        float originY = (int) Math.floor(camera.panY());

        float u1 = (camera.viewX() - originX) / tile;
        float v1 = (camera.viewY() - originY) / tile;
        NodeTextures.repeatingQuad(g, tex, camera.viewX(), camera.viewY(), camera.viewX() + camera.viewW(), camera.viewY() + camera.viewH(),
                u1, v1, u1 + camera.viewW() / tile, v1 + camera.viewH() / tile);
    }

    /**
     * The look's darkening and vignette over the background, under the lines and stages. The
     * vignette is stacked rings rather than a gradient: GuiGraphicsExtractor only fades vertically.
     */
    private void drawCanvasShade(GuiGraphicsExtractor g, int right) {
        ViewLook l = look();
        int x0 = camera.viewX();
        int y0 = camera.viewY();
        int x1 = right;
        int y1 = camera.viewY() + camera.viewH();
        if (l.canvasDarken() > 0) g.fill(x0, y0, x1, y1, Math.round(255 * l.canvasDarken() / 100f) << 24);
        if (l.vignette() == Look.Vignette.OFF) return;
        float peak = l.vignette() == Look.Vignette.STRONG ? 0.7f : 0.4f;
        int depth = Math.max(8, Math.min(x1 - x0, y1 - y0) / 5);
        int rings = 12;
        int step = Math.max(1, depth / rings);
        for (int i = 0; i < rings; i++) {
            float f = 1f - (float) i / rings;
            int a = Math.round(255 * peak * f * f);
            if (a <= 0) continue;
            int c = a << 24;
            int o = i * step;
            int n = o + step;
            if (x1 - x0 <= 2 * n || y1 - y0 <= 2 * n) break;
            g.fill(x0 + o, y0 + o, x1 - o, y0 + n, c);
            g.fill(x0 + o, y1 - n, x1 - o, y1 - o, c);
            g.fill(x0 + o, y0 + n, x0 + n, y1 - n, c);
            g.fill(x1 - n, y0 + n, x1 - o, y1 - n, c);
        }
    }

    private void drawGrid(GuiGraphicsExtractor g) {
        double cellSpacing = (double) camera.cellSize() * camera.zoom();
        if (cellSpacing <= 0.0) return;

        // Coarsen instead of shrink. Every line is one pixel wide, so zooming out does not make
        // them thicker — it packs them closer, and below roughly a finger's width apart the grid
        // stops reading as a reference and starts reading as a flat texture over the whole
        // canvas. Doubling the step keeps the drawn spacing inside a comfortable band at every
        // zoom, so the grid stays a grid rather than fading out or turning into a mesh.
        int step = 1;
        while (cellSpacing * step < MIN_GRID_SPACING) step *= 2;
        double spacing = cellSpacing * step;

        int gridColor = (GRID_ALPHA << 24) | look().gridColor();

        // Both loops are bounded by a line count computed up front, and step in double rather
        // than float. The earlier version was an unbounded for(;;) that exited only once a
        // float sum exceeded the viewport — and a float at the magnitude pan reaches after a
        // few zoom-toward-cursor steps has a spacing larger than the increment, so the sum
        // stops advancing and the loop never ends. That hung the render thread.
        int maxLines = (int) Math.ceil(Math.max(camera.viewW(), camera.viewH()) / spacing) + 3;

        // Lines are placed with screenX/screenY — the same transform the nodes use — so a grid
        // line always sits exactly on the cell a node occupies. Computing them independently
        // meant a second rounding of the same value, and the two drifted against each other by
        // up to a pixel while panning, which reads as the grid crawling under the graph.
        // Snapped down to a multiple of the step so the drawn lines stay on the same cells as the
        // zoom changes — otherwise which lines survive the coarsening shifts while panning.
        int firstCol = Math.floorDiv(camera.gridX(camera.viewX()) - step, step) * step;
        for (int i = 0; i <= maxLines; i++) {
            int x = camera.screenX(firstCol + i * step);
            if (x > camera.viewX() + camera.viewW()) break;
            if (x >= camera.viewX()) g.fill(x, camera.viewY(), x + 1, camera.viewY() + camera.viewH(), gridColor);
        }

        int firstRow = Math.floorDiv(camera.gridY(camera.viewY()) - step, step) * step;
        for (int i = 0; i <= maxLines; i++) {
            int y = camera.screenY(firstRow + i * step);
            if (y > camera.viewY() + camera.viewH()) break;
            if (y >= camera.viewY()) g.fill(camera.viewX(), y, camera.viewX() + camera.viewW(), y + 1, gridColor);
        }
    }

    // --- Nodes ----------------------------------------------------------------------------------

    private int nodeRadius(ResolvedStyle style) {
        return Math.max(3, Math.round(BASE_NODE_RADIUS * (float) style.size() * camera.zoom()));
    }


    private void drawNodeShape(GuiGraphicsExtractor g, StageGraphModel.Node node, float hoverT) {
        ResolvedStyle style = style(node);
        int cx = camera.screenX(node.pos().x());
        int cy = camera.screenY(node.pos().y());
        int r = nodeRadius(style);

        float scale = 1f + HOVER_LIFT * Ease.outCubic(hoverT);
        boolean scaled = Math.abs(scale - 1f) > 1.0e-3f;
        if (scaled) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale(scale, scale);
            g.pose().translate(-cx, -cy);
        }

        int bw = Math.max(0, Math.round(style.borderWidth() * camera.zoom()));
        int border = style.border();
        if (GraphPulse.breathes(node.state(),
                net.bananemdnsa.historystages.data.StageManager.graphKey(node.stageId(), node.individual()), openLineTargets)
                && GraphConfig.GRAPH.animations.get() && GraphConfig.GRAPH.pulseReachable.get()) {
            float phase = GraphPulse.phase(net.minecraft.util.Util.getMillis());
            border = GraphPulse.borderColor(border, phase);
            bw = GraphPulse.borderWidth(bw, r, phase);
        }
        NodeShapes.draw(g, style.shape(), cx, cy, r, style.fillArgb(), border, bw);
        drawNodeIcon(g, node, cx, cy, r);
        if (style.checkmark()) {
            NodeShapes.statusBadge(g, node.state(), cx, cy, r, style.border());
        }

        if (scaled) g.pose().popMatrix();
    }

    /**
     * A soft shadow under the stage, down and to the right. It stays on the canvas while the
     * stage lifts on hover and only moves further away, which is what makes the lift read as one.
     * Two layers, the outer one fainter and a pixel wider, stand in for a blur.
     */
    private void drawNodeShadow(GuiGraphicsExtractor g, StageGraphModel.Node node, float hoverT) {
        ResolvedStyle style = style(node);
        int r = nodeRadius(style);
        float lift = Ease.outCubic(hoverT);
        int scaledR = Math.round(r * (1f + HOVER_LIFT * lift));
        int off = NodeShapeGeometry.nodeShadowOffset(r, lift);
        int alpha = NodeShapeGeometry.nodeShadowAlpha(lift);
        int cx = camera.screenX(node.pos().x()) + off;
        int cy = camera.screenY(node.pos().y()) + off;
        NodeShapes.silhouette(g, style.shape(), cx, cy, scaledR + 1, (alpha / 2) << 24);
        NodeShapes.silhouette(g, style.shape(), cx, cy, scaledR, (alpha / 2) << 24);
    }

    /**
     * The stage's {@code icon} item, drawn inside the node.
     *
     * <p>Sized to 1.25× the node radius, which still fits inside a diamond — its inscribed square
     * has a side of about 1.41× the radius, and the diamond is the tightest of the five shapes.
     * Below a few pixels the sprite is a smudge rather than a symbol, so it is dropped instead.
     */
    private void drawNodeIcon(GuiGraphicsExtractor g, StageGraphModel.Node node, int cx, int cy, int r) {
        if (node.icon() == null || node.icon().isEmpty()) return;
        ItemStack stack = iconStack(node.icon());
        if (stack.isEmpty()) return;

        float side = r * 1.25f;
        if (side < 6f) return;

        g.pose().pushMatrix();
        g.pose().translate(cx - side / 2f, cy - side / 2f);
        g.pose().scale(side / 16f, side / 16f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    /** Cached: this runs once per visible node per frame, and a registry lookup is not free. */
    private ItemStack iconStack(String id) {
        return iconCache.computeIfAbsent(id, key -> {
            Identifier rl = Identifier.tryParse(key);
            if (rl == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.getValue(rl);
            // An unknown id resolves to AIR rather than null, so both cases land here.
            return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        });
    }

    /** A small grey "∅" tag on the node's upper right: the stage gates nothing. */
    private void drawEmptyMarker(GuiGraphicsExtractor g, Font font, StageGraphModel.Node node) {
        int r = nodeRadius(style(node));
        int size = NodeShapeGeometry.emptyMarkerSize(r);
        if (size == 0) return;
        int cx = camera.screenX(node.pos().x());
        int cy = camera.screenY(node.pos().y());
        float scale = size / 10f;
        int x = cx + Math.round(r * 0.6f);
        int y = cy - Math.round(r * 0.6f) - size + 2;
        g.pose().pushMatrix();
        // Above the item icons, which renderItem draws at a raised z.
        g.pose().translate(0, 0);
        g.fill(x, y, x + size, y + size, 0xFF777777);
        g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF2A2A2A);
        g.pose().translate(x + size / 2f, y + size / 2f);
        g.pose().scale(scale, scale);
        String mark = "\u2205";
        g.text(font, mark, -font.width(mark) / 2, -4, 0xFFBBBBBB, false);
        g.pose().popMatrix();
    }

    private void drawLabel(GuiGraphicsExtractor g, Font font, StageGraphModel.Node node) {
        ResolvedStyle style = style(node);
        if ("NONE".equals(style.label())) return;
        String text = "ID".equals(style.label()) ? node.stageId() : node.label();
        if (text == null || text.isEmpty()) return;

        ViewLook l = look();
        float size = switch (l.labelSize()) {
            case SMALL -> 0.8f;
            case LARGE -> 1.25f;
            default -> 1f;
        };
        int color = 0xFF000000 | (l.labelColor() >= 0 ? l.labelColor() : style.labelColor());
        int cx = camera.screenX(node.pos().x());
        int topY = camera.screenY(node.pos().y()) + nodeRadius(style) + 2;
        g.pose().pushMatrix();
        g.pose().translate(cx, topY);
        g.pose().scale(camera.zoom() * size, camera.zoom() * size);
        int tw = font.width(text);
        if (l.labelBackground() == Look.LabelBackground.BAND) {
            g.fill(-tw / 2 - 3, -2, tw - tw / 2 + 3, 10, 0xA0000000);
        }
        // Minecraft's own text shadow, so a name stays readable on light canvases like oak.
        g.text(font, text, -tw / 2, 0, color, l.labelShadow());
        g.pose().popMatrix();
    }

    private void drawFocusHighlight(GuiGraphicsExtractor g, StageGraphModel.Node node) {
        ResolvedStyle style = style(node);
        int cx = camera.screenX(node.pos().x());
        int cy = camera.screenY(node.pos().y());
        int r = nodeRadius(style);
        int ringW = Math.max(2, Math.round(3f * camera.zoom()));
        // An icon-only stage still needs something to show it is selected.
        NodeShapes.draw(g, NodeShapeGeometry.standInShape(style.shape()), cx, cy, r + ringW,
                FOCUS_RING_COLOR, FOCUS_RING_COLOR, ringW);
    }

    // --- Edges ----------------------------------------------------------------------------------

    /** A drawable path in screen space: {@code xs[i], ys[i]} for i in [0, xs.length). */
    private record Path(float[] xs, float[] ys) {}

    private record Point(float x, float y) {}

    /** @param shadow draw this edge's dark underlay instead of the line itself */
    private void drawEdge(GuiGraphicsExtractor g, StageGraphModel.Edge edge, String hoverKey, boolean shadow) {
        StageGraphModel.Node from = model.nodes().get(edge.fromKey());
        StageGraphModel.Node to = model.nodes().get(edge.toKey());
        if (from == null || to == null) return; // StageGraphModel guarantees both exist; defensive only
        boolean hidden = net.bananemdnsa.historystages.data.graph.GraphStageData.get()
                .isEdgeHidden(edge.fromKey(), to.stageId(), to.individual());
        if (hidden && !ghostHiddenEdges) return;

        ResolvedStyle fromStyle = style(from);
        ResolvedStyle toStyle = style(to);

        float fx = camera.screenX(from.pos().x());
        float fy = camera.screenY(from.pos().y());
        float tx = camera.screenX(to.pos().x());
        float ty = camera.screenY(to.pos().y());

        GraphConfig.Graph cfg = GraphConfig.GRAPH;
        Path path = buildPath(fx, fy, tx, ty, cfg.edgeRouting.get());
        float[] xs = path.xs();
        float[] ys = path.ys();
        int last = xs.length - 1;

        // Inset the endpoints to the node boundary so the line (and its arrowhead) don't start
        // or end underneath the node shape.
        Point p0 = insetPoint(xs[0], ys[0], xs[1], ys[1], nodeRadius(fromStyle)
                * EDGE_INSETS.inset(fromStyle.shape(), xs[1] - xs[0], ys[1] - ys[0]));
        Point pn = insetPoint(xs[last], ys[last], xs[last - 1], ys[last - 1], nodeRadius(toStyle)
                * EDGE_INSETS.inset(toStyle.shape(), xs[last - 1] - xs[last], ys[last - 1] - ys[last]));
        xs[0] = p0.x();
        ys[0] = p0.y();
        xs[last] = pn.x();
        ys[last] = pn.y();

        // An OR-group edge always uses orGroupStyle, regardless of state, to read as "one of
        // several alternatives" — the met/open colour still communicates its actual state.
        GraphConfig.EdgeStyle styleEnum = edge.orGroup() ? cfg.orGroupStyle.get()
                : (edge.satisfied() ? cfg.edgeStyleMet.get() : cfg.edgeStyleOpen.get());
        int color = 0xFF000000 | ResolvedStyle.parseColor(
                edge.satisfied() ? cfg.edgeColorMet.get() : cfg.edgeColorOpen.get(), 0x999999);
        // Floor of one pixel, not 1.5 — anything higher stops the line shrinking with the rest of
        // the canvas well before the minimum zoom is reached.
        float thickness = Math.max(1.0f, cfg.edgeWidth.get() * camera.zoom());
        if (hidden) {
            styleEnum = GraphConfig.EdgeStyle.DASHED;
            color = (color & 0x00FFFFFF) | 0x60000000;
            thickness = 1.0f;
        }
        Look.HoverLines hoverMode = look().hoverLines();
        float alpha = EdgeFocus.alpha(edge.fromKey(), edge.toKey(), hoverKey, hoverMode);
        if (alpha < 1f) color = ((Math.round((color >>> 24) * alpha)) << 24) | (color & 0x00FFFFFF);
        if (EdgeFocus.touches(edge.fromKey(), edge.toKey(), hoverKey, hoverMode)) thickness += 1.0f;
        if (shadow) {
            if (hidden) return;
            color = Math.round(0x90 * alpha) << 24;
            thickness += 2.0f;
        }

        // Two independent axes: the line style says AND vs OR, the colour says satisfied vs open.
        // With the stock config that is unambiguous — AND is solid either way, so dashed means OR.
        //
        // A pack author can still set styleOpen to DASHED, at which point an open AND edge and an
        // OR edge would look the same. Rather than let them collide, OR falls back to a distinctly
        // finer dotted pattern in that case only; at default settings it gets the ordinary dash,
        // which is far easier to read than dots.
        boolean openAndAlsoDashed = cfg.edgeStyleOpen.get() == GraphConfig.EdgeStyle.DASHED;
        boolean needsFinerPattern = edge.orGroup() && openAndAlsoDashed;

        float dashLen = 0f;
        float gapLen = 0f;
        if (styleEnum == GraphConfig.EdgeStyle.DASHED) {
            if (needsFinerPattern) {
                dashLen = Math.max(2f, 2.5f * camera.zoom());
                gapLen = Math.max(2f, 3.5f * camera.zoom());
            } else {
                dashLen = Math.max(3f, 7f * camera.zoom());
                gapLen = Math.max(2f, 5f * camera.zoom());
            }
        }

        drawPath(g, xs, ys, color, thickness, dashLen, gapLen);
        if (cfg.edgeArrowheads.get()) {
            drawArrowHead(g, xs[last], ys[last], xs[last - 1], ys[last - 1], thickness, color);
        }
    }

    private Path buildPath(float fx, float fy, float tx, float ty, GraphConfig.EdgeRouting routing) {
        return switch (routing) {
            // Two horizontal legs joined by one vertical leg at the x-midpoint — the standard
            // "elbow" connector look, and what lets the path reach an arbitrary (tx,ty) while
            // only ever running horizontal or vertical.
            case ORTHOGONAL -> {
                float midX = (fx + tx) / 2f;
                yield new Path(new float[]{fx, midX, midX, tx}, new float[]{fy, fy, ty, ty});
            }
            case CURVED -> buildBezier(fx, fy, tx, ty);
            default -> new Path(new float[]{fx, tx}, new float[]{fy, ty});
        };
    }

    /** Cubic Bezier with control points offset horizontally by half the source-target span. */
    private Path buildBezier(float fx, float fy, float tx, float ty) {
        float span = (tx - fx) / 2f;
        float c1x = fx + span, c1y = fy;
        float c2x = tx - span, c2y = ty;
        float[] xs = new float[BEZIER_SEGMENTS + 1];
        float[] ys = new float[BEZIER_SEGMENTS + 1];
        for (int i = 0; i <= BEZIER_SEGMENTS; i++) {
            float t = (float) i / BEZIER_SEGMENTS;
            xs[i] = cubic(fx, c1x, c2x, tx, t);
            ys[i] = cubic(fy, c1y, c2y, ty, t);
        }
        return new Path(xs, ys);
    }

    private static float cubic(float p0, float p1, float p2, float p3, float t) {
        float u = 1f - t;
        return u * u * u * p0 + 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t * p3;
    }

    private static Point insetPoint(float fromX, float fromY, float towardX, float towardY, float radius) {
        float dx = towardX - fromX, dy = towardY - fromY;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1f) return new Point(fromX, fromY);
        return new Point(fromX + dx / len * radius, fromY + dy / len * radius);
    }

    /**
     * Draws every segment of a multi-point path, solid or dashed.
     *
     * <p>Works in line <em>height</em> rather than radius, so a single-pixel hairline is
     * expressible. Going through a radius forced a minimum height of two pixels, and since
     * everything else on the canvas keeps shrinking with the zoom, that floor is what made the
     * lines look heavier the further out you went — they were the only thing that stopped
     * getting smaller.
     */
    private void drawPath(GuiGraphicsExtractor g, float[] xs, float[] ys, int color, float thickness,
                          float dashLen, float gapLen) {
        // Thickness stays a float all the way to the vertex buffer. Rounding it to whole pixels is
        // what forced a two-pixel floor before: an integer-sized rotated rectangle either snaps up
        // to two pixels or, at one, misses pixel centres along a diagonal and breaks into specks.
        // A quad with sub-pixel corners and a filtered texture just gets fainter as it thins, the
        // way FTB Quests' dependency lines do.
        float h = Math.max(MIN_LINE_H, thickness);
        if (dashLen > 0f) {
            drawDashedPolyline(g, xs, ys, color, h, dashLen, gapLen);
            return;
        }
        // Joins only once the line is thick enough for the notch at a bend to be worth patching.
        // A curve is sampled into many short segments, so each bend turns by a couple of degrees
        // and the notch is well under a pixel on a thin line — while the dot covering it is a
        // circle texture squeezed into a few pixels, more conspicuous than the seam.
        int joinRadius = h >= 3f ? Math.round(h / 2f) : 0;
        for (int i = 0; i < xs.length - 1; i++) {
            drawSegment(g, xs[i], ys[i], xs[i + 1], ys[i + 1], h, color);
            if (i > 0 && joinRadius > 0) blitDot(g, xs[i], ys[i], joinRadius, color);
        }
        if (joinRadius > 0) {
            blitDot(g, xs[0], ys[0], joinRadius, color);
            blitDot(g, xs[xs.length - 1], ys[xs.length - 1], joinRadius, color);
        }
    }

    /**
     * Walks the whole path with a dash phase that carries across segments, so a CURVED edge's
     * many small sub-segments read as one continuous dashed line rather than restarting the
     * pattern at every sample point.
     */
    private void drawDashedPolyline(GuiGraphicsExtractor g, float[] xs, float[] ys, int color, float h,
                                    float dash, float gap) {
        float cycle = dash + gap;
        float carried = 0f;

        for (int i = 0; i < xs.length - 1; i++) {
            float x1 = xs[i], y1 = ys[i], x2 = xs[i + 1], y2 = ys[i + 1];
            float dx = x2 - x1, dy = y2 - y1;
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.5f) continue;
            float angle = (float) Math.atan2(dy, dx);

            g.pose().pushMatrix();
            g.pose().translate(x1, y1);
            g.pose().rotate(angle);

            // Stepped by dash index, not by an accumulating cursor. The previous version advanced
            // a float `pos` by a computed remainder; that remainder can be arbitrarily small, and
            // once the segment is long enough that the remainder falls below the float spacing at
            // `pos`, `pos` stops advancing and the loop never terminates. Segment length scales
            // directly with zoom, so this was reachable simply by zooming in — and it hit dashed
            // edges, which is every unsatisfied dependency and every OR group.
            float phase = carried % cycle;
            float firstStart = phase < dash ? -phase : cycle - phase;
            int maxDashes = (int) Math.ceil((len + cycle) / cycle) + 1;

            for (int k = 0; k < maxDashes; k++) {
                float start = firstStart + k * cycle;
                if (start > len) break;
                float from = Math.max(0f, start);
                float to = Math.min(len, start + dash);
                if (to > from) blitLine(g, from, to, h, color);
            }

            g.pose().popMatrix();
            carried += len;
        }
    }

    /** Draws one straight segment as a rotated quad; returns its length. */
    private float drawSegment(GuiGraphicsExtractor g, float x1, float y1, float x2, float y2,
                              float h, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.5f) return 0f;
        float angle = (float) Math.atan2(dy, dx);
        g.pose().pushMatrix();
        g.pose().translate(x1, y1);
        g.pose().rotate(angle);
        blitLine(g, 0f, len, h, color);
        g.pose().popMatrix();
        return len;
    }

    /**
     * Draws a shaft from local x = {@code s} to x = {@code e}, {@code h} pixels tall and centred
     * on the local x axis. Called inside a rotated pose, so this is a rotated quad.
     *
     * <p>Everything here is a float, right through to the vertex buffer. Both {@code fill} and
     * {@code blit} take integers, which rounds the thickness to whole pixels <em>before</em> the
     * pose rotates it — a 1.4 pixel line at an angle simply cannot be expressed, so it either
     * snaps to two pixels or falls apart. The line texture carries the soft border rows that make
     * the edge fade instead of stair-stepping, and it is filtered linearly for the same reason.
     */
    private void blitLine(GuiGraphicsExtractor g, float s, float e, float h, int color) {
        if (e <= s || h <= 0f) return;
        NodeTextures.quad(g, NodeTextures.line(), s, -h / 2f, e, h / 2f, color);
    }

    private void blitDot(GuiGraphicsExtractor g, float x, float y, int r, int color) {
        NodeTextures.blit(g, NodeTextures.circle(), Math.round(x) - r, Math.round(y) - r, r * 2, r * 2,
                NodeTextures.SIZE, NodeTextures.SIZE, color);
    }

    /** Draws the arrowhead at (tx,ty), pointing from (fromX,fromY) toward it. */
    private void drawArrowHead(GuiGraphicsExtractor g, float tx, float ty, float fromX, float fromY,
                               float thickness, int color) {
        float angle = (float) Math.atan2(ty - fromY, tx - fromX);
        // Tied to the line it terminates. The old floor of four pixels left an eight-pixel head on
        // a one-pixel line at low zoom, next to nodes barely ten pixels across.
        int ah = Math.max(2, Math.round(2.2f * thickness));
        g.pose().pushMatrix();
        g.pose().translate(tx, ty);
        g.pose().rotate(angle);
        NodeTextures.blit(g, NodeTextures.arrow(), -2 * ah, -ah, 2 * ah, 2 * ah,
                NodeTextures.SIZE, NodeTextures.SIZE, color);
        g.pose().popMatrix();
    }

    /**
     * Returns the graph key of the topmost node under (mx,my), or null. Iterates in reverse
     * draw order so a node placed on top of another (hand-placement makes this routine once
     * nodes are dragged) wins the hit rather than whichever happened to be inserted first.
     */
    String nodeAt(double mx, double my) {
        if (model == null || !camera.within(mx, my)) return null;
        for (int i = drawOrder.size() - 1; i >= 0; i--) {
            Map.Entry<String, StageGraphModel.Node> e = drawOrder.get(i);
            StageGraphModel.Node node = e.getValue();
            ResolvedStyle style = style(node);
            int cx = camera.screenX(node.pos().x());
            int cy = camera.screenY(node.pos().y());
            int r = nodeRadius(style) + HIT_PADDING;
            if (Math.abs(mx - cx) <= r && Math.abs(my - cy) <= r) {
                return e.getKey();
            }
        }
        return null;
    }

    // --- Culling ----------------------------------------------------------------------------
    //
    // Zooming in puts most of a large pack outside the window, and everything outside it was
    // still being shaped, blitted and text-measured before the scissor threw it away. These two
    // checks are deliberately arithmetic only — no style lookup, no allocation — because a cull
    // test that costs as much as the draw it skips is not worth having.

    /**
     * Half-extent generous enough to cover the largest a node can possibly draw: the biggest
     * {@code size} the config permits, at full hover lift, plus room for the label underneath.
     * Erring large only means drawing something just off screen; erring small pops nodes out of
     * existence at the edge, which is far more noticeable.
     */
    private float cullMargin() {
        return BASE_NODE_RADIUS * MAX_STYLE_SIZE * camera.zoom() * (1f + HOVER_LIFT) + LABEL_CULL_PAD;
    }

    private boolean nodeOffScreen(StageGraphModel.Node node) {
        float m = cullMargin();
        int x = camera.screenX(node.pos().x());
        int y = camera.screenY(node.pos().y());
        return x + m < camera.viewX() || x - m > camera.viewX() + camera.viewW()
                || y + m < camera.viewY() || y - m > camera.viewY() + camera.viewH();
    }

    private boolean edgeOffScreen(StageGraphModel.Edge edge) {
        StageGraphModel.Node a = model.nodes().get(edge.fromKey());
        StageGraphModel.Node b = model.nodes().get(edge.toKey());
        if (a == null || b == null) return true;

        int x1 = camera.screenX(a.pos().x()), y1 = camera.screenY(a.pos().y());
        int x2 = camera.screenX(b.pos().x()), y2 = camera.screenY(b.pos().y());
        // CURVED routing bows out from the straight line by up to half the horizontal span, so
        // the box cannot simply hug the endpoints or long curves would vanish while still visible.
        float bow = Math.abs(x2 - x1) * 0.5f + cullMargin();

        return Math.max(x1, x2) + bow < camera.viewX() || Math.min(x1, x2) - bow > camera.viewX() + camera.viewW()
                || Math.max(y1, y2) + bow < camera.viewY() || Math.min(y1, y2) - bow > camera.viewY() + camera.viewH();
    }


}
