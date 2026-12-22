package net.bananemdnsa.historystages.client.editor.graph.decor;

import com.mojang.math.Axis;
import net.bananemdnsa.historystages.client.ClientPacketHandler;
import net.bananemdnsa.historystages.client.editor.graph.GraphCanvas;
import net.bananemdnsa.historystages.client.editor.graph.GraphUnlocks;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.node.AuraTextures;
import net.bananemdnsa.historystages.client.editor.widget.ContextMenu;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.decor.DecorAlign;
import net.bananemdnsa.historystages.data.graph.decor.DecorClipboard;
import net.bananemdnsa.historystages.data.graph.decor.DecorGesture;
import net.bananemdnsa.historystages.data.graph.decor.DecorHistory;
import net.bananemdnsa.historystages.data.graph.decor.DecorLayout;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.bananemdnsa.historystages.data.graph.decor.DecorPending;
import net.bananemdnsa.historystages.data.graph.decor.DecorResize;
import net.bananemdnsa.historystages.data.graph.decor.DecorSnap;
import net.bananemdnsa.historystages.data.graph.decor.DecorValidator;
import net.bananemdnsa.historystages.data.graph.decor.DecorVisibility;
import net.bananemdnsa.historystages.data.graph.decor.GraphDecorData;
import net.bananemdnsa.historystages.network.serverbound.SaveGraphDecorPacket;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * The decoration mode of the graph editor: selecting, dragging, resizing and turning decoration
 * objects, their context menus, the stage pick used for pinning and conditions, and the look at
 * the map as a player would see it.
 *
 * <p>Every edit is applied locally at once, so the map follows the mouse. History and the save
 * packet only happen once a gesture is finished (mouse released, dialog closed, arrow keys left
 * alone for a moment), so a drag is one undo step and one packet. The properties panel lives in {@link DecorPropertiesPanel}.
 */
public final class DecorEditor {

    /** What the screen has to open on the editor's behalf. */
    public interface Host {
        void openTexturePicker(Consumer<String> onPick);

        void openItemPicker(Consumer<String> onPick);

        void openCreaturePicker(Consumer<String> onPick);

        void openTextDialog(String current, Consumer<String> onDone);

        /** {@code onLive} gets every colour on the way; {@code onCancel} has to take those back. */
        void openColorDialog(Component title, String current, String defaultValue,
                             Consumer<String> onLive, Consumer<String> onDone, Runnable onCancel);

        /** The player view was switched, or stages in it: the map has to be built again. */
        void playerViewChanged();

        void showContextMenu(ContextMenu menu, int x, int y);
    }

    public enum PickTarget { PIN, CONDITION }

    private static final int HANDLE = 3;
    private static final int HANDLE_REACH = 6;
    private static final int ROTATE_ARM = 14;
    private static final int SELECT = 0xFFC9A0FF;
    private static final double NUDGE = 0.1;
    /** Arrow keys pressed within this time of each other are one step. */
    private static final long NUDGE_IDLE_MS = 400;

    /** Pixels a press may move and still be a click. */
    private static final int CLICK_SLOP = 3;
    private static final long DOUBLE_CLICK_MS = 300;
    /** Pixels within which an edge or centre sticks to a line. */
    private static final double SNAP_REACH = 5;
    private static final int SELECT_LOCKED = 0xFF8A7F99;
    private static final int GUIDE = 0xFF44CCFF;
    private static final int BAND_FILL = 0x22C9A0FF;

    /** Copy and paste across openings of the graph. */
    private static DecorClipboard clipboard;
    /** Stays as the author left it until the game is closed. */
    private static boolean snapping = true;

    private final GraphCanvas canvas;
    private final Host host;
    private final DecorHistory history = DecorHistory.CLIENT;

    private final Set<String> selection = new LinkedHashSet<>();
    /** Switched off in the list until the graph is closed; players still see them. */
    private final Set<String> hidden = new HashSet<>();
    private PickTarget picking;

    /** A gesture without a grab is a run of arrow keys that has not been saved yet. */
    private enum Grab { NONE, MOVE, RESIZE, ROTATE, COLOUR }

    private Grab grab = Grab.NONE;
    private int handleX, handleY;
    private double pressX, pressY;
    /** False until the mouse has left the spot it was pressed on. */
    private boolean moved;
    private DecorGesture gesture;
    private long nudgedAt;

    /** What a drag sticks to, collected once when it begins. */
    private double[] snapX = {}, snapY = {};
    private double guideX = Double.NaN, guideY = Double.NaN;

    /** Selection frame {x, y, x, y} while one is being dragged out. */
    private double[] band;
    /** A press on empty map: the canvas pans, and only a press that stays put clears the selection. */
    private boolean emptyPress;
    private String lastClicked;
    private long lastClickAt;
    private double mouseX, mouseY;

    /** The stages the imagined player has, or null while the author looks at the map as an author. */
    private Set<String> playerUnlocks;

    public DecorEditor(GraphCanvas canvas, Host host) {
        this.canvas = canvas;
        this.host = host;
    }

    // --- state -------------------------------------------------------------------------------

    public List<DecorObject> objects() {
        return GraphDecorData.get().objects();
    }

