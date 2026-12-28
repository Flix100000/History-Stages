package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.client.editor.graph.edge.EdgeSettings;
import net.bananemdnsa.historystages.client.editor.graph.panel.GraphMinimap;
import net.bananemdnsa.historystages.client.editor.graph.style.CanvasBackgrounds;
import net.bananemdnsa.historystages.client.editor.graph.style.CanvasSettings;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.ResolvedCanvasBackground;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * The stage graph's drawing surface as the screen sees it. Owns no application state beyond the
 * currently focused node — the sidebar, the detail panel and everything they trigger belong to the
 * screen that composes this canvas.
 *
 * <p>The work is split three ways: {@link GraphCamera} (viewport, pan, zoom and the one
 * grid-to-screen transform), {@link GraphRenderer} (everything drawn on the map) and
 * {@link GraphInteraction} (panning, dragging, dropping). This class only wires them together and
 * keeps the public surface the screen and the sidebar use.
 */
public final class GraphCanvas {

    /**
     * Reports a completed drag-drop to the host screen, which alone decides whether a touched
     * tree needs a freeze confirmation first. The move itself is not applied to the model until
     * {@code commit} runs — declining the confirmation leaves the canvas exactly as it was
     * before the drag, since nothing was ever mutated.
     */
    public interface DragHandler {
        /**
         * @param resultingPositions one entry per tree the drop touches (individual flag → that
         *                           tree's complete position map); a group drag can touch both
         */
        void onDrop(Map<Boolean, Map<String, GraphPos>> resultingPositions, Runnable commit);
    }

    /**
     * Where a node dragged off the map can be dropped to take it out of the graph — the sidebar.
     * Asked on release, so the canvas itself never needs to know where the sidebar is.
     */
    public interface RemoveTarget {
        boolean contains(double mx, double my);

        void onRemove(Set<String> graphKeys);
    }

    private final GraphCamera camera;
    private final GraphRenderer renderer;
    private final GraphInteraction interaction;
    private final GraphMinimap minimap;

    private StageGraphModel model;
    /** Graph key of the node the highlight ring is drawn around, set by {@link #focusOn}. */
    private String focusedKey;
    private ResolvedCanvasBackground background;

    public GraphCanvas(StageGraphModel model, int x, int y, int width, int height, boolean editor) {
        this.camera = new GraphCamera(x, y, width, height);
        this.renderer = new GraphRenderer(camera);
        this.interaction = new GraphInteraction(camera, renderer, editor, renderer::refreshDrawOrder);
        this.minimap = new GraphMinimap(camera, renderer);
        renderer.setMarkEmpty(editor);
        renderer.setGhostHiddenEdges(editor);
        renderer.setDecorEditor(editor);
        setModel(model);
    }

    /** Whether the node marks a stage that locks nothing; always false in the player view. */
    public boolean isEmptyStage(String graphKey) {
        return renderer.isEmptyStage(graphKey);
    }

    public void setDragHandler(DragHandler handler) {
        interaction.setDragHandler(handler);
    }

    public void setRemoveTarget(RemoveTarget target) {
        interaction.setRemoveTarget(target);
    }

    /** Graph keys picked with Ctrl-click or the rubber band. */
    public Set<String> selection() {
        return interaction.selection();
    }

    public void select(Collection<String> graphKeys) {
        interaction.select(graphKeys);
    }

    public void clearSelection() {
        interaction.clearSelection();
    }

    public void selectAll() {
        interaction.selectAll();
    }

    /** True while a pan, drag or rubber band is in progress; keyboard shortcuts wait for it. */
    public boolean isBusy() {
        return interaction.isBusy();
    }

    public void zoomBy(int steps) {
        camera.zoomBy(steps, model);
    }

    public void resetZoom() {
        camera.resetZoom(model);
    }

    /** The legend's box as last drawn ({x, y, w, h}), or null; the minimap keeps clear of it. */
    public void avoidForMinimap(int[] box) {
        minimap.avoid(box);
    }

    /** Whether the point lies on the name chip of a shortened line. */
    public boolean isOverNameChip(double mx, double my) {
        return camera.within(mx, my) && renderer.stubChipTarget(mx, my) != null;
    }

    /** Whether the point lies on the minimap. */
    public boolean isOverMinimap(double mx, double my) {
        return minimap.contains(mx, my);
    }

    /** Shows or hides the minimap until the graph is closed, whatever the look says. */
    public void toggleMinimap() {
        minimap.toggle(renderer.viewLook());
    }

    /** Keeps the minimap off this canvas, whatever the look says; false lets the look decide again. */
    public void setMinimapHidden(boolean hidden) {
        minimap.setHidden(hidden);
    }

    /** See {@link GraphMinimap#setScaled}. */
    public void setMinimapScaled(boolean scaled) {
        minimap.setScaled(scaled);
    }

    /** The minimap as last drawn ({x, y, w, h}), or null while there is none. */
    public int[] minimapBox() {
        return minimap.lastBox();
    }

