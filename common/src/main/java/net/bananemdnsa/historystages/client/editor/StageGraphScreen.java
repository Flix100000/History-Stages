package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.editor.graph.GraphProgress;
import net.bananemdnsa.historystages.client.editor.graph.LookConfig;
import net.bananemdnsa.historystages.client.editor.graph.LookPainter;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.look.BaseLook;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.cache.ClientIndividualStageCache;
import net.bananemdnsa.historystages.client.cache.ClientStageCache;
import net.bananemdnsa.historystages.client.editor.dialog.StageInfoTextScreen;
import net.bananemdnsa.historystages.network.serverbound.SaveStageShowcasePacket;
import net.bananemdnsa.historystages.client.editor.dialog.StylePresetPickerScreen;
import net.bananemdnsa.historystages.client.editor.graph.CanvasBackgrounds;
import net.bananemdnsa.historystages.client.editor.graph.EdgeToggleState;
import net.bananemdnsa.historystages.client.editor.graph.GraphCanvas;
import net.bananemdnsa.historystages.client.editor.graph.GraphDetailScreen;
import net.bananemdnsa.historystages.client.editor.graph.GraphKeys;
import net.bananemdnsa.historystages.client.editor.graph.GraphLayoutHistory;
import net.bananemdnsa.historystages.client.editor.graph.GraphLayoutHistory.Step;
import net.bananemdnsa.historystages.client.editor.graph.GraphLayoutHistory.TreeState;
import net.bananemdnsa.historystages.client.editor.graph.GraphLegend;
import net.bananemdnsa.historystages.client.editor.graph.GraphShortcutPanel;
import net.bananemdnsa.historystages.client.editor.graph.GraphSidebar;
import net.bananemdnsa.historystages.client.editor.graph.GraphViewFilter;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphConfig;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.StageStyleClipboard;
import net.bananemdnsa.historystages.client.editor.toast.EditorToast;
import net.bananemdnsa.historystages.client.editor.toast.EditorToastHandler;
import net.bananemdnsa.historystages.client.editor.widget.ConfirmDialog;
import net.bananemdnsa.historystages.client.editor.widget.ContextMenu;
import net.bananemdnsa.historystages.client.editor.widget.EditorTooltip;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphBranch;
import net.bananemdnsa.historystages.data.graph.GraphLayoutData;
import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.client.ClientPacketHandler;
import net.bananemdnsa.historystages.network.serverbound.RearrangeGraphPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveGraphPositionsPacket;
import net.bananemdnsa.historystages.network.serverbound.AssignStylePresetPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGraphStylePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Host screen for the stage graph: composes {@link GraphSidebar} and {@link GraphCanvas} into
 * one view, opened either from the in-game editor or from the pause screen. Clicking a node
 * opens {@link GraphDetailScreen} over it.
 *
 * <p>One class with a {@link Mode} flag rather than two screen classes — two views onto the
 * same map whose rendering drifts apart is the worst outcome available here. The two modes
 * differ only in which {@link GraphViewFilter} builds the model, whether the editor's
 * navigation button is shown, and whether the view fits itself to the visible nodes on open;
 * everything else (layout, rendering, input routing) is shared.
 */
public class StageGraphScreen extends Screen {

    public enum Mode { PLAYER, EDITOR }

    private static final int TOP_BAR_H = 24;
    /** The strip the buttons move to when the look puts them at the bottom. */
    private static final int BOTTOM_BAR_H = 24;
    private static final int PROGRESS_BAR_W = 60;
    private static final int NODE_TOOLTIP_W = 170;

    /**
     * Side column widths. Both are capped against the window so the canvas keeps the majority of
     * the screen: the fixed 200/260 they started at ate well over half a 1280-wide window once
     * both were open, which is the wrong split for a view whose whole point is the map.
     */
    private static final int SIDEBAR_W = 165;
    /** The sidebar may not take more than this share of the window. */
    private static final float MAX_COLUMN_SHARE = 0.22f;

    /** Movement below this, in pixels, still counts as a click rather than a drag. */
    private static final int CLICK_SLOP = 4;

    private double pressX;
    private double pressY;
    private boolean pressedOnCanvas;

    /** Combined unlock-cache version last folded into {@link #model}; see refreshOnUnlockChange. */
    private int lastUnlockVersion = Integer.MIN_VALUE;
    /** The graph_stages.json snapshot the current background was resolved from. */
    private GraphStageData.Snapshot backgroundSource;

    private static final int BACK_BUTTON_X = 6;
    private static final int BACK_BUTTON_Y = 2;
    private static final int BACK_BUTTON_W = 60;
    private static final int BACK_BUTTON_H = 18;

    private static final int REARRANGE_BUTTON_X = BACK_BUTTON_X + BACK_BUTTON_W + 6;
    private static final int REARRANGE_BUTTON_W = 90;

    private static final int LOOK_BUTTON_X = REARRANGE_BUTTON_X + REARRANGE_BUTTON_W + 6;
    private static final int LOOK_BUTTON_W = 70;

    /** Undo, redo and "?" sit right in the top bar, away from Re-arrange on the left. */
    private static final int ICON_BUTTON_W = 18;
    private static final int ICON_BUTTON_GAP = 4;
    private static final int TOP_BAR_RIGHT_MARGIN = 6;

    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int BACKGROUND_COLOR = 0xFF101010;

    private final Screen parent;
    private final Mode mode;

    private GraphCanvas canvas;
    /** Null in the player view whenever {@code [general] showSidebar} is off — this screen owns that decision. */
    private GraphSidebar sidebar;
    /** Null whenever {@code [general] showLegend} is off — this screen owns that decision too. */
    private GraphLegend legend;
    private StageGraphModel model;
    /** The configured title. Read on every init, since it can be changed from the look menu. */
    private Component mapTitle;

    /** Fresh instance per open, exactly as {@code StageOverviewScreen} does it. Editor mode only. */
    private ContextMenu contextMenu;
    private final net.bananemdnsa.historystages.client.editor.widget.popup.GraphEdgesPopup edgesPopup =
            new net.bananemdnsa.historystages.client.editor.widget.popup.GraphEdgesPopup();

    /** The stage whose detail window is open over this screen, or null. */
    private String detailKey;

    private final GraphLayoutHistory history = GraphLayoutHistory.CLIENT;
    private final EditorTooltip tooltip = new EditorTooltip();
    /** Perf readout for pack makers and us; F9 toggles it, never persisted. */
    private final net.bananemdnsa.historystages.client.editor.graph.GraphFrameTimer frameTimer =
            new net.bananemdnsa.historystages.client.editor.graph.GraphFrameTimer();
    private boolean showFrameTime;
    /** "Choose creature" overlay; built on first use, aimed at {@link #creatureTargets}. */
    private net.bananemdnsa.historystages.client.editor.widget.list.SearchableEntityList creaturePicker;
    private Set<String> creatureTargets = Set.of();
    private final GraphShortcutPanel shortcutPanel = new GraphShortcutPanel();
    private boolean shortcutsOpen;
    /** Editor mode only; null in the player view. */
    private StyledButton undoButton;

    // --- Decoration mode ---
    private static final int DECOR_BUTTON_W = 50;
    /** Kept across rebuilds and detours through dialogs: the author is still decorating. */
    private boolean decorMode;
    private net.bananemdnsa.historystages.client.editor.graph.DecorEditor decorEditor;
    private net.bananemdnsa.historystages.client.editor.graph.DecorPropertiesPanel decorPanel;
    private net.bananemdnsa.historystages.api.editor.widget.PickerOverlay decorPicker;
    private StyledButton decorButton;
    private StyledButton redoButton;
    private StyledButton helpButton;
    private StyledButton zoomInButton;
    private StyledButton zoomOutButton;
    /** The look the widgets were built with; a different instance means graph.toml changed. */
    private LookResolver.Resolved appliedLook;
    private GraphProgress.Count progress = new GraphProgress.Count(0, 0);
    /** Where the progress was drawn last frame, {x, y, w, h}; null when it was not. */
    private int[] progressRect;
    /** Left edge of the right-hand button group in the title bar; the progress stops short of it. */
    private int rightButtonsLeft;
    /** Set while a look change rebuilds the screen: the player keeps their pan, zoom and open card. */
    private boolean keepView;

    /** How the history reads and restores a tree: the same packets a drag or Re-arrange sends. */
    private final GraphLayoutHistory.Applier applier = new GraphLayoutHistory.Applier() {
        @Override
        public TreeState current(boolean individual) {
            return capture(Set.of(individual)).get(individual);
        }

        @Override
        public void apply(boolean individual, TreeState state) {
            if (state.frozen()) {
                sendPositions(individual, state.positions());
                return;
            }
            // Back to before the first drag: the algorithm owns this tree again.
            ClientPacketHandler.sendToServer(new RearrangeGraphPacket(individual));
            GraphLayoutData.Snapshot cur = GraphLayoutData.get();
            GraphLayoutData.set(individual
                    ? new GraphLayoutData.Snapshot(cur.global(), Map.of(), cur.globalFrozen(), false)
                    : new GraphLayoutData.Snapshot(Map.of(), cur.individual(), false, cur.individualFrozen()));
            StageManager.recomputeGraphLayout();
        }
    };

    /** Editor view — from {@code StageOverviewScreen}. Unfiltered, with the authoring tools. */
    public StageGraphScreen(Screen parent) {
        this(parent, Mode.EDITOR);
    }

    /** Player view — from the pause screen. Filtered, read-only. */
    public static StageGraphScreen forPlayer(Screen parent) {
        return new StageGraphScreen(parent, Mode.PLAYER);
    }

    private StageGraphScreen(Screen parent, Mode mode) {
        super(resolveTitle());
        this.parent = parent;
        this.mode = mode;
        this.mapTitle = this.title;
    }