    /** The selected objects in list order; those deleted meanwhile are left out. */
    public List<DecorObject> selected() {
        if (selection.isEmpty()) return List.of();
        List<DecorObject> out = new ArrayList<>();
        for (DecorObject o : objects()) if (selection.contains(o.id())) out.add(o);
        return out;
    }

    /** The selected object while it is the only one, or null. */
    private DecorObject single() {
        List<DecorObject> all = selected();
        return all.size() == 1 ? all.get(0) : null;
    }

    public boolean isSelected(String id) {
        return selection.contains(id);
    }

    private void selectOnly(String id) {
        selection.clear();
        selection.add(id);
    }

    private void toggleSelected(String id) {
        if (!selection.remove(id)) selection.add(id);
    }

    public void selectAll() {
        finishGesture();
        selection.clear();
        for (DecorObject o : objects()) if (!o.extra().locked() && !hidden.contains(o.id())) selection.add(o.id());
    }

    /** A click in the list. Unlike one on the map it reaches locked and hidden objects. */
    public void clickInList(String id) {
        finishGesture();
        picking = null;
        if (Screen.hasControlDown() || Screen.hasShiftDown()) {
            toggleSelected(id);
            return;
        }
        selectOnly(id);
        DecorObject o = find(id);
        double[] pos = o == null ? null : DecorLayout.position(o, this::stagePos);
        if (pos != null) canvas.reveal(pos[0], pos[1]);
    }

    public void menuInList(String id, double mx, double my) {
        finishGesture();
        picking = null;
        if (!selection.contains(id)) selectOnly(id);
        openMenu(true, mx, my);
    }

    public boolean isHidden(String id) {
        return hidden.contains(id);
    }

    public void toggleHidden(String id) {
        finishGesture();
        if (!hidden.remove(id)) hidden.add(id);
        canvas.setHiddenDecor(hidden);
    }

    public void toggleLocked(String id) {
        edit(id, o -> o.withLocked(!o.extra().locked()));
    }

    /** Locks everything selected, or unlocks it when all of it is locked already. */
    private void toggleSelectionLock() {
        boolean lock = !allLocked();
        editSelected(o -> o.withLocked(lock));
    }

    private boolean allLocked() {
        for (DecorObject o : selected()) if (!o.extra().locked()) return false;
        return true;
    }

    public boolean snapping() {
        return snapping;
    }

    public void toggleSnapping() {
        snapping = !snapping;
    }

    // --- player view -------------------------------------------------------------------------

    public boolean playerView() {
        return playerUnlocks != null;
    }

    public void setPlayerView(boolean on) {
        if (on == playerView()) return;
        if (grab != Grab.NONE) cancelGesture();
        else finishGesture();
        picking = null;
        band = null;
        if (on) {
            Set<String> now = new HashSet<>();
            for (String key : allStages()) if (GraphUnlocks.isUnlocked(key)) now.add(key);
            playerUnlocks = now;
        } else {
            playerUnlocks = null;
        }
        canvas.setDecorAsPlayer(on);
        GraphUnlocks.preview(playerUnlocks);
        host.playerViewChanged();
    }

    /** Graph keys of every stage there is, on the map or not. */
    List<String> allStages() {
        List<String> out = new ArrayList<>();
        for (String id : StageManager.getStages().keySet()) out.add(StageManager.graphKey(id, false));
        for (String id : StageManager.getIndividualStages().keySet()) out.add(StageManager.graphKey(id, true));
        return out;
    }

    boolean playerHas(String key) {
        return playerUnlocks != null && playerUnlocks.contains(key);
    }

    void togglePlayerStage(String key) {
        if (playerUnlocks == null) return;
        if (!playerUnlocks.remove(key)) playerUnlocks.add(key);
        GraphUnlocks.preview(playerUnlocks);
        host.playerViewChanged();
    }

    void setPlayerStages(boolean all) {
        if (playerUnlocks == null) return;
        playerUnlocks.clear();
        if (all) playerUnlocks.addAll(allStages());
        GraphUnlocks.preview(playerUnlocks);
        host.playerViewChanged();
    }

    private DecorObject find(String id) {
        for (DecorObject o : objects()) if (o.id().equals(id)) return o;
        return null;
    }

    public PickTarget picking() {
        return picking;
    }

    public void startPick(PickTarget target) {
        if (!selected().isEmpty()) picking = target;
    }

    /** From or until which stage: the next stage clicked on the map decides. */
    private DecorVisibility.Type conditionType = DecorVisibility.Type.FROM;

    public void startConditionPick(DecorVisibility.Type type) {
        conditionType = type;
        startPick(PickTarget.CONDITION);
    }

    public boolean isGesture() {
        return grab != Grab.NONE;
    }

    int cellSize() {
        return canvas.cellSize();
    }

    /** Pinned to a stage that is not on the map, so it is drawn nowhere. */
    boolean isOrphan(DecorObject o) {
        return o.pin() != null && stagePos(o.pin()) == null;
    }

    double[] stagePos(String key) {
        StageGraphModel model = canvas.model();
        StageGraphModel.Node node = model == null ? null : model.nodes().get(key);
        if (node == null) return null;
        GraphPos p = node.pos();
        return new double[]{p.x(), p.y()};
    }