    // --- For a look editor's preview --------------------------------------------------------

    /** Draws with these canvas settings instead of the config's; null goes back to the config. */
    public void setSettings(CanvasSettings settings) {
        renderer.setSettings(settings);
    }

    /** Null goes back to the saved styles. */
    public void setStyleSource(GraphStyleSource source) {
        renderer.setStyleSource(source);
    }

    public void setDecorHidden(boolean hidden) {
        renderer.setDecorHidden(hidden);
    }

    public void pan(double dx, double dy) {
        camera.pan(dx, dy, model);
    }

    /** The end of a pan: the map settles on whole pixels. */
    public void settle() {
        camera.snapCameraToPixel();
    }

    /** See {@link GraphCamera#view}. */
    public float[] view() {
        return camera.view();
    }

    public void setView(float[] view) {
        camera.setView(view);
    }

    public void forceZoom(float zoom) {
        camera.forceZoom(zoom);
    }

    public boolean overLine(double mx, double my) {
        return renderer.overLine(mx, my, 4);
    }

    /** The stage's caption on screen ({x, y, w, h}), or null while it has none. */
    public int[] captionBox(String key, Font font) {
        StageGraphModel.Node node = model == null ? null : model.nodes().get(key);
        return node == null ? null : renderer.captionBox(node, font);
    }

    /** Draws the lines with these settings instead of the config's; null goes back to the config. */
    public void setEdgeOverride(EdgeSettings settings) {
        renderer.setEdgeOverride(settings);
    }

    /** Null draws graph.toml's background; the player view hands in its own. */
    public void setLook(net.bananemdnsa.historystages.data.graph.look.ViewLook look) {
        renderer.setLook(look);
    }

    /** The stage under the cursor in the last frame, or null. */
    public String hoveredKey() {
        return renderer.hoveredKey();
    }

    /**
     * Where a tooltip about {@code key} may go without covering it: {x, top, bottom} on screen,
     * the stage's centre column and the space just below its caption and just above its shape.
     * Null when the stage is not on the map.
     */
    public int[] tooltipAnchor(String key) {
        StageGraphModel.Node node = model == null ? null : model.nodes().get(key);
        if (node == null) return null;
        int cx = camera.screenX(node.pos().x());
        int cy = camera.screenY(node.pos().y());
        int r = Math.round(renderer.captionRadiusFor(node) * 1.2f);
        int caption = Math.round(12 * camera.zoom());
        return new int[]{cx, cy - r - 3, cy + r + caption + 3};
    }

    /** The hovered stage's resolved style, for the tooltip's frame colour. */
    public net.bananemdnsa.historystages.data.graph.ResolvedStyle styleFor(String key) {
        StageGraphModel.Node node = model == null ? null : model.nodes().get(key);
        return node == null ? null : renderer.styleOf(node);
    }

    public StageGraphModel model() {
        return model;
    }

    public void setBackground(ResolvedCanvasBackground background) {
        this.background = background;
    }

    public void setModel(StageGraphModel model) {
        this.model = model;
        renderer.setModel(model);
        interaction.setModel(model);
    }

    public void setBounds(int x, int y, int width, int height) {
        camera.setBounds(x, y, width, height);
    }

    /** See {@link GraphCamera#setClipRight}. */
    public void setClipRight(int rightEdge) {
        camera.setClipRight(rightEdge);
    }

    /** The node currently highlighted (last target of {@link #focusOn}), or null. */
    public String focusedKey() {
        return focusedKey;
    }

    public int screenX(int gridX) {
        return camera.screenX(gridX);
    }

    // --- Decoration: fractional grid positions, same mapping the renderer uses --------------

    /** Screen pixels per grid cell at the current zoom. */
    public float cellPx() {
        return camera.cellSize() * camera.zoom();
    }

    public float decorScreenX(double gridX) {
        return (float) (camera.panX() + gridX * cellPx());
    }

    public float decorScreenY(double gridY) {
        return (float) (camera.panY() + gridY * cellPx());
    }

    public double decorGridX(double screenX) {
        return (screenX - camera.panX()) / cellPx();
    }

    public double decorGridY(double screenY) {
        return (screenY - camera.panY()) / cellPx();
    }

    public boolean within(double mx, double my) {
        return camera.within(mx, my);
    }

    /** Clips to the map; the caller pairs it with {@code disableScissor}. */
    public void enableMapScissor(GuiGraphics g) {
        g.enableScissor(camera.viewX(), camera.viewY(), camera.viewX() + camera.viewW(), camera.viewY() + camera.viewH());
    }

    /** Pixels per grid cell at zoom 1, the scale text on the map is laid out in. */
    public int cellSize() {
        return camera.cellSize();
    }

    /** The grid position in the middle of the view. */
    public double[] viewCentre() {
        return new double[]{decorGridX(camera.viewX() + camera.viewW() / 2.0), decorGridY(camera.viewY() + camera.viewH() / 2.0)};
    }

