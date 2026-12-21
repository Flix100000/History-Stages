package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.data.graph.ResolvedCanvasBackground;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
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
    /** Extra pixels added to a node's drawn radius when hit-testing, so an edge click still counts. */
    private static final int HIT_PADDING = 2;
    /** Peak scale-up applied to the hovered node, eased in via {@link Ease#outCubic}. */
    private static final float HOVER_LIFT = 0.18f;
    /** Accent used for the focused-node highlight ring, matching the editor's gold accent. */
    private static final int FOCUS_RING_COLOR = 0xFFFFCC00;

    /*
     * One batch per layer, so each layer is a few draw calls however large the pack is. Static
     * because a batch keeps its buffer memory for the session (see QuadBatch); only one graph is
     * ever on screen, and each layer is flushed before the next starts.
     */
    private static final QuadBatch EDGE_BATCH = new QuadBatch();
    /** The cuts in lane header strips; flushed before the lines so they lie underneath. */
    private static final QuadBatch GAP_BATCH = new QuadBatch();
    private static final QuadBatch SHAPE_BATCH = new QuadBatch();
    /** Its own batch: QuadBatch groups by texture, which would put a circle's shadow over a diamond. */
    private static final QuadBatch SHADOW_BATCH = new QuadBatch();
    /** Where lines meet a star, shield or polygon; worked out once per shape and direction. */
    private static final EdgeInsetCache EDGE_INSETS = new EdgeInsetCache(NodeShapeGeometry::edgeInset);
    /** Separate from the shapes so a badge never ends up under a node drawn from a later texture. */
    private static final QuadBatch BADGE_BATCH = new QuadBatch();

    /**
     * Styles resolved this frame. Every node's style is asked for several times a frame (edges,
     * shape, label, hit test), and the shared cache behind styleFor builds a string key on every
     * call - with a few thousand edges that alone was a noticeable share of the frame.
     */
    private final Map<StageGraphModel.Node, ResolvedStyle> frameStyles = new IdentityHashMap<>();

    /** Shared hover-lift progress (0..1), applied only to whichever node is under the cursor. */
    private final Anim hoverAnim = new Anim();

    private final GraphCamera camera;
    private ViewLook look;
    /** The stage under the cursor in the last drawn frame, for the screen's hover tooltip. */
    private String lastHoverKey;
    /** Hover ramp of {@link #lastHoverKey} this frame, so the edges can follow the lifted node. */
    private float lastHoverT;
    private StageGraphModel model;
    private java.util.Set<String> openLineTargets = java.util.Set.of();
    /** Stage key to the keys of the stages it depends on, for the CHAIN hover mode. */
    private Map<String, List<String>> prerequisiteKeys = Map.of();
    /** Stage key → keys of the stages that depend on it. */
    private Map<String, List<String>> dependentKeys = Map.of();
    /** The hovered stage {@link #chain} was worked out for. */
    private String chainFor;
    private Set<String> chain = Set.of();
    /** Everything that needs the hovered stage, for the chain hover mode. */
    private Set<String> chainDown = Set.of();

    /** Edge settings for this frame; see {@link #setEdgeOverride}. */
    private EdgeSettings frameEdges;
    private EdgeSettings edgeOverride;
    /** Name chips at the ends of shortened lines, as last drawn. */
    private final List<StubChip> stubChips = new ArrayList<>();
    /** Gaps cut into lane header strips where a line crosses them, collected while drawing lines. */
    private final List<float[]> headerGaps = new ArrayList<>();
    /** The stage whose chip is under the cursor: it is ringed so the player sees where the line goes. */
    private String chipTargetKey;
    /** The canvas colour, which a cut in a header strip shows. */
    private int headerGapColor;
    /** Graph key to group id, for every node in a group (a folded group's own node included). */
    private Map<String, String> groupOfKey = Map.of();
    /** Group label hit boxes of the last frame: id, x0, y0, x1, y1. */
    private final List<Object[]> groupLabels = new ArrayList<>();
    private Set<String> foldedGroups = Set.of();
    /** Folded groups' cards, by their node's graph key. */
    private Map<String, GroupFolding.Card> cards = Map.of();
    /** The font of the frame being drawn; the caption boxes are measured with it. */
    private Font frameFont;
    /** Caption boxes of this frame, an empty array for a stage without one. */
    private final Map<StageGraphModel.Node, float[]> frameLabelBoxes = new IdentityHashMap<>();
    // Bundles kept between frames, relative to the pan; see bundles().
    private EdgeBundles.Result bundleCache;
    private StageGraphModel bundleCacheModel;
    private Look.Bundling bundleCacheMode;
    private float bundleCacheTrunk = Float.NaN;
    private float bundleCacheZoom = Float.NaN;
    private float[] bundleCacheRadii;
    private List<StageGraphModel.Edge> bundleCacheEdges = List.of();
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
        Map<String, List<String>> prereqs = new HashMap<>();
        for (StageGraphModel.Edge edge : model.edges()) {
            prereqs.computeIfAbsent(edge.toKey(), k -> new ArrayList<>()).add(edge.fromKey());
        }
        prerequisiteKeys = prereqs;
        Map<String, List<String>> dependents = new HashMap<>();
        for (StageGraphModel.Edge edge : model.edges()) {
            dependents.computeIfAbsent(edge.fromKey(), k -> new ArrayList<>()).add(edge.toKey());
        }
        dependentKeys = dependents;
        net.bananemdnsa.historystages.data.graph.GraphStageData.Snapshot data =
                net.bananemdnsa.historystages.data.graph.GraphStageData.get();
        Map<String, String> groups = new HashMap<>();
        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            String group = GroupFolding.isGroupKey(e.getKey()) ? GroupFolding.groupId(e.getKey())
                    : data.groupOf(e.getValue().stageId(), e.getValue().individual());
            if (group != null && data.groups().containsKey(group)) groups.put(e.getKey(), group);
        }
        groupOfKey = groups;
        chainFor = null;
        chain = Set.of();
        chainDown = Set.of();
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
    void renderMap(GuiGraphics g, Font font, ResolvedCanvasBackground bg, int mouseX, int mouseY,
                   String focusedKey, Set<String> selected, Runnable overlay) {
        int right = Math.min(camera.viewX() + camera.viewW(), camera.clipRight());
        if (right <= camera.viewX()) return;
        g.enableScissor(camera.viewX(), camera.viewY(), right, camera.viewY() + camera.viewH());
        g.fill(camera.viewX(), camera.viewY(), right, camera.viewY() + camera.viewH(), 0xFF000000 | bg.rgb());
        headerGapColor = bg.rgb();

        // Everything in graph space shares one integer pixel grid (see screenX/screenY) and then
        // gets the camera's sub-pixel remainder applied once, here. Letting each node round its
        // own position instead means they cross pixel boundaries at different moments while
        // panning, so they shift by a pixel against each other — the map appears to shiver
        // rather than slide. One grid plus one shared offset keeps them locked together and the
        // motion smooth.
        g.pose().pushPose();
        float panX = camera.panX();
        float panY = camera.panY();
        g.pose().translate(panX - (float) Math.floor(panX), panY - (float) Math.floor(panY), 0f);

        switch (bg.mode()) {
            case "GRID" -> drawGrid(g);
            case "TEXTURE" -> drawBackgroundTexture(g, bg.texture());
            default -> { /* SOLID: the flat fill drawn above is the whole background */ }
        }
        drawCanvasShade(g, right);
        groupLabels.clear();
        if (model != null && !groupOfKey.isEmpty()) drawGroupBands(g, font, right);

        if (model != null) {
            frameStyles.clear();
            String hoverKey = camera.within(mouseX, mouseY) ? nodeAt(mouseX, mouseY) : null;
            lastHoverKey = hoverKey;
            float hover = animationsEnabled()
                    ? hoverAnim.ramp(hoverKey != null, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS)
                    : (hoverKey != null ? 1f : 0f);
            lastHoverT = hover;

            // Edges first so their lines pass behind the nodes.
            frameFont = font;
            frameLabelBoxes.clear();
            drawEdges(g.pose().last().pose(), hoverKey);
            drawStubChips(g, font, mouseX, mouseY);

            // Shapes and badges are batched; the item icons cannot be (renderItem draws on its
            // own), so they get a pass of their own. They sit at a higher z anyway, so drawing
            // them after every shape changes nothing on screen.
            // Every shadow before any shape, so no stage's shadow falls across a neighbour.
            for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                if (nodeOffScreen(e.getValue()) || cards.containsKey(e.getKey())) continue;
                drawNodeShadow(g, e.getValue(), e.getKey().equals(hoverKey) ? hover : 0f);
            }
            SHADOW_BATCH.flush();
            for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                if (nodeOffScreen(e.getValue()) || cards.containsKey(e.getKey())) continue;
                drawNodeShape(g, e.getValue(), e.getKey().equals(hoverKey) ? hover : 0f);
            }
            SHAPE_BATCH.flush();
            BADGE_BATCH.flush();
            if (!cards.isEmpty()) {
                for (Map.Entry<String, GroupFolding.Card> e : cards.entrySet()) {
                    StageGraphModel.Node node = model.nodes().get(e.getKey());
                    if (node != null) drawCard(g, font, node, e.getValue(),
                            e.getKey().equals(hoverKey) || e.getKey().equals(focusedKey) || selected.contains(e.getKey()));
                }
                g.flush();
            }
            if (iconsShown()) {
                for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                    if (nodeOffScreen(e.getValue()) || cards.containsKey(e.getKey())) continue;
                    drawNodeIcon(g, e.getValue(), e.getKey().equals(hoverKey) ? hover : 0f);
                }
            }
            if (labelsShown()) {
                for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                    if (nodeOffScreen(e.getValue()) || cards.containsKey(e.getKey())) continue;
                    drawLabel(g, font, e.getValue());
                }
            }
            if (markEmpty) {
                for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
                    if (nodeOffScreen(e.getValue()) || !isEmptyStage(e.getKey())) continue;
                    drawEmptyMarker(g, font, e.getValue());
                }
            }
            if (hoverKey != null && look().hoverLines() == Look.HoverLines.CHAIN) dimOutsideChain(g, hover);
            if (focusedKey != null && !cards.containsKey(focusedKey)) {
                StageGraphModel.Node focused = model.nodes().get(focusedKey);
                if (focused != null) drawFocusHighlight(g, focused);
            }
            if (chipTargetKey != null && !chipTargetKey.equals(focusedKey) && !cards.containsKey(chipTargetKey)) {
                // Where the chip under the cursor leads.
                StageGraphModel.Node target = model.nodes().get(chipTargetKey);
                if (target != null && !nodeOffScreen(target)) drawFocusHighlight(g, target);
            }
            for (String key : selected) {
                if (key.equals(focusedKey) || cards.containsKey(key)) continue;
                StageGraphModel.Node node = model.nodes().get(key);
                if (node != null && !nodeOffScreen(node)) drawFocusHighlight(g, node);
            }
            overlay.run();
        }

        g.pose().popPose();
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
            String group = node.stageId().startsWith("#" + GroupFolding.PREFIX)
                    ? node.stageId().substring(1 + GroupFolding.PREFIX.length()) : null;
            if (group != null) {
                // A folded group looks like its preset, or like any stage without one.
                var g = net.bananemdnsa.historystages.data.graph.GraphStageData.get().groups().get(group);
                style = StageGraphConfig.styleForPreset(g == null ? null : g.preset, node.state());
            } else {
                style = StageGraphConfig.styleFor(node.stageId(), node.individual(), node.state());
            }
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
     * <p>One quad with a repeating UV range, not one blit per tile. {@code GuiGraphics.blit} is
     * not batched: every call is its own draw, so a screenful of tiles cost hundreds of draws a
     * frame and made the whole graph, sidebar included, feel sluggish. This is a single draw at
     * any zoom, with no loop to bound.
     *
     * <p>One tile covers one grid cell, so the texture lines up with the grid instead of drifting
     * against it. Anything unusable — blank, unparseable, or a texture the pack does not ship —
     * leaves the plain fill that is already on screen; a missing-texture chequerboard behind the
     * whole graph would be far worse than a colour.
     */
    private void drawBackgroundTexture(GuiGraphics g, String texture) {
        ResourceLocation tex = ResourceLocation.tryParse(texture);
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
     * vignette is stacked rings rather than a gradient: GuiGraphics only fades vertically.
     */
    private void drawCanvasShade(GuiGraphics g, int right) {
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

    private void drawGrid(GuiGraphics g) {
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

    // --- Groups ---------------------------------------------------------------------------------

    /** Alpha of a group's band; faint, it sits under everything. */
    private static final int BAND_ALPHA = 0x2C;
    /** Alpha of the strip with the group's name above its band. */
    private static final int HEADER_ALPHA = 0x58;
    /** Height of that strip at full size; it shrinks with the rows when zoomed far out. */
    private static final int HEADER_H = 12;
    private static final int GROUP_LABEL_COLOR = 0xFFDDDDDD;
    private static final int HEADER_MUTED = 0xFFB4B4B4;
    private static final int NEUTRAL_HEADER = 0x30FFFFFF;
    private static final int PROGRESS_BG = 0xFF111111;
    private static final int PROGRESS_FG = 0xFF6FD29A;
    private static final int CARD_HOVER_RING = 0xFFF2C230;

    void setFoldedGroups(Set<String> folded) {
        this.foldedGroups = folded;
    }

    void setCards(Map<String, GroupFolding.Card> cards) {
        this.cards = cards;
    }

    /** The folded group's card at {@code graphKey}, or null when it is a stage. */
    GroupFolding.Card cardAt(String graphKey) {
        return graphKey == null ? null : cards.get(graphKey);
    }

    /** Colour of a member's dot on a folded card. */
    static int stateColor(net.bananemdnsa.historystages.data.graph.NodeState state) {
        return switch (state) {
            case UNLOCKED -> 0xFF6FD29A;
            case REACHABLE -> 0xFFE3C64A;
            case BLOCKED -> 0xFFD45A5A;
            default -> 0xFF7C7C7C;
        };
    }

    private int headerHeight() {
        return Math.min(HEADER_H, Math.round(camera.cellSize() * camera.zoom() * 0.9f));
    }

    /**
     * Each group's lane: a strip with its name, member count and progress above the rows its
     * members sit in, and a faint band behind those rows (both only where the group has a colour;
     * without one the strip is neutral and there is no band). The strip reaches across the map;
     * its text stays at the left edge while the map pans, and the whole strip folds the group.
     * Below the last lane, the stages in no group get a plain strip of their own.
     */
    private void drawGroupBands(GuiGraphics g, Font font, int right) {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int lowestGrouped = Integer.MIN_VALUE, firstUngrouped = Integer.MAX_VALUE, ungrouped = 0;
        Map<String, int[]> rows = new java.util.TreeMap<>();
        // total, unlocked
        Map<String, int[]> stats = new HashMap<>();
        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            StageGraphModel.Node node = e.getValue();
            int x = node.pos().x(), y = node.pos().y();
            minX = Math.min(minX, x);
            GroupFolding.Card card = cards.get(e.getKey());
            maxX = Math.max(maxX, card == null ? x : x + card.maxX() - card.minX());
            String group = groupOfKey.get(e.getKey());
            if (group == null) {
                firstUngrouped = Math.min(firstUngrouped, y);
                ungrouped++;
                continue;
            }
            lowestGrouped = Math.max(lowestGrouped, y);
            int[] r = rows.computeIfAbsent(group, k -> new int[]{Integer.MAX_VALUE, Integer.MIN_VALUE});
            r[0] = Math.min(r[0], y);
            r[1] = Math.max(r[1], y);
            int[] st = stats.computeIfAbsent(group, k -> new int[2]);
            if (card != null) {
                st[0] += card.members().size();
                st[1] += card.unlocked();
            } else {
                st[0]++;
                if (node.state() == net.bananemdnsa.historystages.data.graph.NodeState.UNLOCKED) st[1]++;
            }
        }
        var groups = net.bananemdnsa.historystages.data.graph.GraphStageData.get().groups();
        float half = camera.cellSize() * camera.zoom() / 2f;
        int left = Math.max(camera.viewX(), Math.round(camera.screenX(minX) - half * 2));
        int bandRight = Math.min(right, Math.round(camera.screenX(maxX) + half * 2));
        if (bandRight <= left) return;
        int headerH = headerHeight();
        boolean text = headerH >= 10;
        for (Map.Entry<String, int[]> e : rows.entrySet()) {
            var group = groups.get(e.getKey());
            if (group == null) continue;
            int bodyTop = Math.round(camera.screenY(e.getValue()[0]) - half);
            int top = bodyTop - headerH;
            int bottom = Math.round(camera.screenY(e.getValue()[1]) + half);
            if (bottom < camera.viewY() || top > camera.viewY() + camera.viewH()) continue;
            int color = group.color == null ? -1 : ResolvedStyle.parseColor(group.color, -1);
            if (color != -1) {
                g.fill(left, bodyTop, bandRight, bottom, (BAND_ALPHA << 24) | (color & 0xFFFFFF));
                g.fill(left, top, bandRight, bodyTop, (HEADER_ALPHA << 24) | (color & 0xFFFFFF));
                g.fill(left, top, left + 2, bodyTop, 0xFF000000 | color);
            } else {
                g.fill(left, top, bandRight, bodyTop, NEUTRAL_HEADER);
            }
            groupLabels.add(new Object[]{e.getKey(), left, top, bandRight, bodyTop});
            if (!text) continue;

            int[] st = stats.getOrDefault(e.getKey(), new int[2]);
            int tx = Math.max(left, camera.viewX()) + 5;
            int ty = top + (headerH - 8) / 2;
            String name = (foldedGroups.contains(e.getKey()) ? "\u25B8 " : "\u25BE ") + group.name;
            int nameColor = color == -1 ? GROUP_LABEL_COLOR : 0xFF000000 | brighten(color);
            g.pose().pushPose();
            // Above the stages and their icons, like the empty marker.
            g.pose().translate(0, 0, 250);
            g.drawString(font, name, tx, ty, nameColor, false);
            tx += font.width(name);
            String count = " \u00B7 " + st[0];
            g.drawString(font, count, tx, ty, HEADER_MUTED, false);
            tx += font.width(count) + 6;
            if (st[0] > 0 && tx + 60 < bandRight) {
                int barW = 30;
                int by = top + headerH / 2 - 1;
                g.fill(tx, by, tx + barW, by + 3, PROGRESS_BG);
                g.fill(tx, by, tx + Math.round(barW * st[1] / (float) st[0]), by + 3, PROGRESS_FG);
                g.drawString(font, st[1] + "/" + st[0], tx + barW + 4, ty, HEADER_MUTED, false);
            }
            g.pose().popPose();
        }

        // The stages in no group, when they all sit below the last lane.
        if (!rows.isEmpty() && ungrouped > 0 && firstUngrouped > lowestGrouped) {
            int bodyTop = Math.round(camera.screenY(firstUngrouped) - half);
            int top = bodyTop - headerH;
            if (bodyTop >= camera.viewY() && top <= camera.viewY() + camera.viewH()) {
                for (int x = left; x < bandRight; x += 6) g.fill(x, top, Math.min(x + 3, bandRight), top + 1, 0x60FFFFFF);
                if (text) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 250);
                    g.drawString(font, net.minecraft.network.chat.Component.translatable(
                                    "editor.historystages.graph.group.ungrouped", ungrouped).getString(),
                            Math.max(left, camera.viewX()) + 5, top + (headerH - 8) / 2 + 1, 0xFF999999, false);
                    g.pose().popPose();
                }
            }
        }
    }

    /** Screen box of a folded group's card: x0, y0, x1, y1. */
    private int[] cardBox(StageGraphModel.Node node, GroupFolding.Card card) {
        int r0 = Math.max(3, Math.round(BASE_NODE_RADIUS * camera.zoom()));
        int h = Math.max(12, Math.min(22, Math.round(r0 * 1.3f)));
        int x0 = camera.screenX(node.pos().x()) - r0;
        int x1 = camera.screenX(node.pos().x() + card.maxX() - card.minX()) + r0;
        int cy = camera.screenY(node.pos().y());
        return new int[]{x0, cy - h / 2, x1, cy - h / 2 + h};
    }

    /**
     * A folded group: one card from its first to its last member's column, in the group's colour,
     * with its name, how many stages it holds, a dot per member in that member's state, and the
     * share already unlocked. Whatever does not fit is left out, the dots first.
     */
    private void drawCard(GuiGraphics g, Font font, StageGraphModel.Node node, GroupFolding.Card card, boolean lit) {
        int[] b = cardBox(node, card);
        if (b[2] < camera.viewX() || b[0] > camera.viewX() + camera.viewW()
                || b[3] < camera.viewY() || b[1] > camera.viewY() + camera.viewH()) return;
        var group = net.bananemdnsa.historystages.data.graph.GraphStageData.get().groups().get(card.groupId());
        int color = group == null || group.color == null ? -1 : ResolvedStyle.parseColor(group.color, -1);
        int edge = color == -1 ? 0xFF8A8A8A : 0xFF000000 | color;
        int fill = color == -1 ? 0xF0202020 : 0xF0000000 | mix(color, 0x101010, 0.22f);
        if (lit) g.fill(b[0] - 2, b[1] - 2, b[2] + 2, b[3] + 2, CARD_HOVER_RING);
        g.fill(b[0], b[1], b[2], b[3], edge);
        g.fill(b[0] + 1, b[1] + 1, b[2] - 1, b[3] - 1, fill);
        int h = b[3] - b[1];
        if (h < 11) return;

        int total = card.members().size();
        int done = card.unlocked();
        int ty = b[1] + (h - 8) / 2;
        int x = b[0] + 5;
        int end = b[2] - 5;
        String ratio = done + "/" + total;
        int ratioW = font.width(ratio);
        int barW = 24;
        int dotsW = total <= 10 ? total * 6 - 2 : 0;
        String tail = " \u00B7 " + total;
        String name = "\u25B8 " + (group == null ? card.groupId() : group.name);

        int room = end - x;
        boolean showRatio = room >= font.width(name + tail) + 4 + ratioW;
        boolean showBar = showRatio && room >= font.width(name + tail) + 4 + ratioW + 4 + barW;
        boolean showDots = dotsW > 0 && showBar && room >= font.width(name + tail) + 8 + dotsW + 4 + barW + 4 + ratioW;

        int right = end;
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        if (showRatio) {
            right -= ratioW;
            g.drawString(font, ratio, right, ty, HEADER_MUTED, false);
            right -= 4;
        }
        if (showBar) {
            right -= barW;
            int by = b[1] + h / 2 - 1;
            g.fill(right, by, right + barW, by + 3, PROGRESS_BG);
            g.fill(right, by, right + Math.round(barW * done / (float) Math.max(1, total)), by + 3, PROGRESS_FG);
            right -= 4;
        }
        if (showDots) {
            right -= dotsW;
            int dy = b[1] + h / 2 - 2;
            for (int i = 0; i < total; i++) {
                int dx = right + i * 6;
                g.fill(dx - 1, dy - 1, dx + 5, dy + 5, 0xFF111111);
                g.fill(dx, dy, dx + 4, dy + 4, stateColor(card.members().get(i)));
            }
            right -= 4;
        }
        String label = font.plainSubstrByWidth(name + tail, Math.max(0, right - x));
        int nameColor = color == -1 ? GROUP_LABEL_COLOR : 0xFF000000 | brighten(color);
        g.drawString(font, label, x, ty, nameColor, false);
        g.pose().popPose();
    }

    private static int mix(int rgb, int other, float t) {
        int r = Math.round(((rgb >> 16) & 0xFF) * t + ((other >> 16) & 0xFF) * (1 - t));
        int gr = Math.round(((rgb >> 8) & 0xFF) * t + ((other >> 8) & 0xFF) * (1 - t));
        int b = Math.round((rgb & 0xFF) * t + (other & 0xFF) * (1 - t));
        return (r << 16) | (gr << 8) | b;
    }

    /** Halfway to white, so a dark band colour still makes a readable label. */
    private static int brighten(int rgb) {
        int r = (rgb >> 16) & 0xFF, gr = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return ((r + 255) / 2 << 16) | ((gr + 255) / 2 << 8) | ((b + 255) / 2);
    }

    /** The group whose strip is under the point in the last frame, or null. */
    String groupLabelAt(double mx, double my) {
        for (Object[] hit : groupLabels) {
            if (mx >= (int) hit[1] && mx < (int) hit[3] && my >= (int) hit[2] && my < (int) hit[4]) return (String) hit[0];
        }
        return null;
    }

    // --- Nodes ----------------------------------------------------------------------------------

    private int nodeRadius(ResolvedStyle style) {
        return Math.max(3, Math.round(BASE_NODE_RADIUS * (float) style.size() * camera.zoom()));
    }


    private void drawNodeShape(GuiGraphics g, StageGraphModel.Node node, float hoverT) {
        ResolvedStyle style = style(node);
        int cx = camera.screenX(node.pos().x());
        int cy = camera.screenY(node.pos().y());
        int r = nodeRadius(style);

        boolean scaled = pushHoverLift(g, cx, cy, hoverT);
        int bw = Math.max(0, Math.round(style.borderWidth() * camera.zoom()));
        int border = style.border();
        if (GraphPulse.breathes(node.state(),
                net.bananemdnsa.historystages.data.StageManager.graphKey(node.stageId(), node.individual()), openLineTargets)
                && GraphConfig.GRAPH.animations.get() && GraphConfig.GRAPH.pulseReachable.get()) {
            float phase = GraphPulse.phase(net.minecraft.Util.getMillis());
            border = GraphPulse.borderColor(border, phase);
            bw = GraphPulse.borderWidth(bw, r, phase);
        }
        NodeShapes.draw(SHAPE_BATCH, g, style.shape(), cx, cy, r, style.fillArgb(), border, bw);
        if (style.checkmark()) {
            NodeShapes.statusBadge(BADGE_BATCH, g, node.state(), cx, cy, r, style.border());
        }
        if (scaled) g.pose().popPose();
    }

    /**
     * Scales the pose about the node centre for the hover lift. The batches take the pose's
     * matrix at the moment a quad is added, so the lift survives being drawn later.
     *
     * @return whether a pose was pushed, which the caller must pop
     */
    /**
     * A soft shadow under the stage, down and to the right. It stays on the canvas while the
     * stage lifts on hover and only moves further away, which is what makes the lift read as one.
     * Two layers, the outer one fainter and a pixel wider, stand in for a blur.
     */
    private void drawNodeShadow(GuiGraphics g, StageGraphModel.Node node, float hoverT) {
        ResolvedStyle style = style(node);
        int r = nodeRadius(style);
        float lift = Ease.outCubic(hoverT);
        int scaledR = Math.round(r * (1f + HOVER_LIFT * lift));
        int off = NodeShapeGeometry.nodeShadowOffset(r, lift);
        int alpha = NodeShapeGeometry.nodeShadowAlpha(lift);
        int cx = camera.screenX(node.pos().x()) + off;
        int cy = camera.screenY(node.pos().y()) + off;
        NodeShapes.silhouette(SHADOW_BATCH, g, style.shape(), cx, cy, scaledR + 1, (alpha / 2) << 24);
        NodeShapes.silhouette(SHADOW_BATCH, g, style.shape(), cx, cy, scaledR, (alpha / 2) << 24);
    }

    private static boolean pushHoverLift(GuiGraphics g, int cx, int cy, float hoverT) {
        float scale = 1f + HOVER_LIFT * Ease.outCubic(hoverT);
        if (Math.abs(scale - 1f) <= 1.0e-3f) return false;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1f);
        g.pose().translate(-cx, -cy, 0);
        return true;
    }

    /**
     * The stage's {@code icon} item, drawn inside the node.
     *
     * <p>Sized to 1.25× the node radius, which still fits inside a diamond — its inscribed square
     * has a side of about 1.41× the radius, and the diamond is the tightest of the five shapes.
     * Below a few pixels the sprite is a smudge rather than a symbol, so it is dropped instead.
     */
    private void drawNodeIcon(GuiGraphics g, StageGraphModel.Node node, float hoverT) {
        if (node.icon() == null || node.icon().isEmpty()) return;
        ItemStack stack = iconStack(node.icon());
        if (stack.isEmpty()) return;

        int r = nodeRadius(style(node));
        float side = r * 1.25f;
        if (side < 6f) return;

        int cx = camera.screenX(node.pos().x());
        int cy = camera.screenY(node.pos().y());
        boolean scaled = pushHoverLift(g, cx, cy, hoverT);
        g.pose().pushPose();
        g.pose().translate(cx - side / 2f, cy - side / 2f, 0);
        g.pose().scale(side / 16f, side / 16f, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
        if (scaled) g.pose().popPose();
    }

    /** Cached: this runs once per visible node per frame, and a registry lookup is not free. */
    private ItemStack iconStack(String id) {
        return iconCache.computeIfAbsent(id, key -> {
            ResourceLocation rl = ResourceLocation.tryParse(key);
            if (rl == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.get(rl);
            // An unknown id resolves to AIR rather than null, so both cases land here.
            return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        });
    }

    /** A small grey "∅" tag on the node's upper right: the stage gates nothing. */
    private void drawEmptyMarker(GuiGraphics g, Font font, StageGraphModel.Node node) {
        int r = nodeRadius(style(node));
        int size = NodeShapeGeometry.emptyMarkerSize(r);
        if (size == 0) return;
        int cx = camera.screenX(node.pos().x());
        int cy = camera.screenY(node.pos().y());
        float scale = size / 10f;
        int x = cx + Math.round(r * 0.6f);
        int y = cy - Math.round(r * 0.6f) - size + 2;
        g.pose().pushPose();
        // Above the item icons, which renderItem draws at a raised z.
        g.pose().translate(0, 0, 250);
        g.fill(x, y, x + size, y + size, 0xFF777777);
        g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF2A2A2A);
        g.pose().translate(x + size / 2f, y + size / 2f, 0);
        g.pose().scale(scale, scale, 1f);
        String mark = "\u2205";
        g.drawString(font, mark, -font.width(mark) / 2, -4, 0xFFBBBBBB, false);
        g.pose().popPose();
    }

    private void drawLabel(GuiGraphics g, Font font, StageGraphModel.Node node) {
        String text = labelText(node);
        if (text == null) return;
        ResolvedStyle style = style(node);
        ViewLook l = look();
        float size = labelScale();
        int color = 0xFF000000 | (l.labelColor() >= 0 ? l.labelColor() : style.labelColor());
        int cx = camera.screenX(node.pos().x());
        int topY = camera.screenY(node.pos().y()) + nodeRadius(style) + 2;
        g.pose().pushPose();
        g.pose().translate(cx, topY, 0);
        g.pose().scale(camera.zoom() * size, camera.zoom() * size, 1f);
        int tw = font.width(text);
        if (l.labelBackground() == Look.LabelBackground.BAND) {
            g.fill(-tw / 2 - 3, -2, tw - tw / 2 + 3, 10, 0xA0000000);
        }
        // Minecraft's own text shadow, so a name stays readable on light canvases like oak.
        g.drawString(font, text, -tw / 2, 0, color, l.labelShadow());
        g.pose().popPose();
    }

    /** The caption under a stage, or null when its style shows none. */
    private String labelText(StageGraphModel.Node node) {
        ResolvedStyle style = style(node);
        if ("NONE".equals(style.label())) return null;
        String text = "ID".equals(style.label()) ? node.stageId() : node.label();
        return text == null || text.isEmpty() ? null : text;
    }

    private float labelScale() {
        return switch (look().labelSize()) {
            case SMALL -> 0.8f;
            case LARGE -> 1.25f;
            default -> 1f;
        };
    }

    /** Whether captions are drawn at the current zoom ({@code [look.view] lodCaptions}). */
    private boolean labelsShown() {
        return camera.zoom() * 100f >= look().lodCaptions();
    }

    /**
     * Whether the item icons are drawn at the current zoom ({@code [look.view] lodIcons}). Below
     * that the map is at its lowest detail, and the lines thin out and fade with it.
     */
    private boolean iconsShown() {
        return camera.zoom() * 100f >= look().lodIcons();
    }

    /** Dot colour of a stage on the minimap: its border colour, which carries its state. */
    /** The group the stage at {@code graphKey} belongs to, or null. */
    String groupOf(String graphKey) {
        return groupOfKey.get(graphKey);
    }

    int minimapColor(StageGraphModel.Node node) {
        return 0xFF000000 | style(node).border();
    }

    ViewLook viewLook() {
        return look();
    }

    /** Share of a stage outside the hovered chain that the canvas colour covers. */
    private static final float CHAIN_VEIL = 0.6f;

    /**
     * In the chain hover mode, veils every stage that is neither needed by the hovered one nor
     * needs it, the same way its lines are faded.
     */
    private void dimOutsideChain(GuiGraphics g, float hoverT) {
        int veil = (Math.round(255 * CHAIN_VEIL * hoverT) << 24) | (headerGapColor & 0xFFFFFF);
        if ((veil >>> 24) == 0) return;
        g.pose().pushPose();
        // Above the item icons, which renderItem draws at a raised z.
        g.pose().translate(0, 0, 300);
        for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
            String key = e.getKey();
            if (chain.contains(key) || chainDown.contains(key) || cards.containsKey(key)) continue;
            StageGraphModel.Node node = e.getValue();
            if (nodeOffScreen(node)) continue;
            ResolvedStyle style = style(node);
            int cx = camera.screenX(node.pos().x());
            int cy = camera.screenY(node.pos().y());
            NodeShapes.draw(g, NodeShapeGeometry.standInShape(style.shape()), cx, cy, nodeRadius(style) + 1,
                    veil, veil, 0);
            float[] box = labelBox(node);
            if (box != null) {
                g.fill(Math.round(box[0]), Math.round(box[1]), Math.round(box[2]), Math.round(box[3]), veil);
            }
        }
        g.pose().popPose();
    }

    private void drawFocusHighlight(GuiGraphics g, StageGraphModel.Node node) {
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

    /** Rounded elbows bend with this share of a grid cell as their radius. */
    private static final float CORNER_RADIUS_CELLS = 0.25f;
    /** How strongly lines fade at the lowest level of detail. */
    private static final float LOD_LINE_ALPHA = 0.55f;
    /** A shortened long line keeps this share of a grid cell at each end. */
    private static final float STUB_CELLS = 0.6f;
    /** Longest stage name a shortened line's chip shows before it is cut. */
    private static final int STUB_NAME_MAX = 14;
    /** Lines of the hovered stage's chain, in the chain hover mode. */
    private static final int CHAIN_COLOR = 0xFFF2C230;

    /**
     * How one line, or one bundled trunk, is drawn this frame.
     *
     * @param c0   colour at the start of the line; {@code c1} at its end (equal unless a gradient)
     * @param lit  pointed at through the hover, so a shortened line is drawn in full
     */
    private record Stroke(int c0, int c1, float thickness, float lineThickness, float dash, float gap,
                          float pad, boolean lit) {}

    /**
     * Every line in two passes at most (the shadow pass, if on, and the lines), each a handful of
     * draw calls. Bundled trunks are drawn last in each pass, over the lines that feed them.
     */
    private void drawEdges(Matrix4f matrix, String hoverKey) {
        ViewLook l = look();
        frameEdges = edgeOverride != null ? edgeOverride : EdgeSettings.fromConfig();
        stubChips.clear();
        headerGaps.clear();
        if (l.hoverLines() == Look.HoverLines.CHAIN && !java.util.Objects.equals(chainFor, hoverKey)) {
            chain = EdgeFocus.chain(hoverKey, prerequisiteKeys);
            chainDown = EdgeFocus.dependents(hoverKey, dependentKeys);
            chainFor = hoverKey;
        }
        net.bananemdnsa.historystages.data.graph.GraphStageData.Snapshot data =
                net.bananemdnsa.historystages.data.graph.GraphStageData.get();
        List<StageGraphModel.Edge> live = new ArrayList<>();
        List<StageGraphModel.Edge> ghosts = new ArrayList<>();
        for (StageGraphModel.Edge edge : model.edges()) {
            StageGraphModel.Node to = model.nodes().get(edge.toKey());
            if (to == null || !model.nodes().containsKey(edge.fromKey())) continue;
            if (data.isEdgeHidden(edge.fromKey(), to.stageId(), to.individual())) {
                if (ghostHiddenEdges) ghosts.add(edge);
            } else {
                live.add(edge);
            }
        }
        EdgeBundles.Result bundles = bundles(live, l);

        for (int pass = l.lineShadow() ? 0 : 1; pass < 2; pass++) {
            boolean shadow = pass == 0;
            for (int i = 0; i < live.size(); i++) {
                StageGraphModel.Edge edge = live.get(i);
                if (edgeOffScreen(edge)) continue;
                drawEdgePart(matrix, edge, false, bundles, i, hoverKey, shadow);
            }
            if (!shadow) {
                for (StageGraphModel.Edge edge : ghosts) {
                    if (edgeOffScreen(edge)) continue;
                    drawEdgePart(matrix, edge, true, null, -1, hoverKey, false);
                }
            }
            if (bundles != null) {
                for (EdgeBundles.Trunk trunk : bundles.trunks()) drawTrunk(matrix, trunk, live, hoverKey, shadow);
            }
            if (!headerGaps.isEmpty()) {
                // Under the lines: the strip is cut where a line crosses it, the line runs through.
                int gap = 0xFF000000 | (headerGapColor & 0xFFFFFF);
                for (float[] r : headerGaps) GAP_BATCH.rect(NodeTextures.rect(), matrix, r[0], r[1], r[2], r[3], gap);
                headerGaps.clear();
                GAP_BATCH.flush();
            }
            EDGE_BATCH.flush();
        }
    }

    /**
     * Null while bundling is off.
     *
     * <p>Working the bundles out walks every line and builds maps of them, too much to repeat
     * every frame on a large pack. It is done relative to the camera's pan and kept: while only
     * the pan changes (dragging, scrolling), the kept result is just moved along. It is worked
     * out again when the lines, the zoom, the bundling settings or a stage's size change.
     */
    private EdgeBundles.Result bundles(List<StageGraphModel.Edge> live, ViewLook l) {
        if (l.bundleLines() == Look.Bundling.OFF || live.size() < 2) {
            bundleCache = null;
            bundleCacheEdges = List.of();
            return null;
        }
        float trunk = l.bundleLength() * camera.zoom();
        // Stage sizes come from styles that the look editor can change without a new model.
        float[] radii = new float[live.size() * 2];
        for (int i = 0; i < live.size(); i++) {
            StageGraphModel.Edge edge = live.get(i);
            radii[2 * i] = nodeRadius(style(model.nodes().get(edge.fromKey())));
            radii[2 * i + 1] = nodeRadius(style(model.nodes().get(edge.toKey())));
        }
        Look.Bundling mode = l.bundleLines();
        boolean fresh = bundleCache != null
                && bundleCacheModel == model
                && bundleCacheMode == mode
                && bundleCacheTrunk == trunk
                && bundleCacheZoom == camera.zoom()
                && java.util.Arrays.equals(bundleCacheRadii, radii)
                && bundleCacheEdges.equals(live);
        if (!fresh) {
            List<String> from = new ArrayList<>(live.size());
            List<String> to = new ArrayList<>(live.size());
            for (StageGraphModel.Edge edge : live) {
                from.add(edge.fromKey());
                to.add(edge.toKey());
            }
            Map<String, Float> reach = new HashMap<>();
            for (int i = 0; i < live.size(); i++) {
                reach.put(live.get(i).fromKey(), radii[2 * i] + trunk);
                reach.put(live.get(i).toKey(), radii[2 * i + 1] + trunk);
            }
            float unit = camera.cellSize() * camera.zoom();
            // The same rounding as GraphCamera.screenX/Y, without the pan.
            EdgeBundles.Positions pos = new EdgeBundles.Positions() {
                @Override
                public float x(String key) {
                    return Math.round(model.nodes().get(key).pos().x() * unit);
                }

                @Override
                public float y(String key) {
                    return Math.round(model.nodes().get(key).pos().y() * unit);
                }

                @Override
                public float reach(String key) {
                    return reach.get(key);
                }
            };
            bundleCache = EdgeBundles.compute(from, to, pos,
                    mode == Look.Bundling.TARGETS || mode == Look.Bundling.BOTH,
                    mode == Look.Bundling.SOURCES || mode == Look.Bundling.BOTH);
            bundleCacheModel = model;
            bundleCacheMode = mode;
            bundleCacheTrunk = trunk;
            bundleCacheZoom = camera.zoom();
            bundleCacheRadii = radii;
            bundleCacheEdges = List.copyOf(live);
        }
        return bundleCache.shifted((float) Math.floor(camera.panX()), (float) Math.floor(camera.panY()));
    }

    /**
     * One line, from its source (or the junction its source's trunk fans out at) to its target
     * (or the junction it merges into before it).
     *
     * @param hidden a line switched off in the lines popup, drawn as a faint trace
     * @param shadow draw this line's dark underlay instead of the line itself
     */
    private void drawEdgePart(Matrix4f matrix, StageGraphModel.Edge edge, boolean hidden,
                              EdgeBundles.Result bundles, int index, String hoverKey, boolean shadow) {
        StageGraphModel.Node from = model.nodes().get(edge.fromKey());
        StageGraphModel.Node to = model.nodes().get(edge.toKey());
        Stroke stroke = edgeStroke(edge, from, to, hidden, hoverKey, shadow);
        if (stroke == null) return;

        boolean startJ = bundles != null && bundles.startsAtJunction(index);
        boolean endJ = bundles != null && bundles.endsAtJunction(index);
        float cfx = camera.screenX(from.pos().x()), cfy = camera.screenY(from.pos().y());
        float ctx = camera.screenX(to.pos().x()), cty = camera.screenY(to.pos().y());
        // A folded group's lines leave its card on the right and come in on the left; a stage
        // that sits within the card's columns is reached from its top or bottom edge instead.
        GroupFolding.Card fromCard = cards.get(edge.fromKey());
        GroupFolding.Card toCard = cards.get(edge.toKey());
        float rawFx = cfx, rawFy = cfy, rawTx = ctx, rawTy = cty;
        if (fromCard != null) {
            float[] p = cardPort(cardBox(from, fromCard), rawTx, rawTy, true);
            cfx = p[0];
            cfy = p[1];
        }
        if (toCard != null) {
            float[] p = cardPort(cardBox(to, toCard), rawFx, rawFy, false);
            ctx = p[0];
            cty = p[1];
        }
        float fx = startJ ? bundles.startX()[index] : cfx;
        float fy = startJ ? bundles.startY()[index] : cfy;
        float tx = endJ ? bundles.endX()[index] : ctx;
        float ty = endJ ? bundles.endY()[index] : cty;

        GraphConfig.EdgeRouting routing = frameEdges.routing();
        boolean crossesLanes = !java.util.Objects.equals(groupOfKey.get(edge.fromKey()), groupOfKey.get(edge.toKey()));
        // Metro's diagonals stay inside a lane; between lanes the line drops straight down the
        // gap between two columns, as the rounded routing does.
        if (routing == GraphConfig.EdgeRouting.METRO && crossesLanes) routing = GraphConfig.EdgeRouting.ORTHOGONAL_ROUNDED;
        EdgePaths.Path path = buildPath(fx, fy, tx, ty, routing);
        path = trimAtNodes(path, startJ || fromCard != null ? null : from, edge.fromKey(),
                endJ || toCard != null ? null : to, edge.toKey(), hoverKey);
        if (path == null) return;

        boolean arrow = !endJ && frameEdges.arrowheads();
        int stubCells = look().stubLength();
        if (stubCells > 0 && !hidden && !stroke.lit()) {
            float unit = camera.cellSize() * camera.zoom();
            if (Math.hypot(ctx - cfx, cty - cfy) > stubCells * unit) {
                float stub = Math.max(6f, STUB_CELLS * unit);
                float len = EdgePaths.length(path);
                if (len > 2 * stub + 1f) {
                    EdgePaths.Path head = EdgePaths.slice(path, 0f, stub);
                    EdgePaths.Path tail = EdgePaths.slice(path, len - stub, len);
                    strokePath(matrix, head, stroke, 0f, stub / len, false);
                    strokePath(matrix, tail, stroke, 1f - stub / len, 1f, arrow);
                    if (!shadow) {
                        if (head != null) addStubChip(head, true, edge.toKey(), to, stroke);
                        if (tail != null) addStubChip(tail, false, edge.fromKey(), from, stroke);
                    }
                    return;
                }
            }
        }
        if (crossesLanes && !shadow && !hidden) cutHeaders(path, stroke.thickness());
        strokePath(matrix, path, stroke, 0f, 1f, arrow);
    }

    /**
     * Lane header strips a path's vertical stretches cross, cut open a little wider than the
     * line, so the line reads as passing between two lanes rather than over a heading.
     */
    private void cutHeaders(EdgePaths.Path path, float thickness) {
        if (groupLabels.isEmpty()) return;
        float[] xs = path.xs(), ys = path.ys();
        float half = thickness / 2f + 2f;
        for (int i = 0; i < xs.length - 1; i++) {
            float x0 = xs[i], y0 = ys[i], x1 = xs[i + 1], y1 = ys[i + 1];
            if (Math.abs(x1 - x0) > 0.5f) continue;
            float top = Math.min(y0, y1), bottom = Math.max(y0, y1);
            for (Object[] lane : groupLabels) {
                int hTop = (int) lane[2], hBottom = (int) lane[4];
                if (bottom <= hTop || top >= hBottom) continue;
                if (x0 < (int) lane[1] || x0 > (int) lane[3]) continue;
                headerGaps.add(new float[]{x0 - half, hTop, x0 + half, hBottom});
            }
        }
    }

    /**
     * A shortened line's end, labelled with the stage at its other end.
     *
     * @param atStart the stub leaving the source; its chip names the target and points on
     */
    private void addStubChip(EdgePaths.Path stub, boolean atStart, String otherKey,
                             StageGraphModel.Node other, Stroke stroke) {
        if (frameFont == null || !labelsShown() || other == null) return;
        String name = other.label();
        if (name == null || name.isEmpty()) return;
        if (name.length() > STUB_NAME_MAX) name = name.substring(0, STUB_NAME_MAX - 1) + "\u2026";
        String text = atStart ? "\u2192 " + name : name + " \u2192";
        float[] xs = stub.xs(), ys = stub.ys();
        int last = xs.length - 1;
        // The chip sits at the stub's loose end: past the end of the source's stub, before the
        // start of the target's.
        float ax = atStart ? xs[last] : xs[0], ay = atStart ? ys[last] : ys[0];
        float bx = atStart ? xs[Math.max(0, last - 1)] : xs[Math.min(last, 1)];
        float by = atStart ? ys[Math.max(0, last - 1)] : ys[Math.min(last, 1)];
        float scale = chipScale();
        float w = (frameFont.width(text) + 6) * scale, h = 11 * scale;
        // Pushed off the loose end along the line's direction, so it continues the line.
        float dx = ax - bx, dy = ay - by;
        float x0, y0;
        // Away from the rest of the stub: (dx, dy) points from the stub towards the loose end.
        if (Math.abs(dx) >= Math.abs(dy)) {
            x0 = dx >= 0 ? ax + 1 : ax - w - 1;
            y0 = ay - h / 2f;
        } else {
            x0 = ax - w / 2f;
            y0 = dy >= 0 ? ay + 1 : ay - h - 1;
        }
        // Where that lands on a stage or another chip, beside the end instead; with no free
        // place the line keeps its plain end.
        float[][] places = {{x0, y0}, {ax - w / 2f, ay + 3}, {ax - w / 2f, ay - h - 3},
                {ax - w - 2, ay + 3}, {ax + 2, ay + 3}, {ax - w - 2, ay - h - 3}, {ax + 2, ay - h - 3}};
        for (float[] p : places) {
            if (chipFree(p[0], p[1], w, h)) {
                stubChips.add(new StubChip(p[0], p[1], w, h, text, otherKey, stroke.c0() | 0xFF000000, scale));
                return;
            }
        }
    }

    /** No stage and no chip already placed covers this box. */
    private boolean chipFree(float x, float y, float w, float h) {
        for (StubChip c : stubChips) {
            if (x < c.x() + c.w() && x + w > c.x() && y < c.y() + c.h() && y + h > c.y()) return false;
        }
        for (Map.Entry<String, StageGraphModel.Node> e : drawOrder) {
            StageGraphModel.Node node = e.getValue();
            if (nodeOffScreen(node)) continue;
            float cx = camera.screenX(node.pos().x()), cy = camera.screenY(node.pos().y());
            float r = nodeRadius(style(node)) + 2f;
            if (x < cx + r && x + w > cx - r && y < cy + r && y + h > cy - r) return false;
            float[] label = labelBox(node);
            if (label != null && x < label[2] && x + w > label[0] && y < label[3] && y + h > label[1]) return false;
        }
        return true;
    }

    private float chipScale() {
        return Math.max(0.5f, Math.min(1f, camera.zoom() * labelScale()));
    }

    /** One name chip; see {@link #addStubChip}. */
    private record StubChip(float x, float y, float w, float h, String text, String targetKey, int color, float scale) {}

    /** Draws the chips collected with the lines, above the lines and below the stages. */
    private void drawStubChips(GuiGraphics g, Font font, double mouseX, double mouseY) {
        chipTargetKey = null;
        if (stubChips.isEmpty()) return;
        for (StubChip c : stubChips) {
            boolean over = mouseX >= c.x() && mouseX < c.x() + c.w() && mouseY >= c.y() && mouseY < c.y() + c.h();
            if (over) chipTargetKey = c.targetKey();
            g.pose().pushPose();
            g.pose().translate(c.x(), c.y(), 0);
            g.pose().scale(c.scale(), c.scale(), 1f);
            int w = Math.round(c.w() / c.scale()), h = 11;
            int frame = over ? 0xFFF2C230 : 0xFF5A5A5A;
            g.fill(0, 0, w, h, frame);
            g.fill(1, 1, w - 1, h - 1, 0xF0202020);
            g.drawString(font, c.text(), 3, 2, over ? 0xFFFFFFFF : 0xFFB8B8B8, false);
            g.pose().popPose();
        }
        // The stage shapes draw straight to the screen; without this the chips would land on top.
        g.flush();
    }

    /** The stage a shortened line's chip under the cursor leads to, or null. */
    String stubChipTarget(double mx, double my) {
        for (int i = stubChips.size() - 1; i >= 0; i--) {
            StubChip c = stubChips.get(i);
            if (mx >= c.x() && mx < c.x() + c.w() && my >= c.y() && my < c.y() + c.h()) return c.targetKey();
        }
        return null;
    }

    /**
     * Draws with these edge settings instead of the config's, until set back to null. The look
     * editor's preview uses it to show values that are not saved yet.
     */
    void setEdgeOverride(EdgeSettings settings) {
        this.edgeOverride = settings;
    }

    /**
     * Where a line meets a card: its right edge for a line going on to the right, its left edge
     * for one coming in from the left, otherwise the top or bottom edge facing the other end.
     */
    private static float[] cardPort(int[] b, float ox, float oy, boolean outgoing) {
        float cy = (b[1] + b[3]) / 2f;
        if (outgoing && ox >= b[2]) return new float[]{b[2], cy};
        if (!outgoing && ox <= b[0]) return new float[]{b[0], cy};
        float x = Math.max(b[0] + 4, Math.min(b[2] - 4, ox));
        return new float[]{x, oy > cy ? b[3] : b[1]};
    }

    /** The shared stretch between a stage and the junction its bundled lines meet at. */
    private void drawTrunk(Matrix4f matrix, EdgeBundles.Trunk trunk, List<StageGraphModel.Edge> live,
                           String hoverKey, boolean shadow) {
        StageGraphModel.Node node = model.nodes().get(trunk.nodeKey());
        if (node == null || nodeOffScreen(node)) return;
        Stroke stroke = trunkStroke(trunk, node, live, hoverKey, shadow);
        if (stroke == null) return;
        float nx = camera.screenX(node.pos().x()), ny = camera.screenY(node.pos().y());
        EdgePaths.Path path = trunk.atTarget()
                ? trimAtNodes(EdgePaths.straight(trunk.jx(), trunk.jy(), nx, ny), null, null, node, trunk.nodeKey(), hoverKey)
                : trimAtNodes(EdgePaths.straight(nx, ny, trunk.jx(), trunk.jy()), node, trunk.nodeKey(), null, null, hoverKey);
        if (path == null) return;
        strokePath(matrix, path, stroke, 0f, 1f, trunk.atTarget() && frameEdges.arrowheads());
        if (!shadow) {
            // The point where the bundled lines meet, so a bundle reads as one.
            float r = Math.max(2f, stroke.lineThickness() + 1.5f);
            EDGE_BATCH.rect(NodeTextures.circle(), matrix, trunk.jx() - r, trunk.jy() - r,
                    trunk.jx() + r, trunk.jy() + r, stroke.c0());
        }
    }

    /**
     * Pulls the ends of a path off the stages it touches (null where it ends at a junction), so
     * neither the line nor its arrowhead starts or ends underneath a shape or its caption. The
     * hovered stage is drawn lifted, up to 18 % larger, so its lines stop at the lifted outline.
     * Null when nothing is left between the two stages.
     */
    private EdgePaths.Path trimAtNodes(EdgePaths.Path path, StageGraphModel.Node from, String fromKey,
                                       StageGraphModel.Node to, String toKey, String hoverKey) {
        float[] xs = path.xs(), ys = path.ys();
        int last = xs.length - 1;
        float startCut = 0f, endCut = 0f;
        if (from != null) {
            ResolvedStyle s = style(from);
            startCut = nodeRadius(s) * liftScale(fromKey, hoverKey)
                    * EDGE_INSETS.inset(s.shape(), xs[1] - xs[0], ys[1] - ys[0]);
        }
        if (to != null) {
            ResolvedStyle s = style(to);
            endCut = nodeRadius(s) * liftScale(toKey, hoverKey)
                    * EDGE_INSETS.inset(s.shape(), xs[last - 1] - xs[last], ys[last - 1] - ys[last]);
        }
        float len = EdgePaths.length(path);
        EdgePaths.Path out = EdgePaths.slice(path, startCut, len - endCut);
        if (out == null) return null;
        // A line that reaches a stage through its caption stops at the caption.
        if (to != null) {
            float[] box = labelBox(to);
            if (box != null) out = EdgePaths.clipEnd(out, box[0], box[1], box[2], box[3]);
        }
        if (from != null) {
            float[] box = labelBox(from);
            if (box != null) out = EdgePaths.clipStart(out, box[0], box[1], box[2], box[3]);
        }
        return out;
    }

    private Stroke edgeStroke(StageGraphModel.Edge edge, StageGraphModel.Node from, StageGraphModel.Node to,
                              boolean hidden, String hoverKey, boolean shadow) {
        EdgeSettings cfg = frameEdges;
        // An OR-group edge always uses orGroupStyle, regardless of state, to read as "one of
        // several alternatives" — the met/open colour still communicates its actual state.
        GraphConfig.EdgeStyle styleEnum = edge.orGroup() ? cfg.orGroupStyle()
                : (edge.satisfied() ? cfg.styleMet() : cfg.styleOpen());
        LineTier tier = tier(edge.satisfied(), to);
        int c0, c1;
        float thickness = baseThickness();
        switch (look().lineColors()) {
            case SOURCE -> c0 = c1 = 0xFF000000 | style(from).border();
            case GRADIENT -> {
                c0 = 0xFF000000 | style(from).border();
                c1 = 0xFF000000 | style(to).border();
            }
            default -> {
                c0 = c1 = tierColor(tier);
                // The next step is the line to follow, so it is drawn a little heavier.
                if (tier == LineTier.NEXT) thickness += 1.0f;
            }
        }
        if (hidden) {
            styleEnum = GraphConfig.EdgeStyle.DASHED;
            c0 = c1 = (tierColor(tier) & 0x00FFFFFF) | 0x60000000;
            thickness = 1.0f;
            if (shadow) return null;
        }
        Look.HoverLines mode = look().hoverLines();
        float alpha = EdgeFocus.alpha(edge.fromKey(), edge.toKey(), hoverKey, mode, chain, chainDown);
        boolean lit = EdgeFocus.touches(edge.fromKey(), edge.toKey(), hoverKey, mode, chain, chainDown);
        if (lit && mode == Look.HoverLines.CHAIN && !hidden) c0 = c1 = CHAIN_COLOR;
        return finish(styleEnum, edge.orGroup(), c0, c1, thickness, alpha, lit, shadow);
    }

    /** What a line means for the player: done, the next step, or further ahead. */
    private enum LineTier { MET, NEXT, OPEN }

    private static LineTier tier(boolean satisfied, StageGraphModel.Node to) {
        if (!satisfied) return LineTier.OPEN;
        return to != null && to.state() == net.bananemdnsa.historystages.data.graph.NodeState.REACHABLE
                ? LineTier.NEXT : LineTier.MET;
    }

    private int tierColor(LineTier tier) {
        return switch (tier) {
            case MET -> frameEdges.colorMet();
            case NEXT -> frameEdges.colorNext();
            case OPEN -> frameEdges.colorOpen();
        };
    }

    /**
     * A trunk stands for all its lines: met only when every one is, dashed only when every one is,
     * as bright as the brightest of them.
     */
    private Stroke trunkStroke(EdgeBundles.Trunk trunk, StageGraphModel.Node node,
                               List<StageGraphModel.Edge> live, String hoverKey, boolean shadow) {
        EdgeSettings cfg = frameEdges;
        Look.HoverLines mode = look().hoverLines();
        boolean allMet = true, allDashed = true, anyOr = false, lit = false;
        float alpha = 0f;
        int sourceColor = 0;
        boolean sameSource = true;
        for (int k = 0; k < trunk.members().length; k++) {
            StageGraphModel.Edge edge = live.get(trunk.members()[k]);
            allMet &= edge.satisfied();
            anyOr |= edge.orGroup();
            GraphConfig.EdgeStyle s = edge.orGroup() ? cfg.orGroupStyle()
                    : (edge.satisfied() ? cfg.styleMet() : cfg.styleOpen());
            allDashed &= s == GraphConfig.EdgeStyle.DASHED;
            alpha = Math.max(alpha, EdgeFocus.alpha(edge.fromKey(), edge.toKey(), hoverKey, mode, chain, chainDown));
            lit |= EdgeFocus.touches(edge.fromKey(), edge.toKey(), hoverKey, mode, chain, chainDown);
            int c = style(model.nodes().get(edge.fromKey())).border();
            if (k == 0) sourceColor = c;
            else sameSource &= c == sourceColor;
        }
        // A trunk into a stage is the next step exactly when its lines are; out of a stage its
        // lines lead to different stages, so it only says whether the stage itself is done.
        LineTier tier = trunk.atTarget() ? tier(allMet, node) : (allMet ? LineTier.MET : LineTier.OPEN);
        int color = tierColor(tier);
        float thickness = baseThickness();
        Look.LineColors colors = look().lineColors();
        if (colors != Look.LineColors.STATE) {
            if (!trunk.atTarget() || colors == Look.LineColors.GRADIENT) color = 0xFF000000 | style(node).border();
            else if (sameSource) color = 0xFF000000 | sourceColor;
        } else if (tier == LineTier.NEXT) {
            thickness += 1.0f;
        }
        if (lit && mode == Look.HoverLines.CHAIN) color = CHAIN_COLOR;
        GraphConfig.EdgeStyle styleEnum = allDashed ? GraphConfig.EdgeStyle.DASHED : GraphConfig.EdgeStyle.SOLID;
        return finish(styleEnum, anyOr && allDashed, color, color, thickness, alpha, lit, shadow);
    }

    /** Applies the hover, the shadow pass and the dash pattern; null for a line not drawn at all. */
    private Stroke finish(GraphConfig.EdgeStyle styleEnum, boolean orGroup, int c0, int c1, float thickness,
                          float alpha, boolean lit, boolean shadow) {
        if (!iconsShown()) {
            // Lowest detail: the lines step back behind the stages.
            alpha *= LOD_LINE_ALPHA;
            thickness = 1.0f;
        }
        if (alpha <= 0f) return null;
        if (alpha < 1f) {
            c0 = fade(c0, alpha);
            c1 = fade(c1, alpha);
        }
        if (lit) thickness += 1.0f;
        // The arrowhead is sized from the line itself. The shadow pass widens the line by two
        // pixels, and sizing the head from that wider line made the dark head more than twice
        // the coloured one, so on thin lines the arrow read as a dark triangle.
        float lineThickness = thickness;
        float pad = 0f;
        if (shadow) {
            c0 = c1 = Math.round(0x90 * alpha) << 24;
            thickness += 2.0f;
            pad = 1.0f;
        }

        // Two independent axes: the line style says AND vs OR, the colour says satisfied vs open.
        // With the stock config that is unambiguous — AND is solid either way, so dashed means OR.
        //
        // A pack author can still set styleOpen to DASHED, at which point an open AND edge and an
        // OR edge would look the same. Rather than let them collide, OR falls back to a distinctly
        // finer dotted pattern in that case only; at default settings it gets the ordinary dash,
        // which is far easier to read than dots.
        boolean needsFinerPattern = orGroup && frameEdges.styleOpen() == GraphConfig.EdgeStyle.DASHED;
        float dashLen = 0f, gapLen = 0f;
        if (styleEnum == GraphConfig.EdgeStyle.DASHED) {
            if (needsFinerPattern) {
                dashLen = Math.max(2f, 2.5f * camera.zoom());
                gapLen = Math.max(2f, 3.5f * camera.zoom());
            } else {
                dashLen = Math.max(3f, 7f * camera.zoom());
                gapLen = Math.max(2f, 5f * camera.zoom());
            }
        }
        return new Stroke(c0, c1, thickness, lineThickness, dashLen, gapLen, pad, lit);
    }

    /** Floor of one pixel, not 1.5 — anything higher stops the line shrinking with the canvas. */
    private float baseThickness() {
        return Math.max(1.0f, frameEdges.width() * camera.zoom());
    }

    private static int fade(int color, float alpha) {
        return (Math.round((color >>> 24) * alpha) << 24) | (color & 0x00FFFFFF);
    }

    /**
     * Draws a path and, if asked, the arrowhead at its end. {@code f0}/{@code f1} say which part
     * of the whole line it is, so a gradient over a shortened line still runs end to end.
     */
    private void strokePath(Matrix4f matrix, EdgePaths.Path path, Stroke s, float f0, float f1, boolean arrow) {
        if (path == null) return;
        int a = s.c0() == s.c1() ? s.c0() : lerpColor(s.c0(), s.c1(), f0);
        int b = s.c0() == s.c1() ? s.c1() : lerpColor(s.c0(), s.c1(), f1);
        drawPath(matrix, path.xs(), path.ys(), a, b, s.thickness(), s.dash(), s.gap());
        if (arrow) {
            float[] xs = path.xs(), ys = path.ys();
            int last = xs.length - 1;
            // Aim along the last couple of pixels: after trimming, the final sample can sit a
            // fraction of a pixel from the end, and a direction taken from that wobbles.
            int k = last - 1;
            while (k > 0 && EdgePaths.dist(xs[k], ys[k], xs[last], ys[last]) < 2f) k--;
            drawArrowHead(matrix, xs[last], ys[last], xs[k], ys[k], s.lineThickness(), s.pad(), b);
        }
    }

    static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int ca = (a >>> shift) & 0xFF, cb = (b >>> shift) & 0xFF;
            out |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return out;
    }

    /**
     * Screen box of a stage's caption, as drawLabel places it, or null when no caption is drawn.
     * Cached per frame: each stage is asked once per line that touches it.
     */
    private float[] labelBox(StageGraphModel.Node node) {
        if (frameFont == null || !labelsShown()) return null;
        float[] cached = frameLabelBoxes.get(node);
        if (cached != null) return cached.length == 0 ? null : cached;
        String text = labelText(node);
        float[] box;
        if (text == null) {
            box = new float[0];
        } else {
            float scale = camera.zoom() * labelScale();
            int tw = frameFont.width(text);
            float cx = camera.screenX(node.pos().x());
            float top = camera.screenY(node.pos().y()) + nodeRadius(style(node)) + 2;
            box = new float[]{cx - (tw / 2f + 3f) * scale, top - 2f * scale,
                    cx + (tw / 2f + 3f) * scale, top + 10f * scale};
        }
        frameLabelBoxes.put(node, box);
        return box.length == 0 ? null : box;
    }

    private EdgePaths.Path buildPath(float fx, float fy, float tx, float ty, GraphConfig.EdgeRouting routing) {
        return switch (routing) {
            case ORTHOGONAL -> EdgePaths.orthogonal(fx, fy, tx, ty);
            case ORTHOGONAL_ROUNDED -> EdgePaths.orthogonalRounded(fx, fy, tx, ty,
                    CORNER_RADIUS_CELLS * camera.cellSize() * camera.zoom());
            case METRO -> EdgePaths.metro(fx, fy, tx, ty);
            case CURVED -> EdgePaths.curved(fx, fy, tx, ty);
            default -> EdgePaths.straight(fx, fy, tx, ty);
        };
    }

    /**
     * Draws every segment of a multi-point path, solid or dashed, its colour running from
     * {@code c0} to {@code c1} along it.
     *
     * <p>Works in line <em>height</em> rather than radius, so a single-pixel hairline is
     * expressible. Going through a radius forced a minimum height of two pixels, and since
     * everything else on the canvas keeps shrinking with the zoom, that floor is what made the
     * lines look heavier the further out you went — they were the only thing that stopped
     * getting smaller.
     *
     * <p>Thickness stays a float all the way to the vertex buffer. Rounding it to whole pixels is
     * what forced a two-pixel floor before: an integer-sized rotated rectangle either snaps up to
     * two pixels or, at one, misses pixel centres along a diagonal and breaks into specks. A quad
     * with sub-pixel corners and a filtered texture just gets fainter as it thins, the way FTB
     * Quests' dependency lines do.
     */
    private void drawPath(Matrix4f matrix, float[] xs, float[] ys, int c0, int c1, float thickness,
                          float dashLen, float gapLen) {
        float h = Math.max(MIN_LINE_H, thickness);
        float total = c0 == c1 ? 0f : EdgePaths.length(new EdgePaths.Path(xs, ys));
        if (dashLen > 0f) {
            drawDashedPolyline(matrix, xs, ys, c0, c1, total, h, dashLen, gapLen);
            return;
        }
        // At a sharp bend the two segments are lengthened into each other, which fills the notch
        // with line, edge and all. A round dot there used to do it, but the dot's hard edge stood
        // out from the line's soft one, so every bend of a thick line showed a blob. A sampled
        // curve or a rounded elbow turns by a few degrees per step and needs nothing.
        int n = xs.length - 1;
        float walked = 0f;
        for (int i = 0; i < n; i++) {
            float x1 = xs[i], y1 = ys[i];
            float dx = xs[i + 1] - x1, dy = ys[i + 1] - y1;
            float len = (float) Math.hypot(dx, dy);
            int color = total > 0f ? lerpColor(c0, c1, (walked + len / 2f) / total) : c0;
            if (len >= 0.5f) {
                float from = i > 0 ? -joinOverlap(xs, ys, i, h) : 0f;
                float to = i < n - 1 ? len + joinOverlap(xs, ys, i + 1, h) : len;
                segmentQuad(matrix, x1, y1, dx / len, dy / len, from, to, h, color);
            }
            walked += len;
        }
    }

    /** Turns gentler than this at a path point are left as they are. */
    private static final double JOIN_MIN_TURN = Math.toRadians(25);

    /**
     * How far the segments on either side of point {@code k} reach past it: enough to close the
     * outer corner of the bend, at most half the line's height.
     */
    private static float joinOverlap(float[] xs, float[] ys, int k, float h) {
        float ax = xs[k] - xs[k - 1], ay = ys[k] - ys[k - 1];
        float bx = xs[k + 1] - xs[k], by = ys[k + 1] - ys[k];
        double la = Math.hypot(ax, ay), lb = Math.hypot(bx, by);
        if (la < 1e-3 || lb < 1e-3) return 0f;
        double cos = Math.max(-1, Math.min(1, (ax * bx + ay * by) / (la * lb)));
        double turn = Math.acos(cos);
        if (turn < JOIN_MIN_TURN) return 0f;
        return (float) Math.min(h / 2f, h / 2f * Math.tan(Math.min(turn, Math.toRadians(89)) / 2));
    }

    /**
     * Walks the whole path with a dash phase that carries across segments, so a CURVED edge's
     * many small sub-segments read as one continuous dashed line rather than restarting the
     * pattern at every sample point.
     */
    private void drawDashedPolyline(Matrix4f matrix, float[] xs, float[] ys, int c0, int c1, float total,
                                    float h, float dash, float gap) {
        float cycle = dash + gap;
        float carried = 0f;

        for (int i = 0; i < xs.length - 1; i++) {
            float x1 = xs[i], y1 = ys[i];
            float dx = xs[i + 1] - x1, dy = ys[i + 1] - y1;
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.5f) continue;
            float cos = dx / len, sin = dy / len;
            int color = total > 0f ? lerpColor(c0, c1, (carried + len / 2f) / total) : c0;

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
                if (to > from) segmentQuad(matrix, x1, y1, cos, sin, from, to, h, color);
            }
            carried += len;
        }
    }

    /**
     * One stretch of line, from {@code s} to {@code e} along the unit direction (cos, sin)
     * starting at (ox, oy), {@code h} pixels thick. The rotation is worked out here rather than
     * with a pose push per dash, which is what lets every dash of every edge share one draw call.
     *
     * <p>Everything stays a float right through to the vertex buffer: {@code fill} and
     * {@code blit} take integers, which rounds the thickness before the rotation and makes a
     * 1.4 pixel diagonal impossible. The line texture's soft border rows make the edge fade
     * instead of stair-stepping, and it is filtered linearly for the same reason.
     */
    private static void segmentQuad(Matrix4f matrix, float ox, float oy, float cos, float sin,
                                    float s, float e, float h, int color) {
        if (e <= s || h <= 0f) return;
        float hh = h / 2f;
        float sx = ox + s * cos, sy = oy + s * sin;
        float ex = ox + e * cos, ey = oy + e * sin;
        // Screen offset of "half the thickness across the line"; the texture's bottom row is +hh.
        float nx = -hh * sin, ny = hh * cos;
        EDGE_BATCH.quad(NodeTextures.line(), matrix,
                sx + nx, sy + ny,
                ex + nx, ey + ny,
                ex - nx, ey - ny,
                sx - nx, sy - ny,
                color);
    }

    /** Hover lift of the stage {@code key}: 1 unless it is the hovered one. */
    private float liftScale(String key, String hoverKey) {
        if (hoverKey == null || !hoverKey.equals(key)) return 1f;
        return 1f + HOVER_LIFT * Ease.outCubic(lastHoverT);
    }

    /**
     * Draws the arrowhead at (tx,ty), pointing from (fromX,fromY) toward it.
     *
     * @param pad grows the head by this many pixels on every side; the shadow pass uses it to
     *            draw an outline around the coloured head rather than a larger copy of it
     */
    private static void drawArrowHead(Matrix4f matrix, float tx, float ty, float fromX, float fromY,
                                      float thickness, float pad, int color) {
        float dx = tx - fromX, dy = ty - fromY;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1.0e-3f) return;
        float cos = dx / len, sin = dy / len;
        // Tied to the line it terminates. The old floor of four pixels left an eight-pixel head on
        // a one-pixel line at low zoom, next to nodes barely ten pixels across.
        int ah = Math.max(3, Math.round(2.2f * thickness));
        // The texture's tip is on its right edge, so the head runs from 2ah behind the end to it.
        float half = ah + pad;
        tx += pad * cos;
        ty += pad * sin;
        float bx = tx - 2 * half * cos, by = ty - 2 * half * sin;
        float nx = -half * sin, ny = half * cos;
        EDGE_BATCH.quad(NodeTextures.arrow(), matrix,
                bx + nx, by + ny,
                tx + nx, ty + ny,
                tx - nx, ty - ny,
                bx - nx, by - ny,
                color);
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
            GroupFolding.Card card = cards.get(e.getKey());
            if (card != null) {
                int[] b = cardBox(node, card);
                if (mx >= b[0] - HIT_PADDING && mx <= b[2] + HIT_PADDING && my >= b[1] - HIT_PADDING
                        && my <= b[3] + HIT_PADDING) return e.getKey();
                continue;
            }
            int cx = camera.screenX(node.pos().x());
            int cy = camera.screenY(node.pos().y());
            int r = nodeRadius(style(node)) + HIT_PADDING;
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
        // CURVED routing bows out from the straight line, so the box cannot simply hug the
        // endpoints or long curves would vanish while still visible.
        float bow = EdgePaths.maxBow(x2 - x1, y2 - y1) + cullMargin();

        return Math.max(x1, x2) + bow < camera.viewX() || Math.min(x1, x2) - bow > camera.viewX() + camera.viewW()
                || Math.max(y1, y2) + bow < camera.viewY() || Math.min(y1, y2) - bow > camera.viewY() + camera.viewH();
    }


}