    /** The stage's name as the author sees it, or the key itself when there is no such stage. */
    String stageLabel(String key) {
        if (key == null || key.length() < 3) return "";
        String id = key.substring(2);
        var entry = key.startsWith("i:") ? StageManager.getIndividualStages().get(id) : StageManager.getStages().get(id);
        if (entry == null) return key;
        String name = entry.getDisplayName();
        return name == null || name.isEmpty() ? id : name;
    }

    // --- editing -----------------------------------------------------------------------------

    /**
     * One finished edit of one object: local, history, packet. Works on the object as it is now,
     * so a dialog or panel row opened earlier never writes back what has changed since.
     */
    public void edit(String id, UnaryOperator<DecorObject> change) {
        finishGesture();
        DecorObject current = find(id);
        if (current == null) return;
        List<DecorObject> before = objects();
        commit(before, DecorGesture.replace(before, change.apply(current)));
    }

    /** The same finished edit for everything selected: one undo step, one packet. */
    public void editSelected(UnaryOperator<DecorObject> change) {
        finishGesture();
        List<DecorObject> now = selected();
        if (now.isEmpty()) return;
        DecorGesture all = new DecorGesture(now);
        all.updateAll(change);
        List<DecorObject> before = objects();
        commit(before, all.after(before));
    }

    /** Shows a colour while its dialog is still open; nothing is saved yet. */
    void colourLive(UnaryOperator<DecorObject> change) {
        if (grab != Grab.COLOUR) {
            finishGesture();
            List<DecorObject> now = selected();
            if (now.isEmpty()) return;
            gesture = new DecorGesture(now);
            grab = Grab.COLOUR;
        }
        gesture.updateAll(change);
        setLocal(gesture.after(objects()));
    }

    void colourDone(UnaryOperator<DecorObject> change) {
        colourCancelled();
        editSelected(change);
    }

    void colourCancelled() {
        if (grab == Grab.COLOUR) cancelGesture();
    }

    private void commit(List<DecorObject> before, List<DecorObject> after) {
        if (before.equals(after)) return;
        setLocal(after);
        history.record(before, after);
        send(after);
    }

    private static void setLocal(List<DecorObject> list) {
        GraphDecorData.set(new GraphDecorData.Snapshot(list));
    }

    private static void send(List<DecorObject> list) {
        DecorPending.CLIENT.sent(list);
        ClientPacketHandler.sendToServer(SaveGraphDecorPacket.of(new GraphDecorData.Snapshot(list)));
    }

    public DecorHistory.Result undo() {
        finishGesture();
        return apply(history.undo(objects()));
    }

    public DecorHistory.Result redo() {
        finishGesture();
        return apply(history.redo(objects()));
    }

    private DecorHistory.Result apply(DecorHistory.Travel travel) {
        if (travel.result() == DecorHistory.Result.DONE) {
            setLocal(travel.list());
            send(travel.list());
            Set<String> left = new HashSet<>();
            for (DecorObject o : travel.list()) left.add(o.id());
            selection.retainAll(left);
        }
        return travel.result();
    }

    public boolean canUndo() {
        return history.canUndo() || gesture != null;
    }

    public boolean canRedo() {
        return history.canRedo();
    }

    private void add(List<DecorObject> added) {
        finishGesture();
        List<DecorObject> before = objects();
        if (before.size() + added.size() > DecorValidator.MAX_OBJECTS) {
            net.bananemdnsa.historystages.client.editor.toast.EditorToastHandler.show(
                    net.bananemdnsa.historystages.client.editor.toast.EditorToast.Level.ERROR,
                    Component.translatable("editor.historystages.graph.toast.decor_too_many.title"),
                    Component.translatable("editor.historystages.graph.toast.decor_too_many.message"));
            return;
        }
        List<DecorObject> fresh = DecorClipboard.withFreshIds(added, before);
        List<DecorObject> after = new ArrayList<>(before);
        after.addAll(fresh);
        selection.clear();
        for (DecorObject o : fresh) {
            selection.add(o.id());
            // The id may have belonged to a hidden object that was deleted.
            if (hidden.remove(o.id())) canvas.setHiddenDecor(hidden);
        }
        commit(before, after);
    }

    private void deleteSelected() {
        finishGesture();
        List<DecorObject> before = objects();
        List<DecorObject> after = new ArrayList<>(before);
        after.removeIf(o -> selection.contains(o.id()));
        selection.clear();
        commit(before, after);
    }

    private void duplicate() {
        finishGesture();
        List<DecorObject> now = selected();
        if (!now.isEmpty()) add(DecorClipboard.of(now, this::stagePos).shifted(0.5, 0.5, this::stagePos));
    }

    private void copy() {
        List<DecorObject> now = selected();
        if (!now.isEmpty()) clipboard = DecorClipboard.of(now, this::stagePos);
    }

    private void paste(double gridX, double gridY) {
        if (clipboard != null) add(clipboard.at(gridX, gridY, this::stagePos));
    }

    /** Moves the selection to the end (front) or the start (back) of the list; draw order follows. */
    private void reorder(boolean front) {
        finishGesture();
        List<DecorObject> now = selected();
        List<DecorObject> before = objects();
        List<DecorObject> after = new ArrayList<>(before);
        after.removeAll(now);
        after.addAll(front ? after.size() : 0, now);
        commit(before, after);
    }