    /** Brings a grid position into the middle of the view, unless it is on screen already. */
    public void reveal(double gridX, double gridY) {
        if (camera.within(decorScreenX(gridX), decorScreenY(gridY))) return;
        camera.centerOnGrid((float) gridX, (float) gridY, model);
    }

    public void setHiddenDecor(java.util.Set<String> ids) {
        renderer.setHiddenDecor(ids);
    }

    /** The decoration mode's look through a player's eyes: nothing dimmed, nothing only authors see. */
    public void setDecorAsPlayer(boolean on) {
        renderer.setDecorEditor(!on);
        renderer.setDimStages(!on);
    }

    /** Top centre of the map, where the decoration mode shows its pick hint. */
    public int decorHintX() {
        return camera.viewX() + camera.viewW() / 2;
    }

    public int decorHintY() {
        return camera.viewY() + 6;
    }

    /** Decoration mode: stages hold still and dim, the map only pans. */
    public void setDecorMode(boolean on) {
        interaction.setPanOnly(on);
        renderer.setDimStages(on);
    }

    public int screenY(int gridY) {
        return camera.screenY(gridY);
    }

    public int gridX(double screenX) {
        return camera.gridX(screenX);
    }

    public int gridY(double screenY) {
        return camera.gridY(screenY);
    }

    public void render(GuiGraphics g, Font font, int mouseX, int mouseY, float partialTick) {
        if (camera.viewW() <= 0 || camera.viewH() <= 0) return;
        ResolvedCanvasBackground bg = background != null ? background : CanvasBackgrounds.fromConfig();
        // A stage under the minimap is not pointed at.
        boolean overMap = minimap.contains(mouseX, mouseY);
        int mapMouseX = overMap ? Integer.MIN_VALUE / 2 : mouseX;
        int mapMouseY = overMap ? Integer.MIN_VALUE / 2 : mouseY;
        renderer.renderMap(g, font, bg, mapMouseX, mapMouseY, focusedKey, interaction.selection(),
                () -> interaction.renderInMap(g, mouseX, mouseY));
        minimap.render(g, font, model, renderer.viewLook(), mouseX, mouseY);
        interaction.renderOverlay(g, font, mouseX, mouseY);
    }

    /** Graph key of the topmost node under the point, or null. */
    public String nodeAt(double mx, double my) {
        if (minimap.contains(mx, my)) return null;
        return renderer.nodeAt(mx, my);
    }

    /**
     * Highlights {@code graphKey} without moving the camera.
     *
     * <p>Selecting a node by clicking it must not recentre the view: the node is already under
     * the cursor, and yanking the map out from under a click makes the canvas feel like it is
     * fighting you. Recentring is what {@link #focusOn} is for, and that is the sidebar's job —
     * there the target genuinely may be off screen.
     */
    public void highlight(String graphKey) {
        focusedKey = graphKey;
    }

    /** Centres the viewport on {@code graphKey} at the current zoom, and highlights it. */
    public void focusOn(String graphKey) {
        if (model == null) return;
        StageGraphModel.Node node = model.nodes().get(graphKey);
        if (node == null) return;
        focusedKey = graphKey;
        camera.centerOn(node.pos());
    }

    /** Fits the viewport to the bounding box of every currently visible node. */
    public void fitToContent() {
        camera.fitToContent(model);
    }

    /** See {@link GraphInteraction#beginExternalDrag}. */
    public void beginExternalDrag(StageGraphModel.Node unplaced, double mx, double my) {
        interaction.beginExternalDrag(unplaced, mx, my);
    }

    /** True while a press on a node or an unplaced stage may still turn into a drag. */
    public boolean isDragging() {
        return interaction.isDragArmed();
    }

    /** The unplaced stage being dragged onto the map right now, or null. */
    public StageGraphModel.Node draggedUnplaced() {
        return interaction.draggedUnplaced();
    }

    /** True while nodes already on the map are being dragged and could be dropped on the sidebar. */
    public boolean isDraggingPlacedNode() {
        return interaction.isDraggingPlacedNode();
    }

    public int draggedCount() {
        return interaction.draggedCount();
    }

    public String draggedLabel() {
        return interaction.draggedLabel();
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (minimap.mouseClicked(mx, my, button, model)) return true;
        // A shortened line's name chip jumps to the stage it names.
        String chip = button == 0 && camera.within(mx, my) ? renderer.stubChipTarget(mx, my) : null;
        if (chip != null) {
            focusOn(chip);
            return true;
        }
        return interaction.mouseClicked(mx, my, button);
    }

    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (minimap.mouseDragged(mx, my, model)) return true;
        return interaction.mouseDragged(mx, my, button, dx, dy);
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (minimap.mouseReleased()) return true;
        return interaction.mouseReleased(mx, my, button);
    }

    public boolean mouseScrolled(double mx, double my, double scrollY) {
        return camera.scroll(mx, my, scrollY, model);
    }
}