    /**
     * Literal text, unless a translation exists for it — mirrors {@code GraphDetailScreen.describe},
     * down to the {@code &} colour codes literal text may carry. That is what the rich text editor
     * behind this config key writes.
     */
    private static Component resolveTitle() {
        String raw = GraphConfig.GRAPH.title.get();
        return net.bananemdnsa.historystages.client.editor.graph.GraphText.packText(raw);
    }

    @Override
    public void tick() {
        super.tick();
        net.bananemdnsa.historystages.client.editor.graph.EntityIcons.tickVisible(
                net.bananemdnsa.historystages.GraphConfig.GRAPH.animations.get());
    }

    @Override
    protected void init() {
        // A resource pack may have changed the aura textures since the last visit.
        net.bananemdnsa.historystages.client.editor.graph.AuraTextures.clear();
        net.bananemdnsa.historystages.client.editor.graph.TextureSizes.clear();
        boolean editorView = mode == Mode.EDITOR;
        mapTitle = resolveTitle();
        model = buildModel();
        appliedLook = LookConfig.get();
        ViewLook look = appliedLook.view();
        progress = progressOf(model);

        int contentTop = TOP_BAR_H;
        int contentHeight = contentHeight();

        int columnCap = Math.max(90, Math.round(this.width * MAX_COLUMN_SHARE));
        // The editor always gets the sidebar: it holds the unplaced stages and is where stages are
        // dropped to take them off the map. showSidebar is a player-view setting.
        boolean showSidebar = editorView || GraphConfig.GRAPH.showSidebar.get();
        int sidebarFullW = showSidebar ? Math.min(editorView ? SIDEBAR_W : look.sidebarWidth(), columnCap) : 0;

        // A ConfirmDialog is a full screen swap, so confirming Re-arrange or a freeze re-enters
        // this method on the very same instance. Reusing the existing canvas/sidebar (updating
        // their bounds and model in place) rather than constructing fresh ones keeps the
        // author's pan/zoom and sidebar scroll exactly where they left them; only the very first
        // open constructs anything.
        if (canvas == null) {
            canvas = new GraphCanvas(model, sidebarFullW, contentTop,
                    Math.max(0, this.width - sidebarFullW), contentHeight, editorView);
            canvas.setDragHandler(this::handleDrop);
            canvas.setRemoveTarget(new GraphCanvas.RemoveTarget() {
                @Override
                public boolean contains(double mx, double my) {
                    return sidebar != null && sidebar.containsPoint(mx, my);
                }

                @Override
                public void onRemove(Set<String> graphKeys) {
                    removeFromGraph(graphKeys);
                }
            });
        } else {
            canvas.setModel(model);
        }
        canvas.setLook(look);
        if (editorView && decorEditor == null) {
            decorEditor = new net.bananemdnsa.historystages.client.editor.graph.DecorEditor(canvas, decorHost());
            decorPanel = new net.bananemdnsa.historystages.client.editor.graph.DecorPropertiesPanel(decorEditor);
        }
        canvas.setDecorMode(editorView && decorMode);
        // Back from the detail window: its ring only said which stage the window was about.
        if (detailKey != null && !keepView) {
            if (detailKey.equals(canvas.focusedKey())) canvas.highlight(null);
            detailKey = null;
        }
        refreshBackground();

        if (showSidebar) {
            if (sidebar == null) {
                sidebar = new GraphSidebar(canvas, editorView);
                sidebar.setTrayPressHandler(canvas::beginExternalDrag);
                // A list click centres the map and marks the stage — it deliberately does not
                // open the detail window. Paging down the list would otherwise throw a modal up
                // and down on every single click. The window is reached through a node.
                sidebar.setSelectHandler(canvas::highlight);
            }
            sidebar.setLook(look);
            sidebar.setRightSide(sidebarRight());
            sidebar.setBounds(sidebarRight() ? this.width - sidebarFullW : 0, contentTop, sidebarFullW, contentHeight);
            sidebar.setModel(model);
        } else {
            sidebar = null;
        }

        // The sidebar owns how wide it currently draws itself — it may be collapsed to its rail,
        // or mid-animation after a re-init — so the canvas is positioned from that, not from the
        // configured width.
        int sidebarW = sidebar == null ? 0 : sidebar.currentWidth();

        // Explains the map to whoever is looking at it, so it is gated only on showLegend — not
        // on editor vs. player mode, unlike the back/re-arrange buttons below. Bounded to the
        // canvas's own area, which is now everything right of the sidebar: the detail view is a
        // window rather than a docked strip, so nothing on the right needs keeping clear.
        if (GraphConfig.GRAPH.showLegend.get()) {
            if (legend == null) legend = new GraphLegend();
            legend.setLook(look);
        } else {
            legend = null;
        }
        placeRegions(sidebarW);

        // Both views get a way out that does not depend on knowing about ESC. The player view
        // goes back to whatever opened it (the pause screen), same as ESC would.
        int buttonY = buttonsAtBottom() ? this.height - BOTTOM_BAR_H + BACK_BUTTON_Y : BACK_BUTTON_Y;
        this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.back"),
                btn -> onClose(),
                BACK_BUTTON_X, buttonY, BACK_BUTTON_W, BACK_BUTTON_H)).setLook(buttonLook());
        if (editorView) {
            // The authoring controls stay editor-only.
            this.addRenderableWidget(StyledButton.of(
                    Component.translatable("editor.historystages.graph.rearrange"),
                    btn -> confirmRearrange(),
                    REARRANGE_BUTTON_X, BACK_BUTTON_Y, REARRANGE_BUTTON_W, BACK_BUTTON_H));
        } else if (GraphConfig.GRAPH.fitOnOpen.get() && !keepView) {
            // Without this a filtered map opens on empty space: positions are frozen, so
            // filtered-out stages leave real gaps rather than shrinking the layout.
            canvas.fitToContent();
        }

        int iconX = this.width - TOP_BAR_RIGHT_MARGIN - ICON_BUTTON_W;
        helpButton = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.graph.button.help"),
                btn -> shortcutsOpen = !shortcutsOpen,
                iconX, buttonY, ICON_BUTTON_W, BACK_BUTTON_H)).setLook(buttonLook());
        zoomInButton = null;
        zoomOutButton = null;
        if (!editorView && look.zoomButtons()) {
            iconX -= ICON_BUTTON_W + ICON_BUTTON_GAP;
            zoomInButton = this.addRenderableWidget(StyledButton.of(Component.literal("+"),
                    btn -> canvas.zoomBy(1), iconX, buttonY, ICON_BUTTON_W, BACK_BUTTON_H)).setLook(buttonLook());
            iconX -= ICON_BUTTON_W + ICON_BUTTON_GAP;
            zoomOutButton = this.addRenderableWidget(StyledButton.of(Component.literal("\u2212"),
                    btn -> canvas.zoomBy(-1), iconX, buttonY, ICON_BUTTON_W, BACK_BUTTON_H)).setLook(buttonLook());
        }
        rightButtonsLeft = iconX;
        if (editorView) {
            iconX -= ICON_BUTTON_W + ICON_BUTTON_GAP;
            redoButton = this.addRenderableWidget(StyledButton.of(
                    Component.translatable("editor.historystages.graph.button.redo"),
                    btn -> travel(false),
                    iconX, BACK_BUTTON_Y, ICON_BUTTON_W, BACK_BUTTON_H));
            iconX -= ICON_BUTTON_W + ICON_BUTTON_GAP;
            undoButton = this.addRenderableWidget(StyledButton.of(
                    Component.translatable("editor.historystages.graph.button.undo"),
                    btn -> travel(true),
                    iconX, BACK_BUTTON_Y, ICON_BUTTON_W, BACK_BUTTON_H));

            // Next to Re-arrange when the title leaves room for it, otherwise in front of the
            // undo group — at a large GUI scale the left group runs into the centred title.
            int titleLeft = this.width / 2 - this.font.width(mapTitle) / 2;
            // Look and Decor move as a pair, so neither ends up under the title alone.
            boolean leftFits = LOOK_BUTTON_X + LOOK_BUTTON_W + 6 + DECOR_BUTTON_W + 4 <= titleLeft;
            int lookX = leftFits
                    ? LOOK_BUTTON_X
                    : iconX - ICON_BUTTON_GAP - DECOR_BUTTON_W - ICON_BUTTON_GAP - LOOK_BUTTON_W;
            this.addRenderableWidget(StyledButton.of(
                    Component.translatable("editor.historystages.graph.look_menu").append(" \u25BE"),
                    btn -> openLookMenu(btn.getX(), BACK_BUTTON_Y + BACK_BUTTON_H + 2),
                    lookX, BACK_BUTTON_Y, LOOK_BUTTON_W, BACK_BUTTON_H));
            int decorX = leftFits
                    ? LOOK_BUTTON_X + LOOK_BUTTON_W + 6
                    : iconX - ICON_BUTTON_GAP - DECOR_BUTTON_W;
            decorButton = this.addRenderableWidget(StyledButton.of(
                    Component.translatable("editor.historystages.graph.decor.mode"),
                    btn -> toggleDecorMode(),
                    decorX, BACK_BUTTON_Y, DECOR_BUTTON_W, BACK_BUTTON_H));
        }
    }

    /** Screen buttons follow the look in the player view; the editor keeps its own controls. */
    private StyledButton.ButtonLook buttonLook() {
        if (mode == Mode.EDITOR) return null;
        ViewLook l = appliedLook.view();
        return new StyledButton.ButtonLook(l.buttonKind(), l.buttonColor(), l.accent(), l.textColor());
    }

    private boolean buttonsAtBottom() {
        return mode == Mode.PLAYER && appliedLook.view().buttonPlacement() == Look.ButtonPlacement.BOTTOM;
    }

    private boolean sidebarRight() {
        return mode == Mode.PLAYER && appliedLook.view().sidebarSide() == Look.Side.RIGHT;
    }

    private int contentHeight() {
        return Math.max(0, this.height - TOP_BAR_H - (buttonsAtBottom() ? BOTTOM_BAR_H : 0));
    }

    /**
     * Sidebar, canvas and legend for the sidebar's current width. A see-through sidebar lets the
     * canvas run on underneath it, or there would be nothing to see through to.
     */
    private void placeRegions(int sidebarW) {
        int contentHeight = contentHeight();
        if (decorActive()) {
            // The stage list folds away and the properties panel takes its place on the left.
            int panelW = net.bananemdnsa.historystages.client.editor.graph.DecorPropertiesPanel.WIDTH;
            canvas.setBounds(panelW, TOP_BAR_H, Math.max(0, this.width - panelW), contentHeight);
            decorPanel.setBounds(0, TOP_BAR_H, panelW, contentHeight);
            if (legend != null) legend.setBounds(panelW, TOP_BAR_H, Math.max(0, this.width - panelW), contentHeight);
            return;
        }
        boolean right = sidebarRight();
        boolean under = sidebar != null && mode == Mode.PLAYER && appliedLook.view().sidebarOpacity() < 100;
        if (sidebar != null && right) sidebar.setX(this.width - sidebarW);
        int freeX = right ? 0 : sidebarW;
        int freeW = Math.max(0, this.width - sidebarW);
        if (under) {
            canvas.setBounds(0, TOP_BAR_H, this.width, contentHeight);
        } else {
            canvas.setBounds(freeX, TOP_BAR_H, freeW, contentHeight);
        }
        if (legend != null) legend.setBounds(freeX, TOP_BAR_H, freeW, contentHeight);
    }

    private static GraphProgress.Count progressOf(StageGraphModel model) {
        List<NodeState> states = new ArrayList<>();
        for (StageGraphModel.Node node : model.nodes().values()) states.add(node.state());
        return GraphProgress.of(states);
    }

    private StageGraphModel buildModel() {
        boolean editorView = mode == Mode.EDITOR;
        GraphViewFilter filter = editorView ? GraphViewFilter.passThrough() : GraphViewFilter.fromConfig();
        return StageGraphModel.build(filter, editorView);
    }

    /**
     * Rebuilds the model when the player's unlocked stages change while the graph is open.
     *
     * <p>Both a node's colour and an edge's met/open state are baked into the model at build
     * time, and the model was only ever built in {@link #init}. Unlocking a stage with the graph
     * open therefore left the picture half-updated until it was reopened — the very moment the
     * view is most worth watching.
     */
    private void refreshOnUnlockChange() {
        int version = ClientStageCache.version() + ClientIndividualStageCache.version();
        if (version == lastUnlockVersion) return;
        lastUnlockVersion = version;

        model = buildModel();
        progress = progressOf(model);
        canvas.setModel(model);
        if (sidebar != null) sidebar.setModel(model);
        // Styles are resolved per lock state, so every cached one is now suspect.
        StageGraphConfig.invalidateCache();
        refreshBackground();
    }

    /**
     * The player's map takes the background of their latest unlock that sets one. The editor
     * always shows graph.toml's, so what an author sees while building does not depend on which
     * stages their own character happens to hold.
     */
    private void refreshBackground() {
        backgroundSource = GraphStageData.get();
        canvas.setBackground(mode == Mode.PLAYER ? CanvasBackgrounds.forPlayer() : null);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // No-op — render() draws its own opaque background; this avoids 1.21's menu blur shader.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Before anything is drawn: taking a still picture switches the framebuffer.
        net.bananemdnsa.historystages.client.editor.graph.EntitySnapshots.bakePending();
        g.fill(0, 0, this.width, this.height, BACKGROUND_COLOR);

        // Saved from a look editor, or synced from the server: rebuild with the new look.
        if (LookConfig.get() != appliedLook) {
            keepView = true;
            rebuildWidgets();
            keepView = false;
        }
        refreshOnUnlockChange();
        // An author saving a background while this map is open replaces the snapshot.
        if (GraphStageData.get() != backgroundSource) refreshBackground();

        // The sidebar can be collapsed to a rail, and animates between the two widths. Its edge
        // is where the canvas viewport starts, so both it and the legend are re-bounded every
        // frame; setBounds only moves the viewport and leaves pan and zoom untouched, so the map
        // holds still and simply reveals more area on the left.
        if (decorActive()) {
            decorEditor.tick();
            placeRegions(0);
        } else if (sidebar != null) {
            placeRegions(sidebar.advanceWidth());
        }

        canvas.avoidForMinimap(legend != null ? legend.lastBox() : null);
        frameTimer.begin();
        canvas.render(g, this.font, mouseX, mouseY, partialTick);
        frameTimer.end();
        if (decorActive()) {
            decorEditor.renderOverlay(g, this.font);
            decorPanel.render(g, this.font, mouseX, mouseY);
        } else if (sidebar != null) {
            sidebar.setDraggingFromTray(canvas.draggedUnplaced());
            if (mode == Mode.EDITOR) {
                String hint = null;
                if (canvas.isDraggingPlacedNode()) {
                    int count = canvas.draggedCount();
                    hint = count == 1
                            ? Component.translatable("editor.historystages.graph.drop.remove_one", canvas.draggedLabel()).getString()
                            : Component.translatable("editor.historystages.graph.drop.remove_many", count).getString();
                }
                sidebar.setDropHint(hint, hint != null && sidebar.containsPoint(mouseX, mouseY));
            }
            sidebar.render(g, this.font, mouseX, mouseY);
        }
        if (legend != null) {
            legend.render(g, this.font, mouseX, mouseY);
        }

        renderTitleBar(g, mouseX, mouseY);
        if (showFrameTime) renderFrameTime(g);
        if (creaturePickerOpen()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 600);
            creaturePicker.render(g, this.font, mouseX, mouseY);
            g.pose().popPose();
        }
        if (decorPickerOpen()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 600);
            decorPicker.render(g, this.font, mouseX, mouseY);
            g.pose().popPose();
        }

        if (undoButton != null) undoButton.active = decorActive() ? decorEditor.canUndo() : history.canUndo();
        if (redoButton != null) redoButton.active = decorActive() ? decorEditor.canRedo() : history.canRedo();
        if (decorButton != null) {
            Component label = Component.translatable("editor.historystages.graph.decor.mode");
            decorButton.setMessage(decorMode ? label.copy().withStyle(ChatFormatting.GOLD) : label);
        }
        Component help = Component.translatable("editor.historystages.graph.button.help");
        helpButton.setMessage(shortcutsOpen ? help.copy().withStyle(ChatFormatting.GOLD) : help);

        super.render(g, mouseX, mouseY, partialTick); // the top-bar buttons

        if (shortcutsOpen) {
            shortcutPanel.layout(this.font, this.width - TOP_BAR_RIGHT_MARGIN, TOP_BAR_H + 2, mode == Mode.EDITOR);
            // Item icons on the map are drawn around z 150, so anything lower lets them shine
            // through. Same layer as the legend, the other panel floating over the map.
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            shortcutPanel.render(g, this.font);
            g.pose().popPose();
        }

        // Rendered last, above everything above, with a z-translate — same convention as
        // StageOverviewScreen's context menu. Above the shortcut panel, which can sit under it.
        if (edgesPopup.isVisible()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 450);
            edgesPopup.render(g, this.font, mouseX, mouseY);
            g.pose().popPose();
        } else if (contextMenu != null && contextMenu.isVisible()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 450);
            contextMenu.render(g, this.font, mouseX, mouseY);
            g.pose().popPose();
        } else if (decorActive() || !renderNodeTooltip(g, mouseX, mouseY)) {
            renderButtonTooltip(g, mouseX, mouseY);
        }
    }

    /**
     * Title, progress, band and divider of the top bar, plus the bottom strip when the buttons
     * live there. The editor view keeps its title centred: its authoring buttons fill the left.
     */
    private void renderTitleBar(GuiGraphics g, int mouseX, int mouseY) {
        ViewLook l = appliedLook.view();
        int band = 0xFF000000 | l.barColor();
        int divider = switch (l.divider()) {
            case ACCENT -> 0xFF000000 | l.accent();
            case SUBTLE -> 0x30FFFFFF;
            default -> 0;
        };
        if (l.barBackground() == Look.BarBackground.BAND) g.fill(0, 0, this.width, TOP_BAR_H, band);
        if (divider != 0) g.fill(0, TOP_BAR_H - 1, this.width, TOP_BAR_H, divider);
        if (buttonsAtBottom()) {
            int by = this.height - BOTTOM_BAR_H;
            if (l.barBackground() == Look.BarBackground.BAND) g.fill(0, by, this.width, this.height, band);
            if (divider != 0) g.fill(0, by, this.width, by + 1, divider);
        }

        float scale = l.titleSize() == Look.TitleSize.LARGE ? 1.5f : 1f;
        int titleW = Math.round(this.font.width(mapTitle) * scale);
        boolean left = mode == Mode.PLAYER && l.titleAlign() == Look.Align.LEFT;
        int titleX;
        if (left) {
            titleX = buttonsAtBottom() ? 8 : BACK_BUTTON_X + BACK_BUTTON_W + 10;
        } else {
            titleX = this.width / 2 - titleW / 2;
        }
        int titleY = Math.round((TOP_BAR_H - 8 * scale) / 2f);
        g.pose().pushPose();
        g.pose().translate(titleX, titleY, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(this.font, mapTitle, 0, 0, 0xFF000000 | l.titleColor(), true);
        g.pose().popPose();

        progressRect = null;
        if (mode != Mode.PLAYER || l.progress() == Look.Progress.OFF || progress.total() == 0) return;
        int px = titleX + titleW + 10;
        int mid = TOP_BAR_H / 2;
        String count = Component.translatable("editor.historystages.graph.progress_short",
                progress.unlocked(), progress.total()).getString();
        int dim = 0xFF000000 | l.dimColor();
        // Left out rather than drawn under the buttons when a narrow window has no room for it.
        int limit = (buttonsAtBottom() ? this.width : rightButtonsLeft) - 6;
        String text = Component.translatable("editor.historystages.graph.progress",
                progress.unlocked(), progress.total()).getString();
        int need = l.progress() == Look.Progress.BAR
                ? PROGRESS_BAR_W + 5 + this.font.width(count) : this.font.width(text);
        if (px + need > limit) return;
        if (l.progress() == Look.Progress.BAR) {
            g.fill(px, mid - 2, px + PROGRESS_BAR_W, mid + 2, 0x40FFFFFF);
            int filled = Math.round(PROGRESS_BAR_W * progress.fraction());
            if (filled > 0) g.fill(px, mid - 2, px + filled, mid + 2, 0xFF000000 | l.accent());
            g.drawString(this.font, count, px + PROGRESS_BAR_W + 5, mid - 4, dim, false);
            progressRect = new int[]{px, mid - 6, PROGRESS_BAR_W + 5 + this.font.width(count), 12};
        } else {
            g.drawString(this.font, text, px, mid - 4, dim, false);
            progressRect = new int[]{px, mid - 6, this.font.width(text), 12};
        }
    }

    /**
     * Name, state and description beside the stage under the cursor, in the player view, when the
     * look asks for it. Drawn at once: someone pointing at a stage is reading the map, not passing by.
     */
    private boolean renderNodeTooltip(GuiGraphics g, int mouseX, int mouseY) {
        ViewLook l = appliedLook.view();
        if (mode != Mode.PLAYER || l.tooltipContent() == Look.TooltipContent.OFF || canvas == null) return false;
        if (mouseY < TOP_BAR_H || (sidebar != null && sidebar.containsPoint(mouseX, mouseY))) return false;
        if (legend != null && legend.containsPoint(mouseX, mouseY)) return false;
        String key = canvas.hoveredKey();
        StageGraphModel.Node node = key == null ? null : model.nodes().get(key);
        if (node == null) return false;

        List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
        String name = node.label() == null || node.label().isEmpty() ? node.stageId() : node.label();
        // Wrapped like the description, so a very long name cannot push the box off screen.
        lines.addAll(this.font.split(Component.literal(name), NODE_TOOLTIP_W));
        int nameLines = lines.size();
        // A teaser stage keeps its subtitle to itself, like its description.
        String subtitleRaw = node.anonymous() ? null : GraphStageData.get().subtitle(node.stageId(), node.individual());
        if (subtitleRaw != null) {
            Component sub = net.bananemdnsa.historystages.client.editor.graph.GraphText.packText(subtitleRaw).copy()
                    .withStyle(ChatFormatting.ITALIC);
            lines.add(this.font.split(sub, NODE_TOOLTIP_W).get(0));
        }
        if (l.tooltipContent() != Look.TooltipContent.NAME) {
            lines.add(Component.translatable("editor.historystages.graph.state." + node.state().name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (l.tooltipContent() != Look.TooltipContent.NAME) lines.addAll(prerequisiteLines(key));
        if (l.tooltipContent() == Look.TooltipContent.NAME_STATE_DESCRIPTION && !node.anonymous()) {
            String raw = GraphStageData.get().description(node.stageId(), node.individual());
            if (raw != null && !raw.isBlank()) {
                Component text = net.bananemdnsa.historystages.client.editor.graph.GraphText.packText(raw);
                List<net.minecraft.util.FormattedCharSequence> desc = this.font.split(text, NODE_TOOLTIP_W);
                lines.addAll(desc.subList(0, Math.min(3, desc.size())));
            }
        }
        int w = 0;
        for (var line : lines) w = Math.max(w, this.font.width(line));
        w += 8;
        int h = lines.size() * 10 + 6;
        // Under the stage and its caption, so neither it nor its lines are covered; above it
        // where there is no room below.
        int[] anchor = canvas.tooltipAnchor(key);
        int x, y;
        if (anchor != null) {
            x = Math.max(4, Math.min(anchor[0] - w / 2, this.width - w - 4));
            y = anchor[2] + h <= this.height - 4 ? anchor[2] : anchor[1] - h;
            y = Math.max(4, Math.min(y, this.height - h - 4));
        } else {
            x = Math.max(4, Math.min(mouseX + 12, this.width - w - 4));
            y = Math.max(4, Math.min(mouseY + 12, this.height - h - 4));
        }

        g.pose().pushPose();
        g.pose().translate(0, 0, 450);
        BaseLook base = appliedLook.base();
        var hoveredStyle = canvas.styleFor(key);
        int frame = hoveredStyle == null ? -1 : hoveredStyle.extras().tooltipBorder();
        int textColor;
        if (l.tooltipBox() == Look.TooltipBox.VANILLA) {
            net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil.renderTooltipBackground(g, x, y, w, h, 0);
            if (frame >= 0) {
                // Over vanilla's purple gradient frame, on the same one-pixel ring.
                int c = 0xFF000000 | frame;
                g.fill(x - 3, y - 2, x + w + 3, y - 1, c);
                g.fill(x - 3, y + h + 1, x + w + 3, y + h + 2, c);
                g.fill(x - 3, y - 2, x - 2, y + h + 2, c);
                g.fill(x + w + 2, y - 2, x + w + 3, y + h + 2, c);
            }
            textColor = 0xFFFFFFFF;
        } else {
            // A stage frame colour needs a line to show on, even where the house box has none.
            Look.BorderKind kind = frame >= 0 ? Look.BorderKind.LINE : base.borderKind();
            LookPainter.box(g, x, y, w, h, 0xF0000000 | base.box(), kind, frame >= 0 ? frame : base.border(), 1,
                    base.corners(), Look.ShadowKind.NONE);
            textColor = 0xFF000000 | base.text();
        }
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(this.font, lines.get(i), x + 4, y + 4 + i * 10, i < nameLines ? 0xFF000000 | l.accent() : textColor, false);
        }
        g.pose().popPose();
        return true;
    }

    /** Most prerequisites a stage's tooltip lists before it sums up the rest. */
    private static final int TOOLTIP_PREREQS = 4;

    /**
     * What the stage needs, one line each: ✔ held, ✘ still open. The alternatives of an OR
     * group share a line, held as soon as one of them is.
     */
    private List<net.minecraft.util.FormattedCharSequence> prerequisiteLines(String key) {
        List<String> and = new ArrayList<>();
        List<Boolean> andMet = new ArrayList<>();
        List<String> or = new ArrayList<>();
        boolean orMet = false;
        for (StageGraphModel.Edge edge : model.edges()) {
            if (!edge.toKey().equals(key)) continue;
            StageGraphModel.Node from = model.nodes().get(edge.fromKey());
            if (from == null) continue;
            String name = from.label() == null || from.label().isEmpty() ? from.stageId() : from.label();
            if (edge.orGroup()) {
                or.add(name);
                orMet |= edge.satisfied();
            } else {
                and.add(name);
                andMet.add(edge.satisfied());
            }
        }
        List<String> texts = new ArrayList<>();
        List<Boolean> met = new ArrayList<>();
        for (int i = 0; i < and.size(); i++) {
            texts.add(and.get(i));
            met.add(andMet.get(i));
        }
        if (!or.isEmpty()) {
            texts.add(String.join(" " + Component.translatable("editor.historystages.graph.tooltip.or").getString() + " ", or));
            met.add(orMet);
        }
        List<net.minecraft.util.FormattedCharSequence> out = new ArrayList<>();
        for (int i = 0; i < Math.min(texts.size(), TOOLTIP_PREREQS); i++) {
            boolean ok = met.get(i);
            Component line = Component.literal(ok ? "\u2714 " : "\u2718 ").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
                    .append(Component.literal(texts.get(i)).withStyle(ok ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
            List<net.minecraft.util.FormattedCharSequence> split = this.font.split(line, NODE_TOOLTIP_W);
            out.add(split.get(0));
        }
        if (texts.size() > TOOLTIP_PREREQS) {
            out.add(Component.translatable("editor.historystages.graph.tooltip.more", texts.size() - TOOLTIP_PREREQS)
                    .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        }
        return out;
    }

    /**
     * The editor's own tooltip, not Minecraft's. Hover is worked out from the bounds directly,
     * because a greyed-out button does not report hover — and "nothing to undo" is exactly when
     * the tooltip is worth reading.
     */
    private void renderButtonTooltip(GuiGraphics g, int mouseX, int mouseY) {
        String key = null;
        String text = null;
        if (over(undoButton, mouseX, mouseY)) {
            key = "undo";
            text = describe(history.peekUndo(), "undo") + "\n§8" + keyLabel("undo");
        } else if (over(redoButton, mouseX, mouseY)) {
            key = "redo";
            text = describe(history.peekRedo(), "redo") + "\n§8" + keyLabel("redo");
        } else if (over(zoomInButton, mouseX, mouseY)) {
            key = "zoom_in";
            text = Component.translatable("editor.historystages.graph.zoom_in").getString();
        } else if (over(zoomOutButton, mouseX, mouseY)) {
            key = "zoom_out";
            text = Component.translatable("editor.historystages.graph.zoom_out").getString();
        } else if (progressRect != null && mouseX >= progressRect[0] && mouseX < progressRect[0] + progressRect[2]
                && mouseY >= progressRect[1] && mouseY < progressRect[1] + progressRect[3]) {
            key = "progress";
            text = Component.translatable("editor.historystages.graph.progress",
                    progress.unlocked(), progress.total()).getString();
        } else if (over(helpButton, mouseX, mouseY)) {
            key = "help";
            text = Component.translatable("editor.historystages.graph.keys.title").getString()
                    + "\n§8" + keyLabel("help");
        } else if (mode == Mode.EDITOR && canvas != null) {
            String node = canvas.nodeAt(mouseX, mouseY);
            if (node != null && canvas.isEmptyStage(node)) {
                key = "empty:" + node;
                text = "§7\u2205 " + Component.translatable("editor.historystages.graph.empty_stage").getString();
                // Under the stage rather than beside the cursor, so it does not cover the stage.
                int[] anchor = canvas.tooltipAnchor(node);
                if (anchor != null) {
                    tooltip.render(g, this.font, key, text, anchor[0] - 30, anchor[2] + 6, this.width, this.height);
                    return;
                }
            }
        }
        tooltip.render(g, this.font, key, text, mouseX, mouseY, this.width, this.height);
    }

    private static boolean over(StyledButton button, int mx, int my) {
        return button != null && button.visible
                && mx >= button.getX() && mx < button.getX() + button.getWidth()
                && my >= button.getY() && my < button.getY() + button.getHeight();
    }

    private static String keyLabel(String shortcut) {
        return Component.translatable("editor.historystages.graph.keys." + shortcut + ".key").getString();
    }

    /** "Undo: moved 3 stages", or "Nothing to undo". */
    private static String describe(Step step, String direction) {
        String prefix = "editor.historystages.graph.history." + direction;
        if (step == null) return Component.translatable(prefix + ".none").getString();
        Component what = step.kind() == GraphLayoutHistory.Kind.REARRANGE
                ? Component.translatable("editor.historystages.graph.history.rearrange")
                : step.count() == 1
                ? Component.translatable("editor.historystages.graph.history."
                        + step.kind().name().toLowerCase(Locale.ROOT) + ".one")
                : Component.translatable("editor.historystages.graph.history."
                        + step.kind().name().toLowerCase(Locale.ROOT) + ".many", step.count());
        return Component.translatable(prefix, what).getString();
    }

    // --- Input --------------------------------------------------------------------------------
    //
    // Routing order is context menu, sidebar, legend, canvas: the context menu is rendered last
    // (on top of everything) and must claim a click anywhere before anything under it reacts —
    // same convention StageOverviewScreen uses. The sidebar sits in front of the canvas, so it
    // gets its turn first. The legend floats over the canvas area, so it is checked right before
    // the canvas — a header toggle or a click on its open body must never fall through to a node
    // underneath. The detail view is a separate screen and takes no part in this routing.

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (creaturePickerOpen()) return creaturePicker.mouseClicked(mouseX, mouseY);
        if (decorPickerOpen()) return decorPicker.mouseClicked(mouseX, mouseY);
        if (edgesPopup.isVisible()) return edgesPopup.mouseClicked(mouseX, mouseY, button);
        if (contextMenu != null && contextMenu.isVisible()) {
            contextMenu.mouseClicked(mouseX, mouseY, button);
            return true;
        }
        if (decorActive()) {
            if (shortcutsOpen && shortcutPanel.contains(mouseX, mouseY)) return true;
            if (decorPanel.mouseClicked(mouseX, mouseY, button)) return true;
            if (legend != null && legend.mouseClicked(mouseX, mouseY, button)) return true;
            if (decorEditor.mouseClicked(mouseX, mouseY, button)) return true;
            // Stages stay put in this mode: the canvas only pans.
            if (canvas.mouseClicked(mouseX, mouseY, button)) return true;
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (shortcutsOpen && shortcutPanel.contains(mouseX, mouseY)) return true;
        if (sidebar != null && sidebar.mouseClicked(mouseX, mouseY, button)) return true;
        if (legend != null && legend.mouseClicked(mouseX, mouseY, button)) return true;
        if (mode == Mode.EDITOR && button == 1) {
            if (tryOpenContextMenu(mouseX, mouseY)) return true;
            if (onEmptyCanvas(mouseX, mouseY)) {
                playClick();
                openLookMenu((int) mouseX, (int) mouseY);
                return true;
            }
        }
        if (handleCanvasClick(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Right-click on a node: builds and shows {@link #contextMenu}. Editor mode only. */
    private boolean tryOpenContextMenu(double mouseX, double mouseY) {
        String hit = canvas.nodeAt(mouseX, mouseY);
        if (hit == null) return false;
        StageGraphModel.Node node = model.nodes().get(hit);
        if (node == null) return false;

        // On a selected node the menu speaks for the whole selection, as a drag does.
        Set<String> selected = canvas.selection();
        Set<String> targets = selected.contains(hit) ? Set.copyOf(selected) : Set.of(hit);

        ContextMenu texts = new ContextMenu();
        texts.addEntry(Component.translatable("editor.historystages.graph.context.edit_info").getString(),
                () -> this.minecraft.setScreen(new StageInfoTextScreen(this, node.stageId(), node.individual())));
        texts.addEntry(Component.translatable(targets.size() == 1
                        ? "editor.historystages.graph.context.edit_subtitle"
                        : "editor.historystages.graph.context.edit_subtitle.many", targets.size()).getString(),
                () -> this.minecraft.setScreen(new net.bananemdnsa.historystages.client.editor.dialog.StageSubtitleTextScreen(
                        this, node.stageId(), node.individual(), targets.size(),
                        text -> saveShowcase(targets, SaveStageShowcasePacket.Field.SUBTITLE, text))));

        ContextMenu looks = new ContextMenu();
        looks.addEntry(Component.translatable("editor.historystages.graph.context.edit_style").getString(),
                () -> this.minecraft.setScreen(new StageStyleScreen(this, node.stageId(), node.individual())));
        looks.addEntry(Component.translatable(targets.size() == 1
                        ? "editor.historystages.graph.context.choose_creature"
                        : "editor.historystages.graph.context.choose_creature.many", targets.size()).getString(),
                () -> openCreaturePicker(targets));
        if (anyHasCreature(targets)) {
            looks.addEntry(Component.translatable("editor.historystages.graph.context.remove_creature").getString(),
                    () -> saveShowcase(targets, SaveStageShowcasePacket.Field.ENTITY_ICON, ""));
        }
        looks.addEntry(targets.size() == 1
                        ? Component.translatable("editor.historystages.graph.context.assign_preset").getString()
                        : Component.translatable("editor.historystages.graph.context.assign_preset.many", targets.size()).getString(),
                () -> this.minecraft.setScreen(new StylePresetPickerScreen(this, targets.size(),
                        presetId -> assignPreset(targets, presetId),
                        () -> this.minecraft.setScreen(new StylePresetsScreen(this)))));
        looks.addSeparator();
        looks.addEntry(Component.translatable("editor.historystages.graph.context.copy_style").getString(),
                () -> copyStyle(node));
        if (!StageStyleClipboard.isEmpty()) {
            looks.addEntry(Component.translatable("editor.historystages.graph.context.paste_style").getString(),
                    () -> pasteStyle(node));
        }

        contextMenu = new ContextMenu();
        contextMenu.addEntry(Component.translatable("editor.historystages.graph.context.edit_stage").getString(),
                () -> openStageEditor(node));
        contextMenu.addSeparator();
        contextMenu.addSubmenu(Component.translatable("editor.historystages.graph.context.texts").getString(), null, texts);
        contextMenu.addSubmenu(Component.translatable("editor.historystages.graph.context.look").getString(), null, looks);
        if (hasEdges(hit)) {
            contextMenu.addEntry(Component.translatable("editor.historystages.graph.context.edges").getString(),
                    () -> openEdgesPopup(hit, node));
        }
        contextMenu.addSeparator();
        contextMenu.addEntry(Component.translatable("editor.historystages.graph.context.select_branch").getString(),
                () -> canvas.select(GraphBranch.withDependents(hit, StageManager.graphPrerequisites(),
                        key -> model.nodes().containsKey(key))));
        contextMenu.addDangerEntry(Component.translatable("editor.historystages.graph.context.remove").getString(),
                () -> removeFromGraph(targets));
        playClick();
        contextMenu.show((int) mouseX, (int) mouseY, this.font);
        return true;
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /** On the map itself: no stage, and none of the panels that float over it or stand beside it. */
    private boolean onEmptyCanvas(double mouseX, double mouseY) {
        return mouseY >= TOP_BAR_H
                && canvas.nodeAt(mouseX, mouseY) == null
                && !canvas.isOverMinimap(mouseX, mouseY)
                && (sidebar == null || !sidebar.containsPoint(mouseX, mouseY) && !sidebar.overHandle(mouseX, mouseY))
                && (legend == null || !legend.containsPoint(mouseX, mouseY));
    }

    /** Everything that changes how the map looks for all stages at once. */
    private void openLookMenu(int x, int y) {
        contextMenu = new ContextMenu();
        contextMenu.addEntry(Component.translatable("editor.historystages.config.graph.look.base").getString(),
                () -> this.minecraft.setScreen(new BaseLookScreen(ConfigEditorScreen.detached(this), this)));
        contextMenu.addEntry(Component.translatable("editor.historystages.config.graph.look.view").getString(),
                () -> this.minecraft.setScreen(new ViewLookScreen(ConfigEditorScreen.detached(this), this)));
        contextMenu.addEntry(Component.translatable("editor.historystages.config.graph.look.window").getString(),
                () -> this.minecraft.setScreen(new WindowLookScreen(ConfigEditorScreen.detached(this), this)));
        contextMenu.addSeparator();
        contextMenu.addEntry(Component.translatable("editor.historystages.config.graph.style").getString(),
                () -> this.minecraft.setScreen(new GraphStyleScreen(ConfigEditorScreen.detached(this), this)));
        contextMenu.addEntry(Component.translatable("editor.historystages.graph.preset.manage").getString(),
                () -> this.minecraft.setScreen(new StylePresetsScreen(this)));
        contextMenu.addSeparator();
        contextMenu.addEntry(Component.translatable("editor.historystages.graph.look_menu.settings").getString(),
                () -> this.minecraft.setScreen(ConfigEditorScreen.onGraphTab(this)));
        contextMenu.show(x, y, this.font);
    }

    private boolean hasEdges(String key) {
        for (StageGraphModel.Edge edge : model.edges()) {
            if (edge.fromKey().equals(key) || edge.toKey().equals(key)) return true;
        }
        return false;
    }

    private void openEdgesPopup(String key, StageGraphModel.Node node) {
        List<String[]> edges = new ArrayList<>();
        for (StageGraphModel.Edge edge : model.edges()) edges.add(new String[]{edge.fromKey(), edge.toKey()});
        GraphStageData.Snapshot data = GraphStageData.get();
        EdgeToggleState state = EdgeToggleState.of(key, edges, (from, to) -> {
            StageGraphModel.Node target = model.nodes().get(to);
            return target != null && data.isEdgeHidden(from, target.stageId(), target.individual());
        });
        edgesPopup.show(node.label(), state,
                other -> {
                    StageGraphModel.Node n = model.nodes().get(other);
                    return n == null ? other : n.label();
                },
                other -> {
                    StageGraphModel.Node n = model.nodes().get(other);
                    return n == null ? 0x777777
                            : StageGraphConfig.styleFor(n.stageId(), n.individual(), n.state()).border();
                },
                this::saveHiddenEdges, this.width / 2, this.height / 2, this.height);
    }

    /**
     * Every stage whose list changed, in one packet; a hidden line lives on its target stage.
     * Applied locally at once too, as a preset assignment is, so the canvas and a reopened popup
     * do not show the old state until the server's sync comes back.
     */
    private void saveHiddenEdges(EdgeToggleState state) {
        Map<String, List<String>> changed = state.changedTargets(target -> {
            StageGraphModel.Node n = model.nodes().get(target);
            if (n == null) return List.of();
            GraphStageData.Entry entry = GraphStageData.get().tree(n.individual()).get(n.stageId());
            return entry == null || entry.hiddenFrom == null ? List.of() : entry.hiddenFrom;
        });
        List<GraphStageData.HiddenEdges> changes = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : changed.entrySet()) {
            StageGraphModel.Node n = model.nodes().get(e.getKey());
            if (n != null) changes.add(new GraphStageData.HiddenEdges(n.stageId(), n.individual(), e.getValue()));
        }
        if (changes.isEmpty()) return;
        net.bananemdnsa.historystages.client.ClientPacketHandler.sendToServer(new net.bananemdnsa.historystages.network.serverbound.SaveGraphHiddenEdgesPacket(changes));
        GraphStageData.set(GraphStageData.get().withHiddenFrom(changes));
        StageGraphConfig.invalidateCache();
    }

    private void openStageEditor(StageGraphModel.Node node) {
        Map<String, StageEntry> stages = node.individual()
                ? StageManager.getIndividualStages() : StageManager.getStages();
        StageEntry entry = stages.get(node.stageId());
        if (entry == null) return; // stage vanished (e.g. deleted from another client) between hit and click
        this.minecraft.setScreen(new StageDetailScreen(this, node.stageId(), entry, node.individual()));
    }

    /**
     * A node with nothing to copy leaves the clipboard alone. Overwriting it with an empty set
     * would destroy a style copied two nodes ago and make "Paste style" disappear from the menu,
     * with nothing on screen to explain either — so both outcomes say so with a toast.
     */
    private void copyStyle(StageGraphModel.Node node) {
        GraphStageData.Entry entry =
                GraphStageData.get().tree(node.individual()).get(node.stageId());
        if (entry == null || !entry.hasStyles()) {
            EditorToastHandler.show(EditorToast.Level.INFO,
                    Component.translatable("editor.historystages.graph.style.copy.empty.title"),
                    Component.translatable("editor.historystages.graph.style.copy.empty.message"));
            return;
        }
        StageStyleClipboard.copy(entry);
        EditorToastHandler.copiedToClipboard(node.stageId());
    }

    /**
     * Writes the clipboard onto a node, replacing whatever it had — a paste that left half the
     * old look in place would not be a paste.
     *
     * <p>Asks only when something would actually be lost. Always asking would make the case this
     * menu exists for, bringing several nodes into line quickly, tedious; never asking means a
     * misclick silently destroys hand-set values with no way back.
     */
    private void pasteStyle(StageGraphModel.Node node) {
        GraphStageData.Entry clipboard = StageStyleClipboard.get();
        if (clipboard == null) return;

        GraphStageData.Entry existing =
                GraphStageData.get().tree(node.individual()).get(node.stageId());
        boolean wouldOverwrite = existing != null && !existing.copyStyles().isEmpty();

        if (!wouldOverwrite) {
            applyPaste(node, clipboard);
            return;
        }

        this.minecraft.setScreen(new ConfirmDialog(this,
                Component.translatable("editor.historystages.graph.style.paste.title"),
                Component.translatable("editor.historystages.graph.style.paste.confirm"),
                () -> {
                    applyPaste(node, clipboard);
                    this.minecraft.setScreen(this);
                }));
    }

    private void applyPaste(StageGraphModel.Node node, GraphStageData.Entry clipboard) {
        ClientPacketHandler.sendToServer(new SaveStageGraphStylePacket(
                node.stageId(), node.individual(), GraphStageData.entryToJson(clipboard)));
        // Same optimistic update the style screen does, and the same reason: on a dedicated
        // server the node would otherwise keep its old look until the broadcast returns.
        GraphStageData.set(GraphStageData.get()
                .withStyle(node.stageId(), node.individual(), clipboard));
        StageGraphConfig.invalidateCache();
    }

    /**
     * Points every target at a preset, or at none. One packet for the lot; the same change is
     * made locally right away, so the nodes behind the picker do not wait for the broadcast.
     */
    private boolean creaturePickerOpen() {
        return creaturePicker != null && creaturePicker.isVisible();
    }

    private void openCreaturePicker(Set<String> graphKeys) {
        creatureTargets = graphKeys;
        if (creaturePicker == null) {
            // Single choice: a click on a creature picks it and closes the picker.
            creaturePicker = new net.bananemdnsa.historystages.client.editor.widget.list.SearchableEntityList(
                    id -> saveShowcase(creatureTargets, SaveStageShowcasePacket.Field.ENTITY_ICON, id));
        }
        creaturePicker.show(this.width / 2, this.height / 2, this.width);
    }

    private boolean anyHasCreature(Set<String> graphKeys) {
        GraphStageData.Snapshot data = GraphStageData.get();
        for (String key : graphKeys) {
            StageGraphModel.Node node = model.nodes().get(key);
            if (node != null && data.entityIcon(node.stageId(), node.individual()) != null) return true;
        }
        return false;
    }

    /** Subtitle or creature for every target: one packet, and the same change applied locally. */
    private void saveShowcase(Set<String> graphKeys, SaveStageShowcasePacket.Field field, String value) {
        // The server refuses it with a toast; keep the local copy from showing what never saved.
        if (field == SaveStageShowcasePacket.Field.SUBTITLE
                && net.bananemdnsa.historystages.data.graph.ShowcaseFieldValidator.subtitle(value) == null) {
            ClientPacketHandler.sendToServer(new SaveStageShowcasePacket(field, value, List.of()));
            return;
        }
        List<AssignStylePresetPacket.Target> targets = new ArrayList<>();
        GraphStageData.Snapshot data = GraphStageData.get();
        for (String key : graphKeys) {
            StageGraphModel.Node node = model.nodes().get(key);
            if (node == null) continue;
            targets.add(new AssignStylePresetPacket.Target(node.stageId(), node.individual()));
            data = field == SaveStageShowcasePacket.Field.SUBTITLE
                    ? data.withSubtitle(node.stageId(), node.individual(), value)
                    : data.withEntityIcon(node.stageId(), node.individual(), value);
        }
        if (targets.isEmpty()) return;
        ClientPacketHandler.sendToServer(new SaveStageShowcasePacket(field, value == null ? "" : value, targets));
        GraphStageData.set(data);
    }

    private void assignPreset(Set<String> graphKeys, String presetId) {
        List<AssignStylePresetPacket.Target> targets = new ArrayList<>();
        GraphStageData.Snapshot data = GraphStageData.get();
        for (String key : graphKeys) {
            StageGraphModel.Node node = model.nodes().get(key);
            if (node == null) continue;
            targets.add(new AssignStylePresetPacket.Target(node.stageId(), node.individual()));
            data = data.withAssignedPreset(node.stageId(), node.individual(), presetId);
        }
        if (targets.isEmpty()) return;
        ClientPacketHandler.sendToServer(new AssignStylePresetPacket(targets, presetId == null ? "" : presetId));
        GraphStageData.set(data);
        StageGraphConfig.invalidateCache();
    }

    /**
     * Forwards the click to {@link GraphCanvas#mouseClicked}, which arms panning on empty space.
     * Returns false untouched when the click was outside the canvas viewport, so callers never
     * mistake an off-canvas click for one on the map.
     */
    private boolean handleCanvasClick(double mouseX, double mouseY, int button) {
        // A click on the minimap only moves the camera; it never opens a stage on release.
        if (canvas.isOverMinimap(mouseX, mouseY)) return canvas.mouseClicked(mouseX, mouseY, button);
        if (!canvas.mouseClicked(mouseX, mouseY, button)) return false;
        // Opening deliberately does NOT happen here — see mouseReleased. Opening the detail
        // window on press means grabbing a node to move it throws a modal up over the very area
        // you were about to drag into.
        // Ctrl-clicks build the selection and never open anything.
        if (button == 0 && !(mode == Mode.EDITOR && hasControlDown())) {
            pressX = mouseX;
            pressY = mouseY;
            pressedOnCanvas = true;
        }
        return true;
    }

    /**
     * Opens the detail window on a node.
     *
     * <p>Asking the server for the node's dependency data is the window's own job, not this
     * screen's. It used to be fired from here, guarded by a set of stages already asked for —
     * but a screen that is not the current one stops ticking, so nothing here could ever notice
     * a reply going missing and ask again.
     */
    private void openDetail(String graphKey) {
        StageGraphModel.Node node = model.nodes().get(graphKey);
        if (node == null) return; // vanished between hit test and release

        detailKey = graphKey;
        this.minecraft.setScreen(new GraphDetailScreen(this, model, node));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        // Before the canvas: a scrollbar drag starts inside the sidebar but travels well past
        // its edges, and must not turn into a pan the moment the cursor leaves the strip.
        if (creaturePickerOpen()) return creaturePicker.mouseDragged(mouseX, mouseY);
        if (decorPickerOpen()) return decorPicker.mouseDragged(mouseX, mouseY);
        if (edgesPopup.isVisible()) return edgesPopup.mouseDragged(mouseX, mouseY);
        if (decorActive()) {
            if (decorEditor.mouseDragged(mouseX, mouseY, button)) return true;
            if (canvas.mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        if (sidebar != null && sidebar.mouseDragged(mouseY)) return true;
        if (canvas.mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (creaturePickerOpen() && creaturePicker.mouseReleased()) return true;
        if (decorPickerOpen() && decorPicker.mouseReleased()) return true;
        if (edgesPopup.mouseReleased()) return true;
        if (decorActive()) {
            pressedOnCanvas = false;
            if (decorEditor.mouseReleased(button)) return true;
            if (canvas.mouseReleased(mouseX, mouseY, button)) return true;
            return super.mouseReleased(mouseX, mouseY, button);
        }
        if (sidebar != null) sidebar.mouseReleased();
        boolean handled = canvas.mouseReleased(mouseX, mouseY, button);

        // A press that never turned into a drag is a click, and only then does the window open.
        // The same threshold the canvas uses to promote a press into a drag, so the two agree
        // on where a click stops being a click.
        if (pressedOnCanvas && button == 0) {
            pressedOnCanvas = false;
            double dx = mouseX - pressX;
            double dy = mouseY - pressY;
            if (dx * dx + dy * dy <= (double) CLICK_SLOP * CLICK_SLOP) {
                String hit = canvas.nodeAt(mouseX, mouseY);
                canvas.highlight(hit);
                if (hit != null) openDetail(hit);
                else canvas.clearSelection();
            }
            return true;
        }
        if (handled) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (creaturePickerOpen()) return creaturePicker.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (decorPickerOpen()) return decorPicker.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (edgesPopup.isVisible()) return edgesPopup.mouseScrolled(mouseX, mouseY, scrollY);
        if (shortcutsOpen && shortcutPanel.contains(mouseX, mouseY)) return true;
        if (decorActive()) {
            if (decorPanel.mouseScrolled(mouseX, mouseY, scrollY)) return true;
            if (canvas.mouseScrolled(mouseX, mouseY, scrollY)) return true;
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (sidebar != null && sidebar.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        if (canvas.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (creaturePickerOpen()) return creaturePicker.charTyped(codePoint);
        if (decorPickerOpen()) return decorPicker.charTyped(codePoint);
        if (decorActive()) {
            if (decorPanel.charTyped(codePoint)) return true;
            return super.charTyped(codePoint, modifiers);
        }
        if (sidebar != null && sidebar.charTyped(codePoint)) return true;
        return super.charTyped(codePoint, modifiers);
    }

    /** Canvas CPU time, bottom left above everything else. */
    private void renderFrameTime(GuiGraphics g) {
        String text = Component.translatable("editor.historystages.graph.frame_time",
                String.format(java.util.Locale.ROOT, "%.2f", frameTimer.averageMs()),
                String.format(java.util.Locale.ROOT, "%.2f", frameTimer.worstMs())).getString();
        int w = this.font.width(text) + 6;
        int y = this.height - 14;
        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        g.fill(2, y - 2, 2 + w, y + 10, 0xC0000000);
        g.drawString(this.font, text, 5, y, 0xFFFFFF55, false);
        g.pose().popPose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // The sidebar consumes ESC only to close its filter dropdown or to leave the search
        // field; otherwise it falls through to super, whose onClose() closes this screen.
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && contextMenu != null && contextMenu.isVisible()) {
            contextMenu.hide();
            return true;
        }
        if (creaturePickerOpen()) return creaturePicker.keyPressed(keyCode);
        if (decorPickerOpen()) return decorPicker.keyPressed(keyCode);
        if (edgesPopup.isVisible()) return edgesPopup.keyPressed(keyCode);
        if (keyCode == GLFW.GLFW_KEY_F9) {
            showFrameTime = !showFrameTime;
            return true;
        }
        if (decorActive()) {
            if (decorPanel.keyPressed(keyCode)) return true;
            if (decorPanel.isEditing()) return true;
            if (decorEditor.keyPressed(keyCode)) return true;
            if (keyCode == GLFW.GLFW_KEY_ESCAPE && shortcutsOpen) {
                shortcutsOpen = false;
                return true;
            }
            // Esc with nothing left to cancel leaves the mode before it leaves the graph.
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                toggleDecorMode();
                return true;
            }
            boolean menuOpen = contextMenu != null && contextMenu.isVisible();
            if (!menuOpen && !decorEditor.isGesture()) {
                GraphKeys.Action action = GraphKeys.resolve(keyCode, GLFW.glfwGetKeyName(keyCode, scanCode),
                        hasControlDown(), hasShiftDown());
                if (action != null && runDecorShortcut(action)) return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (sidebar != null && sidebar.keyPressed(keyCode)) return true;
        boolean typing = sidebar != null && sidebar.isSearchFocused();
        // Esc peels off one layer at a time: the overview, then the selection, then the graph.
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && !typing) {
            if (shortcutsOpen) {
                shortcutsOpen = false;
                return true;
            }
            if (!canvas.selection().isEmpty()) {
                canvas.clearSelection();
                return true;
            }
        }
        boolean menuOpen = contextMenu != null && contextMenu.isVisible();
        if (!typing && !menuOpen && !canvas.isBusy()) {
            GraphKeys.Action action = GraphKeys.resolve(keyCode, GLFW.glfwGetKeyName(keyCode, scanCode),
                    hasControlDown(), hasShiftDown());
            if (action != null && runShortcut(action)) return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** @return false when the key means nothing in this view, so it can fall through */
    private boolean runShortcut(GraphKeys.Action action) {
        switch (action) {
            case SEARCH -> {
                if (sidebar == null) return false;
                sidebar.focusSearch();
            }
            case FIT -> canvas.fitToContent();
            case ZOOM_IN -> canvas.zoomBy(1);
            case ZOOM_OUT -> canvas.zoomBy(-1);
            case ZOOM_RESET -> canvas.resetZoom();
            case MINIMAP -> canvas.toggleMinimap();
            case HELP -> shortcutsOpen = !shortcutsOpen;
            default -> {
                return mode == Mode.EDITOR && runEditorShortcut(action);
            }
        }
        return true;
    }

    private boolean runEditorShortcut(GraphKeys.Action action) {
        switch (action) {
            case UNDO -> travel(true);
            case REDO -> travel(false);
            case SELECT_ALL -> canvas.selectAll();
            case SELECT_NONE -> canvas.clearSelection();
            case REMOVE -> {
                Set<String> targets = keyboardTargets();
                if (targets.isEmpty()) return false;
                removeFromGraph(targets);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /**
     * What Delete acts on: the selection, or else the stage picked in the sidebar list, which
     * keeps its ring on the map.
     */
    private Set<String> keyboardTargets() {
        if (!canvas.selection().isEmpty()) return Set.copyOf(canvas.selection());
        String focused = canvas.focusedKey();
        return focused != null && model.nodes().containsKey(focused) ? Set.of(focused) : Set.of();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    /** Also runs when a dialog opens on top, so nothing half-done is left behind. */
    @Override
    public void removed() {
        if (decorEditor != null) decorEditor.leave();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    // --- Authoring: drag/freeze, re-arrange -----------------------------------------------

    /**
     * {@link GraphCanvas.DragHandler}: a drag just completed. The canvas has not moved anything
     * yet — {@code commit} does that. When every touched tree is already frozen it commits and
     * saves immediately; otherwise one confirmation covers all of them, and declining it leaves
     * the canvas untouched.
     */
    private void handleDrop(Map<Boolean, Map<String, GraphPos>> positions, Runnable commit) {
        savePositions(positions, commit);
    }

    /**
     * Takes stages off the map. Same path as a drop: each touched tree's complete position map,
     * minus these stages, goes out as one SaveGraphPositionsPacket — and an unfrozen tree asks
     * first, because taking something off is the moment the author starts owning the layout.
     */
    private void removeFromGraph(Set<String> graphKeys) {
        Map<Boolean, Map<String, GraphPos>> positions = new LinkedHashMap<>();
        for (boolean individual : new boolean[]{false, true}) {
            boolean touched = false;
            Map<String, GraphPos> tree = new LinkedHashMap<>();
            for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
                StageGraphModel.Node node = e.getValue();
                if (node.individual() != individual) continue;
                if (graphKeys.contains(e.getKey())) touched = true;
                else tree.put(node.stageId(), node.pos());
            }
            if (touched) positions.put(individual, tree);
        }
        if (positions.isEmpty()) return;
        canvas.clearSelection();
        savePositions(positions, () -> {});
    }

    private void savePositions(Map<Boolean, Map<String, GraphPos>> positions, Runnable commit) {
        Runnable apply = () -> {
            Map<Boolean, TreeState> before = capture(positions.keySet());
            commit.run();
            positions.forEach(this::sendPositions);
            reloadModel();
            history.record(Step.between(before, capture(positions.keySet())));
        };
        boolean anyUnfrozen = false;
        for (boolean individual : positions.keySet()) {
            if (!GraphLayoutData.get().isFrozen(individual)) anyUnfrozen = true;
        }
        if (!anyUnfrozen) {
            apply.run();
            return;
        }
        this.minecraft.setScreen(new ConfirmDialog(this,
                Component.translatable("editor.historystages.graph.freeze.title"),
                Component.translatable("editor.historystages.graph.freeze.confirm"),
                () -> {
                    apply.run();
                    this.minecraft.setScreen(this);
                }));
    }

    /**
     * Rebuilds the model from the local layout snapshot, which {@link #sendPositions} has just
     * updated. Moving nodes in place is not enough: a stage placed from the tray has no edges
     * in the old model, and one taken off still has them.
     */
    private void reloadModel() {
        model = buildModel();
        progress = progressOf(model);
        canvas.setModel(model);
        if (sidebar != null) sidebar.setModel(model);
    }

    private void sendPositions(boolean individual, Map<String, GraphPos> positions) {
        ClientPacketHandler.sendToServer(new SaveGraphPositionsPacket(individual, positions));
        // Optimistic local update, mirroring GraphLayoutData.freeze's in-memory effect only —
        // saving graph_layout.json is the server's job (the packet handler already does it);
        // doing it here too would write an unwanted copy into this client's own settings folder.
        GraphLayoutData.Snapshot cur = GraphLayoutData.get();
        Map<String, GraphPos> copy = new HashMap<>(positions);
        // Sending positions IS freezing, so the flag flips here too — otherwise the confirmation
        // would come back on the very next drag.
        GraphLayoutData.set(individual
                ? new GraphLayoutData.Snapshot(cur.global(), copy, cur.globalFrozen(), true)
                : new GraphLayoutData.Snapshot(copy, cur.individual(), true, cur.individualFrozen()));
    }

    private void confirmRearrange() {
        this.minecraft.setScreen(new ConfirmDialog(this,
                Component.translatable("editor.historystages.graph.rearrange"),
                Component.translatable("editor.historystages.graph.rearrange.confirm"),
                this::performRearrange));
    }

    private void performRearrange() {
        Set<Boolean> bothTrees = Set.of(false, true);
        Map<Boolean, TreeState> before = capture(bothTrees);
        ClientPacketHandler.sendToServer(new RearrangeGraphPacket(false));
        ClientPacketHandler.sendToServer(new RearrangeGraphPacket(true));

        // Optimistic local preview: GraphAutoLayout is pure, side-effect-free logic shared by
        // both sides, and StageManager.recomputeGraphLayout() deliberately never saves — calling
        // it here mirrors exactly what the server just kicked off, in memory only, so the screen
        // updates immediately (via the re-init below) instead of sitting stale until the round
        // trip completes. The eventual SyncStageDefinitionsPacket reply overwrites this with the
        // authoritative result.
        GraphLayoutData.set(GraphLayoutData.Snapshot.empty());
        StageManager.recomputeGraphLayout();
        history.record(Step.rearrange(before, capture(bothTrees)));

        canvas.clearSelection();
        this.minecraft.setScreen(this);
    }

    // --- Undo/redo ---------------------------------------------------------------------------

    private static Map<Boolean, TreeState> capture(Set<Boolean> trees) {
        GraphLayoutData.Snapshot snap = GraphLayoutData.get();
        Map<Boolean, TreeState> out = new HashMap<>();
        for (boolean individual : trees) {
            out.put(individual, TreeState.of(snap.isFrozen(individual), snap.tree(individual)));
        }
        return out;
    }

    // --- Decoration mode ----------------------------------------------------------------------

    private boolean decorActive() {
        return decorMode && mode == Mode.EDITOR && decorEditor != null;
    }

    private boolean decorPickerOpen() {
        return decorPicker != null && decorPicker.isVisible();
    }

    private void toggleDecorMode() {
        if (decorEditor != null) decorEditor.leave();
        decorMode = !decorMode;
        canvas.clearSelection();
        canvas.setDecorMode(decorActive());
        if (contextMenu != null) contextMenu.hide();
    }

    /** In the decoration mode only the view keys and undo/redo mean anything. */
    private boolean runDecorShortcut(GraphKeys.Action action) {
        switch (action) {
            case UNDO -> travel(true);
            case REDO -> travel(false);
            case FIT -> canvas.fitToContent();
            case ZOOM_IN -> canvas.zoomBy(1);
            case ZOOM_OUT -> canvas.zoomBy(-1);
            case ZOOM_RESET -> canvas.resetZoom();
            case MINIMAP -> canvas.toggleMinimap();
            case HELP -> shortcutsOpen = !shortcutsOpen;
            default -> {
                return false;
            }
        }
        return true;
    }

    private net.bananemdnsa.historystages.client.editor.graph.DecorEditor.Host decorHost() {
        return new net.bananemdnsa.historystages.client.editor.graph.DecorEditor.Host() {
            @Override
            public void openTexturePicker(java.util.function.Consumer<String> onPick) {
                net.bananemdnsa.historystages.client.editor.graph.AuraPicker auras = new net.bananemdnsa.historystages.client.editor.graph.AuraPicker("", path -> {
                    decorPicker = null;
                    onPick.accept(path);
                }, () -> {
                    net.bananemdnsa.historystages.client.editor.widget.list.SearchableTextureList list =
                            new net.bananemdnsa.historystages.client.editor.widget.list.SearchableTextureList(texture -> {
                                decorPicker = null;
                                onPick.accept(texture);
                            }, List.of("textures/block", "textures/item"), List.of(
                                    Component.translatable("editor.historystages.graph.aura.tab.blocks").getString(),
                                    Component.translatable("editor.historystages.graph.aura.tab.items").getString()));
                    decorPicker = list;
                    list.show(width / 2, height / 2, width);
                }, () -> {
                    decorPicker = null;
                    minecraft.setScreen(new net.bananemdnsa.historystages.client.editor.dialog.DecorTexturePathScreen(
                            StageGraphScreen.this, "", onPick));
                });
                decorPicker = auras;
                auras.show(width / 2, height / 2, width);
            }

            @Override
            public void openItemPicker(java.util.function.Consumer<String> onPick) {
                net.bananemdnsa.historystages.client.editor.widget.list.SearchableItemList list =
                        new net.bananemdnsa.historystages.client.editor.widget.list.SearchableItemList(id -> {
                            decorPicker = null;
                            onPick.accept(id);
                        });
                decorPicker = list;
                list.show(width / 2, height / 2, width);
            }

            @Override
            public void openCreaturePicker(java.util.function.Consumer<String> onPick) {
                net.bananemdnsa.historystages.client.editor.widget.list.SearchableEntityList list =
                        new net.bananemdnsa.historystages.client.editor.widget.list.SearchableEntityList(id -> {
                            decorPicker = null;
                            onPick.accept(id);
                        });
                decorPicker = list;
                list.show(width / 2, height / 2, width);
            }

            @Override
            public void openTextDialog(String current, java.util.function.Consumer<String> onDone) {
                minecraft.setScreen(new net.bananemdnsa.historystages.api.editor.widget.FormattedTextScreen(
                        StageGraphScreen.this,
                        Component.translatable("editor.historystages.graph.decor.text.title"),
                        current,
                        Component.translatable("editor.historystages.graph.decor.text.hint").getString(),
                        List.of(), onDone));
            }

            @Override
            public void openColorDialog(Component title, String current, String defaultValue,
                                        java.util.function.Consumer<String> onDone) {
                minecraft.setScreen(new net.bananemdnsa.historystages.client.editor.dialog.ColorInputScreen(
                        StageGraphScreen.this, title, current, defaultValue, onDone));
            }

            @Override
            public void showContextMenu(ContextMenu menu, int x, int y) {
                contextMenu = menu;
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                menu.show(x, y, font);
            }
        };
    }

    /** Undo when {@code backwards}, redo otherwise. */
    private void travel(boolean backwards) {
        if (decorActive()) {
            net.bananemdnsa.historystages.data.graph.decor.DecorHistory.Result decor =
                    backwards ? decorEditor.undo() : decorEditor.redo();
            if (decor == net.bananemdnsa.historystages.data.graph.decor.DecorHistory.Result.DISCARDED) showHistoryDiscarded();
            return;
        }
        GraphLayoutHistory.Result result = backwards ? history.undo(applier) : history.redo(applier);
        switch (result) {
            case DONE -> {
                canvas.clearSelection();
                reloadModel();
            }
            case DISCARDED -> showHistoryDiscarded();
            case NOTHING -> { }
        }
    }

    private static void showHistoryDiscarded() {
        EditorToastHandler.show(EditorToast.Level.INFO,
                Component.translatable("editor.historystages.graph.history.discarded.title"),
                Component.translatable("editor.historystages.graph.history.discarded.message"));
    }
}