    /** Locked objects stay where they are, and the others line up with them. */
    void align(DecorAlign how) {
        finishGesture();
        List<DecorObject> placed = new ArrayList<>();
        List<double[]> boxes = new ArrayList<>();
        for (DecorObject o : selected()) {
            double[] box = box(o);
            if (box == null) continue;
            placed.add(o);
            boxes.add(box);
        }
        if (placed.size() < 2) return;
        double[][] moves = how.moves(boxes);
        List<DecorObject> before = objects(), after = before;
        for (int i = 0; i < moves.length; i++) {
            DecorObject o = placed.get(i);
            if (!o.extra().locked()) after = DecorGesture.replace(after, o.withPos(o.x() + moves[i][0], o.y() + moves[i][1]));
        }
        commit(before, after);
    }

    public void unpinSelected() {
        editSelected(this::unpinned);
    }

    // --- geometry ----------------------------------------------------------------------------

    /** The upright box an object covers on the map, {minX, minY, maxX, maxY} in cells; null for an orphan. */
    private double[] box(DecorObject o) {
        double[] pos = DecorLayout.position(o, this::stagePos);
        return pos == null ? null : DecorLayout.bounds(pos[0], pos[1], o.w(), o.h(), o.rotation());
    }

    /** Screen centre of an object, or null for an orphan. */
    private float[] centre(DecorObject o) {
        double[] pos = DecorLayout.position(o, this::stagePos);
        if (pos == null) return null;
        return new float[]{canvas.decorScreenX(pos[0]), canvas.decorScreenY(pos[1])};
    }

    /** The point in the object's own frame: origin at its centre, axes turned with it. */
    private static double[] local(DecorObject o, float[] c, double mx, double my) {
        double rad = Math.toRadians(-o.rotation());
        double dx = mx - c[0], dy = my - c[1];
        return new double[]{dx * Math.cos(rad) - dy * Math.sin(rad), dx * Math.sin(rad) + dy * Math.cos(rad)};
    }

    private float[] toScreen(DecorObject o, float[] c, double lx, double ly) {
        double rad = Math.toRadians(o.rotation());
        return new float[]{(float) (c[0] + lx * Math.cos(rad) - ly * Math.sin(rad)),
                (float) (c[1] + lx * Math.sin(rad) + ly * Math.cos(rad))};
    }

    /** Topmost object under the point: the upper layer first, later entries above earlier ones. */
    private DecorObject objectAt(double mx, double my) {
        List<DecorObject> list = objects();
        for (DecorObject.Layer layer : new DecorObject.Layer[]{DecorObject.Layer.ABOVE_LINES, DecorObject.Layer.BELOW_LINES}) {
            for (int i = list.size() - 1; i >= 0; i--) {
                DecorObject o = list.get(i);
                if (o.layer() != layer || o.extra().locked() || hidden.contains(o.id())) continue;
                float[] c = centre(o);
                if (c == null) continue;
                double[] l = local(o, c, mx, my);
                double hw = o.w() * canvas.cellPx() / 2, hh = o.h() * canvas.cellPx() / 2;
                if (Math.abs(l[0]) <= hw && Math.abs(l[1]) <= hh) return o;
            }
        }
        return null;
    }

    // --- input -------------------------------------------------------------------------------

    public boolean mouseClicked(double mx, double my, int button) {
        if (isGesture() || band != null) return true; // a second button during a drag
        finishGesture();
        emptyPress = false;
        // The minimap lies over the decoration, so a click on it is the minimap's.
        if (!canvas.within(mx, my) || canvas.isOverMinimap(mx, my)) return false;
        pressX = mx;
        pressY = my;
        if (playerView()) {
            emptyPress = button == 0;
            return button == 1;
        }
        if (picking != null) {
            if (button == 0) finishPick(canvas.nodeAt(mx, my));
            else picking = null;
            return true;
        }
        DecorObject sel = single();
        if (button == 0 && sel != null && !sel.extra().locked() && !hidden.contains(sel.id()) && grabHandle(sel, mx, my)) return true;
        DecorObject hit = objectAt(mx, my);
        if (button == 1) {
            if (hit != null && !selection.contains(hit.id())) selectOnly(hit.id());
            openMenu(hit != null, mx, my);
            return true;
        }
        if (button != 0) return false;
        if (Screen.hasShiftDown() || Screen.hasControlDown()) {
            lastClicked = null;
            if (hit != null) toggleSelected(hit.id());
            else band = new double[]{mx, my, mx, my};
            return true;
        }
        if (hit == null) {
            emptyPress = true;
            return false; // the canvas pans
        }
        long now = System.currentTimeMillis();
        boolean twice = hit.id().equals(lastClicked) && now - lastClickAt < DOUBLE_CLICK_MS;
        lastClicked = twice ? null : hit.id();
        lastClickAt = now;
        if (!selection.contains(hit.id())) selectOnly(hit.id());
        if (twice) {
            selectOnly(hit.id());
            editMain(hit);
            return true;
        }
        List<DecorObject> group = new ArrayList<>();
        group.add(hit);
        for (DecorObject o : selected()) if (o != hit && !o.extra().locked()) group.add(o);
        beginGesture(Grab.MOVE, group, mx, my);
        collectSnapLines(group);
        return true;
    }

