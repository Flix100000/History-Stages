package net.bananemdnsa.historystages.client.editor.graph.panel;

import net.bananemdnsa.historystages.client.editor.graph.GraphCanvas;
import net.bananemdnsa.historystages.client.editor.graph.GraphRenderer;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.node.NodeShapes;
import net.bananemdnsa.historystages.client.editor.graph.style.CanvasSettings;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.client.editor.graph.style.LookConfig;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.widget.Scrollbar;
import net.bananemdnsa.historystages.client.editor.widget.MarqueeText;
import net.bananemdnsa.historystages.api.editor.widget.SearchBar;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Searchable stage tree down the left side of the stage graph screen, collapsible to a rail.
 *
 * <p>Folders exist here and nowhere else in this feature: they organise this tree and nothing
 * more. They are never drawn on {@link GraphCanvas}, never tint a node, and picking a stage does
 * not move or hide anything — a click only calls {@link GraphCanvas#focusOn(String)}. The layout
 * is ordered by dependency depth, and a pack whose folders cut across that ordering cannot have
 * both; this was a deliberate trade made when the sidebar was designed.
 *
 * <p>Row geometry is computed once per rebuild into {@link #positioned}; both {@link #render} and
 * {@link #mouseClicked} read that same list, so a click can never land on a different row than
 * the one drawn under the cursor — the convention {@code StageOverviewScreen} uses for its own
 * list ({@code ListLayout} / {@code rowTop}).
 *
 * <p>The collapse animation is the one piece of state the owning screen has to cooperate with:
 * the rendered width changes every frame while it runs, and the canvas viewport has to follow it.
 * See {@link #advanceWidth()}.
 */
public final class GraphSidebar {

    private static final int STAGE_ROW_HEIGHT = 16;
    private static final int FOLDER_ROW_HEIGHT = 16;
    private static final int SECTION_HEADER_HEIGHT = 14;
    private static final int GROUP_HEADER_HEIGHT = 12;
    /** Room the state symbol takes in front of a stage name. */
    private static final int SYMBOL_W = 9;
    private static final int PADDING = 6;
    private static final int SEARCH_GAP = 6;
    private static final int ROW_LEFT_PAD = 6;
    /** Horizontal step per tree level. */
    private static final int INDENT_W = 8;

    /** Width left standing when collapsed — just enough for the chevron on the handle. */
    private static final int COLLAPSED_W = 12;
    private static final int HANDLE_W = 8;
    private static final int HANDLE_H = 24;
    /** Fixed column on the right holding the per-stage style dot, so it never wanders. */
    private static final int DOT_COLUMN_W = 7;

    private static final int EDGE_COLOR = 0x33FFFFFF;
    private static final int ROW_TEXT_COLOR_HOVER = 0xFFFFFFFF;
    private static final int SEPARATOR_COLOR = 0x22FFFFFF;
    private static final int GUIDE_COLOR = 0x1AFFFFFF;
    private static final int HANDLE_BG = 0xFF222226;
    private static final int HANDLE_BG_HOVER = 0xFF2E2E33;
    private static final int HANDLE_GLYPH_COLOR = 0xFF999999;
    private static final int ROW_FILL_COLOR = 0x2A2A2E;
    private static final int DROP_FILL = 0x1AFFCC00;
    private static final int DROP_EDGE = 0xFFFFCC00;
    private static final int DROP_INSET = 6;
    private static final int DASH = 4;
    private static final int DASH_GAP = 3;

    private final GraphCanvas canvas;
    private final SearchBar searchBar =
            new SearchBar(Component.translatable("editor.historystages.search").getString())
                    .setEscapeReleasesFocus(true);
    private final MarqueeText marquee = new MarqueeText();
    private final Scrollbar scrollbar = new Scrollbar();

    /** Told about a stage picked in the list, so the screen can open the detail panel on it. */
    private Consumer<String> onSelect;

    /** The docked "Unplaced" section. Editor only, null in the player view. */
    private final GraphUnplacedTray tray;
    /** Told when a row of the tray is pressed; the canvas takes the drag over from there. */
    private TrayPressHandler onTrayPress;
    /** The tray stage currently being dragged onto the map, hidden from the tray meanwhile. */
    private StageGraphModel.Node draggingFromTray;
    /** Text of the removal drop zone while a dragged node hovers the sidebar; null otherwise. */
    private String dropHint;
    /** True when a drag opened the collapsed sidebar, so it folds back once the drag ends. */
    private boolean openedForDrag;

    /** A press on an unplaced stage in the tray. */
    public interface TrayPressHandler {
        void onPress(StageGraphModel.Node node, double mx, double my);
    }

    private StageGraphModel model;
    /** Width the sidebar occupies when fully open; {@link #width} is the animated value. */
    private int fullWidth;
    private int x, y, width, height;
    private float scroll;
    private float maxScroll;

    private boolean open;
    private final Anim openAnim;
    private ViewLook look;
    private boolean rightSide;
    /** Whether the stage row being drawn is a tinted one in STRIPED style; set by the row loop. */
    private boolean stripedRow;
    private final Map<String, net.minecraft.world.item.ItemStack> iconCache = new HashMap<>();

    /** One stage, flattened out of the tree once its folder is known. */
    private record StageRow(String graphKey, String stageId, String label, boolean individual,
                            NodeState state, Integer col, Integer row, String icon, boolean anonymous) {}

    /**
     * A folder and everything below it. Children are sorted case-insensitively by name so the
     * tree reads the same regardless of how the files happened to land on disk.
     */
    private static final class FolderNode {
        private final String path;
        private final String name;
        private final Map<String, FolderNode> children = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final List<StageRow> stages = new ArrayList<>();
        /** Stages below this folder including every nested one — see {@link #computeTotals}. */
        private int total;

        private FolderNode(String path, String name) {
            this.path = path;
            this.name = name;
        }
    }

    /** One of the two trees, with the header row shown above it. */
    private record Section(boolean individual, String title, FolderNode root) {}

    private enum Kind { SECTION, FOLDER, STAGE, GROUP }

    /**
     * A single drawable/clickable row with its content-space top offset already resolved.
     * Rebuilt whenever the model or the search text changes ({@link #rebuildPositions}); render
     * and hit testing both walk this exact list so they can never disagree about where a row is.
     */
    private record PositionedRow(Kind kind, String text, String key, StageRow stage,
                                 int depth, int count, int top, int height) {}

    private List<Section> sections = List.of();
    private List<PositionedRow> positioned = List.of();
    private final Map<String, Anim> hoverAnim = new HashMap<>();

    /**
     * Keys of the sections and folders currently expanded. An instance field rather than a
     * static one: it survives a re-init of {@code StageGraphScreen} (a Re-arrange or freeze
     * confirmation swaps the screen and comes back to the same sidebar) but resets when the
     * screen is opened afresh, which is the point at which a stale tree state would confuse.
     */
    private final Set<String> expanded = new HashSet<>();
    /** Guards the one-time seeding of {@link #expanded} in {@link #rebuildTree}. */
    private boolean treeInitialised;
    /** True while the search box has text: the tree is force-expanded and {@link #expanded} rests. */
    private boolean searching;
    /** Running total while {@link #layoutFolder} walks the tree. */
    private int layoutCursor;

    public GraphSidebar(GraphCanvas canvas, boolean editor) {
        this.canvas = canvas;
        this.tray = editor ? new GraphUnplacedTray() : null;
        this.open = GraphConfig.GRAPH.sidebarOpen.get();
        this.openAnim = new Anim(open ? 1.0f : 0.0f);
        searchBar.onChange(t -> rebuildPositions());
        // The bar starts focused everywhere else; here it would swallow the graph's shortcut keys
        // from the moment the screen opens. Click it or press Ctrl+F to type.
        searchBar.setFocused(false);
    }

    /** Colours, order and parts of the sidebar; re-sorts the tree when the order changed. */
    public void setLook(ViewLook look) {
        ViewLook old = this.look;
        this.look = look;
        if (old == null || old.sidebarSort() != look.sidebarSort() || old.groupByState() != look.groupByState()) {
            rebuildTree();
        }
        rebuildPositions();
    }

    private CanvasSettings settings;
    private GraphStyleSource styles = GraphStyleSource.SAVED;

    /** A preview's unsaved values; null for either goes back to what is saved. */
    public void setPreview(CanvasSettings settings, GraphStyleSource styles) {
        this.settings = settings;
        this.styles = styles == null ? GraphStyleSource.SAVED : styles;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    private boolean animations() {
        return settings != null ? settings.animations() : GraphConfig.GRAPH.animations.get();
    }

    private ViewLook look() {
        if (look == null) look = LookConfig.get().view();
        return look;
    }

    private boolean rightSide() {
        return rightSide;
    }

    /**
     * Which edge the sidebar hangs on, as the screen placed it. Not read from the look: the
     * editor view keeps its sidebar on the left whatever the player view is set to.
     */
    public void setRightSide(boolean right) {
        this.rightSide = right;
    }

    private int bgColor() {
        int a = Math.round(255 * look().sidebarOpacity() / 100f);
        return (a << 24) | look().boxColor();
    }

    private int textColor() {
        return 0xFF000000 | look().textColor();
    }

    private int dimColor() {
        return 0xFF000000 | look().dimColor();
    }

    private int accent() {
        return look().accent();
    }

    /** Rebuilds the tree from scratch. Cheap enough to call on every model refresh. */
    public void setModel(StageGraphModel model) {
        this.model = model;
        rebuildTree();
        revealFocused();
        rebuildPositions();
    }

    /** Sets the position and the <em>open</em> width; the drawn width follows the animation. */
    public void setBounds(int x, int y, int fullWidth, int height) {
        this.x = x;
        this.y = y;
        this.fullWidth = fullWidth;
        this.height = height;
        this.width = renderWidth();
        rebuildPositions(); // list height changed, so max scroll must be re-clamped
    }

    /** Moves the sidebar sideways without a relayout; a right-hand sidebar follows its width. */
    public void setX(int x) {
        this.x = x;
    }

    /**
     * Advances the collapse animation by one frame and returns the width the sidebar will draw
     * itself at. The owning screen calls this before positioning the canvas, so the viewport
     * tracks the sidebar edge instead of jumping when the animation ends.
     *
     * <p>Safe to drive {@code GraphCanvas.setBounds} with: that method only moves the viewport
     * and leaves pan and zoom alone, so the map stays put on screen and simply reveals more
     * area on the left.
     */
    public int advanceWidth() {
        if (animations()) {
            openAnim.ramp(open, Timing.REVEAL_MS, Timing.REVEAL_MS);
        } else {
            openAnim.set(open ? 1.0f : 0.0f);
        }
        this.width = renderWidth();
        return this.width;
    }

    public int currentWidth() {
        return renderWidth();
    }

    private int renderWidth() {
        if (fullWidth <= COLLAPSED_W) return fullWidth;
        float t = Ease.outCubic(openAnim.value());
        return Math.round(COLLAPSED_W + (fullWidth - COLLAPSED_W) * t);
    }

    public void setTrayPressHandler(TrayPressHandler handler) {
        this.onTrayPress = handler;
    }

    /** Set by the screen every frame; null when nothing is being dragged out of the tray. */
    public void setDraggingFromTray(StageGraphModel.Node node) {
        this.draggingFromTray = node;
    }

    /**
     * Called by the screen every frame. {@code hint} is the drop-zone text while nodes from the
     * map are being dragged, null otherwise; {@code cursorOver} says whether they hover the sidebar.
     * A collapsed sidebar opens under such a drag and folds back afterwards — an author should not
     * have to open it first to have somewhere to drop.
     */
    public void setDropHint(String hint, boolean cursorOver) {
        if (hint != null && cursorOver && !open) {
            open = true;
            openedForDrag = true;
        } else if (hint == null && openedForDrag) {
            open = false;
            openedForDrag = false;
        }
        this.dropHint = hint != null && cursorOver ? hint : null;
    }

    /** True when the point is over the sidebar, collapsed rail included. */
    public boolean containsPoint(double mx, double my) {
        return within(mx, my);
    }

    /** Told about a stage picked in the list; see {@link #selectStage}. */
    public void setSelectHandler(Consumer<String> handler) {
        this.onSelect = handler;
    }

    /** True once the body is wide enough for the search bar and the list to be worth drawing. */
    private boolean bodyVisible() {
        return width > COLLAPSED_W + PADDING * 2;
    }

    public boolean isSearchFocused() {
        return bodyVisible() && searchBar.isFocused();
    }

    // --- Tree ---------------------------------------------------------------------------------

    private void rebuildTree() {
        if (model == null) {
            sections = List.of();
            return;
        }
        FolderNode global = new FolderNode("", "");
        FolderNode individual = new FolderNode("", "");

        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            StageGraphModel.Node node = e.getValue();
            FolderNode root = node.individual() ? individual : global;
            String folder = StageManager.getStageFolder(node.stageId(), node.individual());
            Integer col = node.pos() == null ? null : node.pos().x();
            Integer row = node.pos() == null ? null : node.pos().y();
            resolve(root, folder).stages.add(new StageRow(e.getKey(), node.stageId(), node.label(),
                    node.individual(), node.state(), col, row, node.icon(), node.anonymous()));
        }

        sortStages(global, look());
        sortStages(individual, look());
        computeTotals(global);
        computeTotals(individual);

        List<Section> out = new ArrayList<>();
        if (global.total > 0) {
            out.add(new Section(false, tr("editor.historystages.folder.root_global"), global));
        }
        if (individual.total > 0) {
            out.add(new Section(true, tr("editor.historystages.folder.root_individual"), individual));
        }
        sections = out;

        // Both trees start open; their folders start closed. Only on the very first build —
        // rebuildTree also runs whenever an unlock lands while the graph is open, and re-adding
        // the section keys there would tear a hand-collapsed section back open under the player.
        if (!treeInitialised) {
            treeInitialised = true;
            for (Section section : out) {
                expanded.add(sectionKey(section));
            }
        }
    }

    /** Walks (creating as it goes) to the folder {@code path} names, relative to {@code root}. */
    private static FolderNode resolve(FolderNode root, String path) {
        if (path == null || path.isEmpty()) return root;
        FolderNode current = root;
        StringBuilder built = new StringBuilder();
        for (String segment : path.split("/")) {
            if (segment.isEmpty()) continue;
            if (built.length() > 0) built.append('/');
            built.append(segment);
            String full = built.toString();
            current = current.children.computeIfAbsent(segment, s -> new FolderNode(full, s));
        }
        return current;
    }

    /** Sorted within each folder; folders themselves stay alphabetical. */
    private static void sortStages(FolderNode folder, ViewLook look) {
        List<SidebarOrder.Entry> entries = new ArrayList<>();
        Map<String, StageRow> byKey = new HashMap<>();
        for (StageRow r : folder.stages) {
            entries.add(new SidebarOrder.Entry(r.graphKey(), displayLabel(r), r.state(), r.col(), r.row()));
            byKey.put(r.graphKey(), r);
        }
        folder.stages.clear();
        for (SidebarOrder.Entry e : SidebarOrder.order(entries, look.sidebarSort(), look.groupByState())) {
            folder.stages.add(byKey.get(e.key()));
        }
        for (FolderNode child : folder.children.values()) sortStages(child, look);
    }

    /**
     * Counts stages below each folder, nested ones included. A folder holding nothing but
     * subfolders would otherwise show a zero and read as empty.
     */
    private static int computeTotals(FolderNode folder) {
        int sum = folder.stages.size();
        for (FolderNode child : folder.children.values()) sum += computeTotals(child);
        folder.total = sum;
        return sum;
    }

    /** Opens the path down to whatever the canvas is focused on, so the tree opens on it. */
    private void revealFocused() {
        String focused = canvas.focusedKey();
        if (focused == null || model == null) return;
        StageGraphModel.Node node = model.nodes().get(focused);
        if (node == null) return;
        expandAncestors(node.individual(), StageManager.getStageFolder(node.stageId(), node.individual()));
    }

    private void expandAncestors(boolean individual, String path) {
        if (path == null || path.isEmpty()) return;
        StringBuilder built = new StringBuilder();
        for (String segment : path.split("/")) {
            if (segment.isEmpty()) continue;
            if (built.length() > 0) built.append('/');
            built.append(segment);
            expanded.add(folderKey(individual, built.toString()));
        }
    }

    private static String sectionKey(Section section) {
        return section.individual() ? "section:individual" : "section:global";
    }

    private static String folderKey(boolean individual, String path) {
        return (individual ? "i:" : "g:") + path;
    }

    // --- Layout -------------------------------------------------------------------------------

    /** Applies the search filter and lays out the surviving rows top-to-bottom. */
    private void rebuildPositions() {
        String query = searchBar.getText().trim().toLowerCase(Locale.ROOT);
        searching = !query.isEmpty();

        List<PositionedRow> out = new ArrayList<>();
        layoutCursor = 0;
        for (Section section : sections) {
            if (searching && !containsMatch(section.root(), query)) continue;
            String key = sectionKey(section);
            out.add(new PositionedRow(Kind.SECTION, section.title(), key, null, 0,
                    section.root().total, layoutCursor, SECTION_HEADER_HEIGHT));
            layoutCursor += SECTION_HEADER_HEIGHT;
            if (searching || expanded.contains(key)) {
                layoutFolder(out, section.individual(), section.root(), query, 0);
            }
        }
        positioned = out;
        if (tray != null) tray.setRows(model == null ? List.of() : model.unplaced(), query);
        maxScroll = Math.max(0, layoutCursor - listAreaHeight());
        scroll = Math.max(0, Math.min(scroll, maxScroll));
    }

    private void layoutFolder(List<PositionedRow> out, boolean individual, FolderNode folder,
                              String query, int depth) {
        for (FolderNode child : folder.children.values()) {
            if (searching && !containsMatch(child, query)) continue;
            String key = folderKey(individual, child.path);
            out.add(new PositionedRow(Kind.FOLDER, child.name, key, null, depth, child.total,
                    layoutCursor, FOLDER_ROW_HEIGHT));
            layoutCursor += FOLDER_ROW_HEIGHT;
            if (searching || expanded.contains(key)) {
                layoutFolder(out, individual, child, query, depth + 1);
            }
        }
        NodeState group = null;
        for (StageRow row : folder.stages) {
            if (searching && !rowMatches(row, query)) continue;
            if (look().groupByState() && row.state() != group) {
                group = row.state();
                out.add(new PositionedRow(Kind.GROUP, tr(groupKey(group)), "group:" + row.graphKey(), null,
                        depth, 0, layoutCursor, GROUP_HEADER_HEIGHT));
                layoutCursor += GROUP_HEADER_HEIGHT;
            }
            out.add(new PositionedRow(Kind.STAGE, null, row.graphKey(), row, depth, 0,
                    layoutCursor, STAGE_ROW_HEIGHT));
            layoutCursor += STAGE_ROW_HEIGHT;
        }
    }

    private static boolean containsMatch(FolderNode folder, String query) {
        for (StageRow row : folder.stages) {
            if (rowMatches(row, query)) return true;
        }
        for (FolderNode child : folder.children.values()) {
            if (containsMatch(child, query)) return true;
        }
        return false;
    }

    private static boolean rowMatches(StageRow row, String query) {
        // Searching for its id must not reveal which "???" a stage is.
        return !row.anonymous() && row.stageId().toLowerCase(Locale.ROOT).contains(query)
                || row.label().toLowerCase(Locale.ROOT).contains(query);
    }

    private int listTop() {
        return y + PADDING + (look().sidebarSearch() ? SearchBar.HEIGHT + SEARCH_GAP : 0);
    }

    private int listBottom() {
        return y + height - PADDING - trayHeight();
    }

    private int trayHeight() {
        return tray == null ? 0 : tray.preferredHeight(height);
    }

    private int listAreaHeight() {
        return Math.max(0, listBottom() - listTop());
    }

    /** Right edge available to row text, kept clear of the style dot and the scrollbar. */
    private int textRight() {
        return x + width - DOT_COLUMN_W - Scrollbar.WIDTH - 2;
    }

    // --- Rendering ----------------------------------------------------------------------------

    public void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (width <= 0 || height <= 0) return;

        g.fill(x, y, x + width, y + height, bgColor());
        int edgeX = rightSide() ? x : x + width - 1;
        g.fill(edgeX, y, edgeX + 1, y + height, EDGE_COLOR);

        boolean animate = animations();
        if (bodyVisible()) {
            renderBody(g, font, mouseX, mouseY, animate);
            if (tray != null) {
                int trayH = trayHeight();
                tray.setBounds(x, y + height - trayH, width - 1, trayH);
                tray.render(g, font, mouseX, mouseY, draggingFromTray);
            }
        }
        renderHandle(g, font, mouseX, mouseY);
        if (dropHint != null) renderDropZone(g, font);
    }

    /** Dashed gold frame over the whole sidebar: let go here and the dragged stages leave the map. */
    private void renderDropZone(GuiGraphics g, Font font) {
        int x1 = x + DROP_INSET, y1 = y + DROP_INSET;
        int x2 = x + width - DROP_INSET, y2 = y + height - DROP_INSET;
        if (x2 - x1 < 4 || y2 - y1 < 4) return;

        g.pose().pushPose();
        g.pose().translate(0, 0, 200); // above the tray's item icons
        g.fill(x1, y1, x2, y2, DROP_FILL);
        // Bounded by the side length up front, never by a running sum — see the grid loop in
        // GraphRenderer for why that matters.
        int step = DASH + DASH_GAP;
        for (int i = 0, n = (x2 - x1) / step + 1; i < n; i++) {
            int a = x1 + i * step, b = Math.min(a + DASH, x2);
            g.fill(a, y1, b, y1 + 1, DROP_EDGE);
            g.fill(a, y2 - 1, b, y2, DROP_EDGE);
        }
        for (int i = 0, n = (y2 - y1) / step + 1; i < n; i++) {
            int a = y1 + i * step, b = Math.min(a + DASH, y2);
            g.fill(x1, a, x1 + 1, b, DROP_EDGE);
            g.fill(x2 - 1, a, x2, b, DROP_EDGE);
        }

        List<FormattedCharSequence> lines =
                font.split(Component.literal(dropHint), Math.max(10, x2 - x1 - 12));
        int textY = (y1 + y2) / 2 - lines.size() * font.lineHeight / 2;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, (x1 + x2 - font.width(line)) / 2, textY, DROP_EDGE, false);
            textY += font.lineHeight;
        }
        g.pose().popPose();
    }

    private void renderBody(GuiGraphics g, Font font, int mouseX, int mouseY, boolean animate) {
        if (look().sidebarSearch()) {
            searchBar.setPosition(x + PADDING, y + PADDING, width - PADDING * 2);
            searchBar.render(g, font, mouseX, mouseY);
        }

        int top = listTop();
        int bottom = listBottom();
        if (bottom <= top) return;

        if (positioned.isEmpty()) {
            String text = tr("editor.historystages.graph.sidebar.empty");
            g.drawString(font, MarqueeText.truncate(font, text, width - PADDING * 2),
                    x + PADDING, top + 6, dimColor(), false);
            return;
        }

        g.enableScissor(x, top, x + width, bottom);
        String focused = canvas.focusedKey();
        int scrollPx = Math.round(scroll);

        Pinned pinned = pinnedHeader();
        // The rows under the pinned header are covered by it, so they must not light up either.
        int hoverTop = pinned == null ? top : pinned.bottom();

        // Counted per run of stage rows, not from the row's pixel offset: folders, sections and
        // group headers have other heights and would knock the stripes out of step.
        int stageRun = 0;
        for (PositionedRow row : positioned) {
            int screenTop = top - scrollPx + row.top();
            int screenBottom = screenTop + row.height();
            stageRun = row.kind() == Kind.STAGE ? stageRun + 1 : 0;
            stripedRow = stageRun % 2 == 0;

            if (screenBottom < top || screenTop > bottom) continue;

            boolean hovered = mouseX >= x && mouseX < x + width
                    && mouseY >= Math.max(screenTop, hoverTop) && mouseY < Math.min(screenBottom, bottom);
            drawRow(g, font, row, screenTop, hovered, focused, animate, top, bottom);
        }

        if (pinned != null) {
            // Above the item icons of the rows below, which renderItem draws at a raised z.
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x, pinned.top(), x + width, pinned.bottom(), 0xFF000000 | look().boxColor());
            drawSection(g, font, pinned.row(), pinned.top());
            g.pose().popPose();
        }
        g.disableScissor();

        scrollbar.render(g, x + width - Scrollbar.WIDTH - 1, top, bottom,
                scroll, maxScroll, mouseX, mouseY);
    }

    /** The section header held at the top of the list, and where it currently sits. */
    private record Pinned(PositionedRow row, int top) {
        int bottom() {
            return top + SECTION_HEADER_HEIGHT;
        }
    }

    /**
     * The last header that has scrolled past the top. The next section pushes it up rather than
     * sliding underneath it. Null while the list is empty.
     */
    private Pinned pinnedHeader() {
        int top = listTop();
        int scrollPx = Math.round(scroll);
        PositionedRow sticky = null;
        for (PositionedRow row : positioned) {
            if (row.kind() != Kind.SECTION) continue;
            int screenTop = top - scrollPx + row.top();
            if (screenTop > top) {
                return sticky == null ? null : new Pinned(sticky, Math.min(top, screenTop - SECTION_HEADER_HEIGHT));
            }
            sticky = row;
        }
        return sticky == null ? null : new Pinned(sticky, top);
    }

    private void drawRow(GuiGraphics g, Font font, PositionedRow row, int top, boolean hovered,
                         String focused, boolean animate, int clipTop, int clipBottom) {
        switch (row.kind()) {
            case SECTION -> drawSection(g, font, row, top);
            case FOLDER -> drawFolder(g, font, row, top, hovered, animate);
            case STAGE -> drawStage(g, font, row, top, hovered,
                    row.key().equals(focused), animate, clipTop, clipBottom);
            case GROUP -> {
                int left = x + ROW_LEFT_PAD + row.depth() * INDENT_W + 2;
                g.drawString(font, MarqueeText.truncate(font, row.text(), textRight() - left),
                        left, top + 2, Fade.rgba(look().dimColor(), 0.85f), false);
            }
        }
    }

    private void drawSection(GuiGraphics g, Font font, PositionedRow row, int top) {
        int textY = top + 3;
        drawCount(g, font, row.count(), textY);
        int available = textRight() - font.width(String.valueOf(row.count())) - 6 - (x + ROW_LEFT_PAD);
        g.drawString(font, MarqueeText.truncate(font, row.text(), available),
                x + ROW_LEFT_PAD, textY, dimColor(), false);
        g.fill(x + ROW_LEFT_PAD, top + SECTION_HEADER_HEIGHT - 1,
                textRight(), top + SECTION_HEADER_HEIGHT, SEPARATOR_COLOR);
    }

    private void drawFolder(GuiGraphics g, Font font, PositionedRow row, int top,
                            boolean hovered, boolean animate) {
        float hover = hoverProgress(row.key(), hovered, animate);
        if (hover > 0.01f) {
            g.fill(x, top, x + width, top + FOLDER_ROW_HEIGHT, Fade.rgba(ROW_FILL_COLOR, 0.4f * hover));
        }
        drawGuides(g, row.depth(), top, FOLDER_ROW_HEIGHT);

        int left = x + ROW_LEFT_PAD + row.depth() * INDENT_W;
        String chevron = isExpanded(row.key()) ? "▼ " : "▶ ";
        int textY = top + 4;
        g.drawString(font, chevron, left, textY, dimColor(), false);

        drawCount(g, font, row.count(), textY);
        int nameLeft = left + font.width(chevron);
        int available = textRight() - font.width(String.valueOf(row.count())) - 6 - nameLeft;
        g.drawString(font, MarqueeText.truncate(font, row.text(), available), nameLeft, textY,
                Fade.mix(textColor(), ROW_TEXT_COLOR_HOVER, hover), false);
    }

    private void drawStage(GuiGraphics g, Font font, PositionedRow row, int top, boolean hovered,
                           boolean selected, boolean animate, int clipTop, int clipBottom) {
        int bottom = top + STAGE_ROW_HEIGHT;
        float hover = hoverProgress(row.key(), hovered, animate);

        ViewLook l = look();
        int rowLeft = x;
        int rowRight = x + width;
        if (l.rowStyle() == Look.RowStyle.CARDS) {
            // Each stage its own small card, inset so the cards read as separate.
            rowLeft += 3;
            rowRight -= Scrollbar.WIDTH + 3;
            g.fill(rowLeft, top + 1, rowRight, bottom - 1, 0x14FFFFFF);
        } else if (l.rowStyle() == Look.RowStyle.STRIPED && stripedRow) {
            g.fill(x, top, x + width, bottom, 0x0CFFFFFF);
        }
        // Selection is a state, hover is a gesture: the selected row keeps its mark for as long
        // as it is selected, while hover only tints. Drawn alike, the picked stage got lost.
        if (selected) {
            if (l.selection() == Look.Selection.FILL) {
                g.fill(rowLeft, top, rowRight, bottom, Fade.rgba(accent(), 0.28f));
            } else {
                g.fill(rowLeft, top, rowRight, bottom, Fade.rgba(ROW_FILL_COLOR, 0.85f));
                int barX = rightSide() ? rowRight - 2 : rowLeft;
                g.fill(barX, top, barX + 2, bottom, 0xFF000000 | accent());
            }
        } else if (hover > 0.01f) {
            g.fill(rowLeft, top, rowRight, bottom, Fade.rgba(ROW_FILL_COLOR, 0.45f * hover));
        }
        drawGuides(g, row.depth(), top, STAGE_ROW_HEIGHT);

        StageRow stage = row.stage();
        String label = displayLabel(stage);
        int left = x + ROW_LEFT_PAD + row.depth() * INDENT_W + 2;
        left = drawSymbol(g, stage, left, top);
        int color = selected
                ? (l.selection() == Look.Selection.FILL ? ROW_TEXT_COLOR_HOVER : 0xFF000000 | accent())
                : Fade.mix(textColor(), ROW_TEXT_COLOR_HOVER, hover);
        marquee.draw(g, font, row.key(), label, left, top + 4, Math.max(0, textRight() - left),
                Math.max(top, clipTop), Math.min(bottom, clipBottom), color, hovered, animate);

        // Which stages deviate from the graph settings at all. Without this the only way to find
        // out in an eighty-stage pack is to open graph_stages.json.
        GraphStageData.Entry entry = GraphStageData.get().tree(stage.individual()).get(stage.stageId());
        if (entry != null && entry.hasStyles()) {
            int dotX = x + width - Scrollbar.WIDTH - DOT_COLUMN_W + 1;
            g.fill(dotX, top + 6, dotX + 3, top + 9, 0xFF000000 | accent());
        }
    }

    /** The state diamond or the stage's icon in front of its name; returns where the name starts. */
    private int drawSymbol(GuiGraphics g, StageRow stage, int left, int top) {
        switch (look().sidebarSymbol()) {
            case DIAMOND -> {
                int c = 0xFF000000 | styles.style(stage.stageId(), stage.individual(), stage.state()).border();
                NodeShapes.diamond(g, left + 3, top + 8, 3, c, c, 1);
                return left + SYMBOL_W;
            }
            case STAGE_ICON -> {
                net.minecraft.world.item.ItemStack icon = icon(stage.icon());
                if (!icon.isEmpty()) {
                    g.pose().pushPose();
                    g.pose().translate(left, top + 3, 0);
                    g.pose().scale(0.625f, 0.625f, 1f);
                    g.renderItem(icon, 0, 0);
                    g.pose().popPose();
                }
                return left + 12;
            }
            default -> {
                return left;
            }
        }
    }

    private net.minecraft.world.item.ItemStack icon(String id) {
        if (id == null || id.isEmpty()) return net.minecraft.world.item.ItemStack.EMPTY;
        return iconCache.computeIfAbsent(id, key -> {
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(key);
            if (rl == null) return net.minecraft.world.item.ItemStack.EMPTY;
            return new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rl));
        });
    }

    private static String groupKey(NodeState state) {
        return "editor.historystages.graph.sidebar_group." + state.name().toLowerCase(Locale.ROOT);
    }

    /** One faint vertical line per level above this row, so deep nesting stays readable. */
    private void drawGuides(GuiGraphics g, int depth, int top, int rowHeight) {
        for (int level = 1; level <= depth; level++) {
            int gx = x + ROW_LEFT_PAD + level * INDENT_W - 3;
            g.fill(gx, top, gx + 1, top + rowHeight, GUIDE_COLOR);
        }
    }

    private void drawCount(GuiGraphics g, Font font, int count, int textY) {
        String text = String.valueOf(count);
        g.drawString(font, text, textRight() - font.width(text), textY, dimColor(), false);
    }

    private float hoverProgress(String key, boolean hovered, boolean animate) {
        if (!animate) return hovered ? 1.0f : 0.0f;
        Anim anim = hoverAnim.computeIfAbsent(key, k -> new Anim());
        return Ease.outCubic(anim.ramp(hovered, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
    }

    /**
     * The grab handle, at the same place on the right edge whether open or collapsed.
     *
     * <p>It sits <em>outside</em> the sidebar, protruding onto the canvas, rather than inside it:
     * within the sidebar it would carve a dead strip out of every row it crossed, and hovering a
     * row near the edge would light the handle instead.
     */
    private void renderHandle(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int hx = handleX();
        int hy = y + (height - HANDLE_H) / 2;
        boolean hovered = overHandle(mouseX, mouseY);

        g.fill(hx, hy, hx + HANDLE_W, hy + HANDLE_H, hovered ? HANDLE_BG_HOVER : HANDLE_BG);
        String glyph = open != rightSide() ? "◀" : "▶";
        g.drawString(font, glyph, hx + (HANDLE_W - font.width(glyph)) / 2,
                hy + (HANDLE_H - font.lineHeight) / 2, HANDLE_GLYPH_COLOR, false);
    }

    private int handleX() {
        return rightSide() ? x - HANDLE_W : x + width;
    }

    public boolean overHandle(double mx, double my) {
        int hx = handleX();
        int hy = y + (height - HANDLE_H) / 2;
        return mx >= hx && mx < hx + HANDLE_W && my >= hy && my < hy + HANDLE_H;
    }

    private boolean isExpanded(String key) {
        return searching || expanded.contains(key);
    }

    private static String displayLabel(StageRow row) {
        return row.label() == null || row.label().isEmpty() ? row.stageId() : row.label();
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    // --- Input --------------------------------------------------------------------------------

    public boolean mouseClicked(double mx, double my, int button) {
        // Any click lets go of the search box; one on the box itself takes it back below.
        searchBar.setFocused(false);
        if (button != 0) return false;

        // Checked before the bounds test: the handle deliberately sticks out past the sidebar's
        // right edge, so it is not inside within().
        if (overHandle(mx, my)) {
            toggleOpen();
            return true;
        }
        if (!within(mx, my)) return false;

        // Ahead of the rows: the bar overlaps the right end of every one of them.
        if (bodyVisible() && scrollbar.mouseClicked(mx, my)) {
            scroll = scrollbar.scrollFor(my);
            return true;
        }

        if (!bodyVisible()) {
            // Anywhere on the collapsed rail brings it back, so a player who has not spotted the
            // handle still gets out of the state they clicked themselves into.
            toggleOpen();
            return true;
        }
        if (look().sidebarSearch() && searchBar.mouseClicked(mx, my)) return true;

        if (tray != null && tray.contains(mx, my)) {
            if (tray.scrollbarClicked(mx, my) || tray.clickHeader(mx, my)) {
                rebuildPositions(); // the tray's height changed, and with it the list's
                return true;
            }
            StageGraphModel.Node node = tray.rowAt(mx, my);
            if (node != null && onTrayPress != null) onTrayPress.onPress(node, mx, my);
            return true;
        }

        int top = listTop();
        int bottom = listBottom();
        if (my < top || my >= bottom) return true;

        Pinned pinned = pinnedHeader();
        if (pinned != null && my < pinned.bottom()) {
            toggleExpanded(pinned.row().key());
            return true;
        }

        double rel = my - top + scroll;
        for (PositionedRow row : positioned) {
            if (rel < row.top() || rel >= row.top() + row.height()) continue;
            switch (row.kind()) {
                case SECTION, FOLDER -> toggleExpanded(row.key());
                case STAGE -> selectStage(row.key());
                case GROUP -> { }
            }
            return true;
        }
        return true;
    }

    /**
     * Centres the map on a stage and hands it to whoever owns the selection.
     *
     * <p>Focusing alone is not enough: {@code StageGraphScreen} drops the focus ring on any frame
     * where the detail panel is closed, so a click in this list used to centre the map and then
     * lose its own highlight one frame later.
     */
    private void selectStage(String graphKey) {
        canvas.focusOn(graphKey);
        if (onSelect != null) onSelect.accept(graphKey);
    }

    private void toggleOpen() {
        open = !open;
        searchBar.setFocused(false);
    }

    /** Ctrl+F: opens a collapsed sidebar and puts the cursor in the search box. */
    public void focusSearch() {
        if (!look().sidebarSearch()) return;
        open = true;
        openedForDrag = false;
        searchBar.setFocused(true);
    }

    /**
     * Toggling while a search is running would edit a set nothing is reading — the tree is
     * force-expanded until the box is cleared — and would land the player on a surprise state
     * afterwards, so it is ignored.
     */
    private void toggleExpanded(String key) {
        if (searching) return;
        if (!expanded.remove(key)) expanded.add(key);
        rebuildPositions();
    }

    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!within(mx, my) || !bodyVisible()) return false;
        if (tray != null && tray.mouseScrolled(mx, my, delta)) return true;
        scroll = (float) Math.max(0, Math.min(maxScroll, scroll - delta * STAGE_ROW_HEIGHT));
        return true;
    }

    /** Continues a scrollbar drag. The owning screen has to forward its drags here. */
    public boolean mouseDragged(double my) {
        if (tray != null && tray.scrollbarDragged(my)) return true;
        if (!scrollbar.isDragging()) return false;
        scroll = scrollbar.scrollFor(my);
        return true;
    }

    public void mouseReleased() {
        scrollbar.mouseReleased();
        if (tray != null) tray.mouseReleased();
    }

    public boolean charTyped(char c) {
        return bodyVisible() && look().sidebarSearch() && searchBar.charTyped(c);
    }

    public boolean keyPressed(int keyCode) {
        return bodyVisible() && look().sidebarSearch() && searchBar.keyPressed(keyCode);
    }

    private boolean within(double mx, double my) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }
}