    /** Centres of the stages, centres and edges of the decoration that stays where it is. */
    private void collectSnapLines(List<DecorObject> dragged) {
        Set<String> ids = new HashSet<>();
        for (DecorObject o : dragged) ids.add(o.id());
        Set<Double> xs = new HashSet<>(), ys = new HashSet<>();
        if (canvas.model() != null) {
            for (StageGraphModel.Node node : canvas.model().nodes().values()) {
                xs.add((double) node.pos().x());
                ys.add((double) node.pos().y());
            }
        }
        for (DecorObject o : objects()) {
            // A locked backdrop is not something to line up with; its edges would only be in the way.
            if (ids.contains(o.id()) || o.extra().locked() || hidden.contains(o.id())) continue;
            double[] b = box(o);
            if (b == null) continue;
            xs.addAll(List.of(b[0], (b[0] + b[2]) / 2, b[2]));
            ys.addAll(List.of(b[1], (b[1] + b[3]) / 2, b[3]));
        }
        snapX = xs.stream().mapToDouble(Double::doubleValue).toArray();
        snapY = ys.stream().mapToDouble(Double::doubleValue).toArray();
    }

    private static boolean snapNow() {
        return snapping && !Screen.hasAltDown();
    }

    private boolean grabHandle(DecorObject o, double mx, double my) {
        float[] c = centre(o);
        if (c == null) return false;
        double hw = o.w() * canvas.cellPx() / 2, hh = o.h() * canvas.cellPx() / 2;
        float[] rot = toScreen(o, c, 0, -hh - ROTATE_ARM);
        if (near(rot, mx, my)) {
            beginGesture(Grab.ROTATE, List.of(o), mx, my);
            return true;
        }
        for (int hx = -1; hx <= 1; hx++) {
            for (int hy = -1; hy <= 1; hy++) {
                if (hx == 0 && hy == 0) continue;
                if (near(toScreen(o, c, hx * hw, hy * hh), mx, my)) {
                    handleX = hx;
                    handleY = hy;
                    beginGesture(Grab.RESIZE, List.of(o), mx, my);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean near(float[] p, double mx, double my) {
        return Math.abs(p[0] - mx) <= HANDLE_REACH && Math.abs(p[1] - my) <= HANDLE_REACH;
    }

    private void beginGesture(Grab kind, List<DecorObject> group, double mx, double my) {
        grab = kind;
        gesture = new DecorGesture(group);
        moved = false;
        pressX = mx;
        pressY = my;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        if (band != null && button == 0) {
            band[2] = mx;
            band[3] = my;
            return true;
        }
        if (emptyPress && far(mx, my)) emptyPress = false;
        if (grab == Grab.NONE || button != 0) return false;
        // Without this a mere click would already pull the object onto the grid.
        if (!moved && !far(mx, my)) return true;
        moved = true;
        DecorObject o = gesture.origin();
        switch (grab) {
            case MOVE -> move(o, (mx - pressX) / canvas.cellPx(), (my - pressY) / canvas.cellPx());
            case ROTATE -> gesture.update(rotated(o, mx, my));
            case RESIZE -> gesture.update(resized(o, mx, my));
            default -> { }
        }
        setLocal(gesture.after(objects()));
        return true;
    }

    private boolean far(double mx, double my) {
        return Math.hypot(mx - pressX, my - pressY) > CLICK_SLOP;
    }

    /** The grabbed object does the snapping; everything else moves by the same distance. */
    private void move(DecorObject lead, double dx, double dy) {
        guideX = guideY = Double.NaN;
        double[] b = box(lead);
        if (b != null && snapNow()) {
            double x = (b[0] + b[2]) / 2, y = (b[1] + b[3]) / 2;
            DecorSnap.Result r = DecorSnap.move(x + dx, y + dy, (b[2] - b[0]) / 2, (b[3] - b[1]) / 2,
                    snapX, snapY, SNAP_REACH / canvas.cellPx());
            dx = r.x() - x;
            dy = r.y() - y;
            guideX = r.guideX();
            guideY = r.guideY();
        }
        double mx = dx, my = dy;
        gesture.updateAll(o -> o.withPos(o.x() + mx, o.y() + my));
    }

    private DecorObject rotated(DecorObject o, double mx, double my) {
        float[] c = centre(o);
        if (c == null) return o;
        double deg = Math.toDegrees(Math.atan2(my - c[1], mx - c[0])) + 90;
        if (Screen.hasShiftDown()) deg = Math.round(deg / 15.0) * 15.0;
        deg %= 360;
        return o.withRotation(deg < 0 ? deg + 360 : deg);
    }

    private DecorObject resized(DecorObject o, double mx, double my) {
        float[] c = centre(o);
        if (c == null) return o;
        double cell = canvas.cellPx();
        double[] l = local(o, c, mx, my);
        boolean shape = switch (o.kind()) {
            case ITEM, ENTITY -> true;
            // Shift does the other thing for once.
            case IMAGE -> o.extra().freeSize() == Screen.hasShiftDown();
            case TEXT -> false;
        };
        return DecorResize.apply(o, handleX, handleY, l[0] / cell, l[1] / cell, shape, snapNow() ? DecorSnap.GRID : 0);
    }

    /** @return false also after a press on empty map, whose release belongs to the canvas */
    public boolean mouseReleased(double mx, double my, int button) {
        if (button != 0) return false;
        if (band != null) {
            selectInBand();
            band = null;
            return true;
        }
        if (emptyPress) {
            emptyPress = false;
            if (playerView()) {
                String stage = canvas.nodeAt(mx, my);
                if (stage != null) togglePlayerStage(stage);
            } else {
                selection.clear();
            }
            return false;
        }
        if (grab == Grab.NONE) return false;
        // A plain click on one of several selected objects means that one.
        if (grab == Grab.MOVE && !moved) selectOnly(gesture.origin().id());
        finishGesture();
        return true;
    }

    private void selectInBand() {
        double x0 = Math.min(band[0], band[2]), x1 = Math.max(band[0], band[2]);
        double y0 = Math.min(band[1], band[3]), y1 = Math.max(band[1], band[3]);
        for (DecorObject o : objects()) {
            if (o.extra().locked() || hidden.contains(o.id())) continue;
            float[] c = centre(o);
            if (c != null && c[0] >= x0 && c[0] <= x1 && c[1] >= y0 && c[1] <= y1) selection.add(o.id());
        }
    }

    /** Once a frame, before the map is drawn. */
    public void tick() {
        if (gesture == null) return;
        if (grab == Grab.NONE && System.currentTimeMillis() - nudgedAt > NUDGE_IDLE_MS) {
            finishGesture();
            return;
        }
        // A sync may have put the object back while it is still being moved.
        List<DecorObject> wanted = gesture.after(objects());
        if (!wanted.equals(objects())) setLocal(wanted);
    }

    /** Leaving the mode or the screen: a drag is dropped, arrow-key steps are kept. */
    public void leave() {
        if (isGesture()) cancelGesture();
        else finishGesture();
        picking = null;
        band = null;
        emptyPress = false;
        setPlayerView(false);
    }

    private void finishGesture() {
        if (gesture == null) return;
        List<DecorObject> before = gesture.before(objects());
        List<DecorObject> after = gesture.after(objects());
        endGesture();
        commit(before, after);
    }

    private void cancelGesture() {
        if (gesture != null) setLocal(gesture.before(objects()));
        endGesture();
    }

    private void endGesture() {
        grab = Grab.NONE;
        gesture = null;
        guideX = guideY = Double.NaN;
    }

    public boolean keyPressed(int key) {
        if (isGesture()) {
            // Until the button is up only Esc means anything, and it takes the drag back.
            if (key != GLFW.GLFW_KEY_ESCAPE) return false;
            cancelGesture();
            return true;
        }
        if (playerView()) {
            if (key != GLFW.GLFW_KEY_ESCAPE) return false;
            setPlayerView(false);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && (band != null || picking != null || !selection.isEmpty())) {
            if (band != null) band = null;
            else if (picking != null) picking = null;
            else selection.clear();
            return true;
        }
        boolean ctrl = Screen.hasControlDown();
        if (ctrl && key == GLFW.GLFW_KEY_V && clipboard != null) {
            boolean onMap = canvas.within(mouseX, mouseY) && !canvas.isOverMinimap(mouseX, mouseY);
            double[] at = onMap ? new double[]{canvas.decorGridX(mouseX), canvas.decorGridY(mouseY)} : canvas.viewCentre();
            paste(at[0], at[1]);
            return true;
        }
        List<DecorObject> sel = selected();
        if (sel.isEmpty()) return false;
        if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) {
            deleteSelected();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_D) {
            duplicate();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_C) {
            copy();
            return true;
        }
        if (!ctrl && key == GLFW.GLFW_KEY_L) {
            toggleSelectionLock();
            return true;
        }
        double step = Screen.hasShiftDown() ? 1.0 : NUDGE;
        double dx = key == GLFW.GLFW_KEY_LEFT ? -step : key == GLFW.GLFW_KEY_RIGHT ? step : 0;
        double dy = key == GLFW.GLFW_KEY_UP ? -step : key == GLFW.GLFW_KEY_DOWN ? step : 0;
        if (dx != 0 || dy != 0) {
            List<DecorObject> free = sel.stream().filter(o -> !o.extra().locked()).toList();
            if (free.isEmpty()) return true;
            if (gesture == null || !gesture.ids().equals(free.stream().map(DecorObject::id).toList())) {
                finishGesture();
                gesture = new DecorGesture(free);
            }
            gesture.advance(o -> o.withPos(o.x() + dx, o.y() + dy));
            nudgedAt = System.currentTimeMillis();
            setLocal(gesture.after(objects()));
            return true;
        }
        return false;
    }

    private void finishPick(String stageKey) {
        PickTarget target = picking;
        picking = null;
        if (stageKey == null) return;
        if (target == PickTarget.PIN) {
            double[] stage = stagePos(stageKey);
            if (stage == null) return;
            editSelected(cur -> DecorLayout.pinKeepingPlace(unpinned(cur), stageKey, stage));
        } else {
            editSelected(cur -> cur.withVisibility(new DecorVisibility(conditionType, stageKey)));
        }
    }

    /** An orphan has no stage to measure from; it keeps its offset as an absolute position. */
    DecorObject unpinned(DecorObject o) {
        if (o.pin() == null) return o;
        double[] stage = stagePos(o.pin());
        return stage == null ? o.withPin(null) : DecorLayout.unpinKeepingPlace(o, stage);
    }

    // --- menus and adding --------------------------------------------------------------------

    /** The four kinds of decoration, to be put at a grid position; null for the middle of the view. */
    void addKind(DecorObject.Kind kind, double[] at) {
        double[] p = at == null ? canvas.viewCentre() : at;
        switch (kind) {
            case IMAGE -> host.openTexturePicker(tex -> {
                double shape = shapeOf(tex);
                add(List.of(DecorObject.image("", p[0], p[1], shape >= 1 ? 4 : 4 * shape, shape >= 1 ? 4 / shape : 4, tex)));
            });
            case TEXT -> host.openTextDialog("", text -> {
                if (textFits(text)) add(List.of(DecorObject.text("", p[0], p[1], 6, 2, text)));
            });
            case ITEM -> host.openItemPicker(id -> add(List.of(DecorObject.icon("", kind, p[0], p[1], 1, id))));
            case ENTITY -> host.openCreaturePicker(id -> add(List.of(DecorObject.icon("", kind, p[0], p[1], 2, id))));
        }
    }

    /** Width over height of a picture file, one frame of it if it is animated; 1 when it is not there. */
    static double shapeOf(String texture) {
        TextureSizes.Size size = TextureSizes.get(texture);
        if (size == null) return 1;
        double shape = (double) size.width() * Math.max(1, AuraTextures.get(texture).frameCount()) / size.height();
        return Math.max(0.05, Math.min(20, shape));
    }

    static boolean isInOwnShape(DecorObject o) {
        return TextureSizes.get(o.texture()) == null || Math.abs(o.w() / o.h() / shapeOf(o.texture()) - 1) < 0.02;
    }

    /** The object with the picture's own shape, at the width it has. */
    static DecorObject inOwnShape(DecorObject o) {
        if (isInOwnShape(o)) return o;
        double shape = shapeOf(o.texture());
        double w = Math.min(o.w(), DecorValidator.MAX_SIZE * Math.min(1, shape));
        return o.withSize(Math.max(DecorValidator.MIN_SIZE, w), Math.max(DecorValidator.MIN_SIZE, w / shape));
    }

    /** A new picture brings its own shape, unless the old one had been stretched on purpose. */
    private static DecorObject withPicture(DecorObject o, String texture) {
        boolean ownShape = !o.extra().freeSize() && isInOwnShape(o);
        DecorObject out = o.withTexture(texture);
        return ownShape ? inOwnShape(out) : out;
    }

    private void openMenu(boolean onObject, double mx, double my) {
        ContextMenu menu = new ContextMenu();
        double[] at = {canvas.decorGridX(mx), canvas.decorGridY(my)};
        List<DecorObject> sel = selected();
        if (!onObject || sel.isEmpty()) {
            menu.addEntry(t("add.image"), () -> addKind(DecorObject.Kind.IMAGE, at));
            menu.addEntry(t("add.text"), () -> addKind(DecorObject.Kind.TEXT, at));
            menu.addEntry(t("add.item"), () -> addKind(DecorObject.Kind.ITEM, at));
            menu.addEntry(t("add.creature"), () -> addKind(DecorObject.Kind.ENTITY, at));
            if (clipboard != null) {
                menu.addSeparator();
                menu.addEntry(t("paste"), () -> paste(at[0], at[1]));
            }
        } else {
            if (sel.size() == 1) menu.addEntry(t("edit"), () -> editMain(sel.get(0)));
            menu.addEntry(t("duplicate"), this::duplicate);
            menu.addEntry(t("copy"), this::copy);
            menu.addSeparator();
            menu.addEntry(t("front"), () -> reorder(true));
            menu.addEntry(t("back"), () -> reorder(false));
            boolean raise = sel.stream().anyMatch(o -> o.layer() == DecorObject.Layer.BELOW_LINES);
            menu.addEntry(t(raise ? "layer.to_above" : "layer.to_below"), () -> editSelected(cur ->
                    cur.withLayer(raise ? DecorObject.Layer.ABOVE_LINES : DecorObject.Layer.BELOW_LINES)));
            menu.addSeparator();
            menu.addEntry(t(allLocked() ? "unlock" : "lock"), this::toggleSelectionLock);
            if (sel.stream().anyMatch(o -> o.pin() == null)) menu.addEntry(t("pin"), () -> startPick(PickTarget.PIN));
            else menu.addEntry(t("unpin"), this::unpinSelected);
            menu.addSeparator();
            menu.addDangerEntry(t("delete"), this::deleteSelected);
        }
        host.showContextMenu(menu, (int) mx, (int) my);
    }

    /** What "Edit" opens: the one thing that makes the object what it is. */
    public void editMain(DecorObject o) {
        switch (o.kind()) {
            case IMAGE -> host.openTexturePicker(tex -> edit(o.id(), cur -> withPicture(cur, tex)));
            case TEXT -> host.openTextDialog(o.text(), text -> {
                if (textFits(text)) edit(o.id(), cur -> cur.withText(text));
            });
            case ITEM -> host.openItemPicker(id -> edit(o.id(), cur -> cur.withIconId(id)));
            case ENTITY -> host.openCreaturePicker(id -> edit(o.id(), cur -> cur.withIconId(id)));
        }
    }

    /** Over-long text would be dropped by the server with the whole object; say so instead. */
    private static boolean textFits(String text) {
        if (text.length() <= DecorValidator.MAX_TEXT) return true;
        net.bananemdnsa.historystages.client.editor.toast.EditorToastHandler.show(
                net.bananemdnsa.historystages.client.editor.toast.EditorToast.Level.ERROR,
                Component.translatable("editor.historystages.graph.decor.toast.text_too_long.title"),
                Component.translatable("editor.historystages.graph.decor.toast.text_too_long.message",
                        text.length(), DecorValidator.MAX_TEXT));
        return false;
    }

    Host host() {
        return host;
    }

    private static String t(String key) {
        return Component.translatable("editor.historystages.graph.decor." + key).getString();
    }

    // --- overlay -----------------------------------------------------------------------------

    /** Selection frame, handles and the pick hint, over the map. */
    public void renderOverlay(GuiGraphics g, Font font, int mx, int my) {
        mouseX = mx;
        mouseY = my;
        if (playerView()) {
            hint(g, font, "player.hint");
            return;
        }
        List<DecorObject> sel = selected();
        canvas.enableMapScissor(g);
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        for (DecorObject o : sel) if (!hidden.contains(o.id())) frame(g, o, sel.size() == 1);
        if (!Double.isNaN(guideX)) {
            float x = canvas.decorScreenX(guideX);
            g.fill(Math.round(x), 0, Math.round(x) + 1, g.guiHeight(), GUIDE);
        }
        if (!Double.isNaN(guideY)) {
            float y = canvas.decorScreenY(guideY);
            g.fill(0, Math.round(y), g.guiWidth(), Math.round(y) + 1, GUIDE);
        }
        if (band != null) {
            int x0 = (int) Math.min(band[0], band[2]), x1 = (int) Math.max(band[0], band[2]);
            int y0 = (int) Math.min(band[1], band[3]), y1 = (int) Math.max(band[1], band[3]);
            g.fill(x0, y0, x1, y1, BAND_FILL);
            g.renderOutline(x0, y0, x1 - x0, y1 - y0, SELECT);
        }
        g.pose().popPose();
        g.disableScissor();
        if (picking != null) hint(g, font, "pick.hint");
    }

    private void frame(GuiGraphics g, DecorObject o, boolean alone) {
        float[] c = centre(o);
        if (c == null) return;
        boolean locked = o.extra().locked();
        int color = locked ? SELECT_LOCKED : SELECT;
        double hw = o.w() * canvas.cellPx() / 2, hh = o.h() * canvas.cellPx() / 2;
        float[][] corners = {toScreen(o, c, -hw, -hh), toScreen(o, c, hw, -hh),
                toScreen(o, c, hw, hh), toScreen(o, c, -hw, hh)};
        for (int i = 0; i < 4; i++) line(g, corners[i], corners[(i + 1) % 4], color);
        if (alone && !locked) {
            float[] knob = toScreen(o, c, 0, -hh - ROTATE_ARM);
            line(g, toScreen(o, c, 0, -hh), knob, color);
            box(g, knob, HANDLE + 1, SELECT);
            for (int hx = -1; hx <= 1; hx++) {
                for (int hy = -1; hy <= 1; hy++) {
                    if (hx != 0 || hy != 0) box(g, toScreen(o, c, hx * hw, hy * hh), HANDLE, 0xFFFFFFFF);
                }
            }
        }
        double[] stage = o.pin() == null ? null : stagePos(o.pin());
        if (stage != null) line(g, new float[]{canvas.decorScreenX(stage[0]), canvas.decorScreenY(stage[1])}, c, color);
    }

    /** One line of text at the top of the map. */
    private void hint(GuiGraphics g, Font font, String key) {
        String text = t(key);
        int w = font.width(text) + 12;
        int x = canvas.decorHintX() - w / 2, y = canvas.decorHintY();
        canvas.enableMapScissor(g);
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        g.fill(x, y, x + w, y + 14, 0xE0101014);
        g.renderOutline(x, y, w, 14, SELECT);
        g.drawString(font, text, x + 6, y + 3, 0xFFFFFFFF, false);
        g.pose().popPose();
        g.disableScissor();
    }

    /** A one-pixel line as a single turned quad, so its length costs nothing. */
    private static void line(GuiGraphics g, float[] a, float[] b, int color) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        g.pose().pushPose();
        g.pose().translate(a[0], a[1], 0);
        g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        g.pose().translate(0, -0.5f, 0);
        g.fill(0, 0, (int) Math.ceil(Math.hypot(dx, dy)), 1, color);
        g.pose().popPose();
    }

    private static void box(GuiGraphics g, float[] p, int r, int color) {
        int x = Math.round(p[0]), y = Math.round(p[1]);
        g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, 0xFF000000);
        g.fill(x - r, y - r, x + r, y + r, color);
    }
}
