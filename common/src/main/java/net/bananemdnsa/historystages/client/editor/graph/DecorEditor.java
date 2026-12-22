package net.bananemdnsa.historystages.client.editor.graph;

import com.mojang.math.Axis;
import net.bananemdnsa.historystages.client.ClientPacketHandler;
import net.bananemdnsa.historystages.client.editor.widget.ContextMenu;
import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.decor.DecorGesture;
import net.bananemdnsa.historystages.data.graph.decor.DecorHistory;
import net.bananemdnsa.historystages.data.graph.decor.DecorLayout;
import net.bananemdnsa.historystages.data.graph.decor.DecorObject;
import net.bananemdnsa.historystages.data.graph.decor.DecorPending;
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
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * The decoration mode of the graph editor: selecting, dragging, resizing and turning decoration
 * objects, their context menus, and the stage pick used for pinning and conditions.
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

        void openColorDialog(Component title, String current, String defaultValue, Consumer<String> onDone);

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

    /** Copy and paste across openings of the graph. */
    private static DecorObject clipboard;

    private final GraphCanvas canvas;
    private final Host host;
    private final DecorHistory history = DecorHistory.CLIENT;

    private String selectedId;
    private PickTarget picking;

    // Drag state. A gesture without a grab is a run of arrow keys that has not been saved yet.
    private enum Grab { NONE, MOVE, RESIZE, ROTATE }

    private Grab grab = Grab.NONE;
    private int handleX, handleY;
    private double pressX, pressY;
    private DecorGesture gesture;
    private long nudgedAt;

    public DecorEditor(GraphCanvas canvas, Host host) {
        this.canvas = canvas;
        this.host = host;
    }

    // --- state -------------------------------------------------------------------------------

    public List<DecorObject> objects() {
        return GraphDecorData.get().objects();
    }

    public DecorObject selected() {
        return selectedId == null ? null : find(selectedId);
    }

    private DecorObject find(String id) {
        for (DecorObject o : objects()) if (o.id().equals(id)) return o;
        return null;
    }

    public PickTarget picking() {
        return picking;
    }

    public void startPick(PickTarget target) {
        if (selected() != null) picking = target;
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

    /** Objects pinned to a stage the map does not have. */
    public List<DecorObject> orphans() {
        List<DecorObject> out = new ArrayList<>();
        for (DecorObject o : objects()) if (o.pin() != null && stagePos(o.pin()) == null) out.add(o);
        return out;
    }

    double[] stagePos(String key) {
        StageGraphModel model = canvas.model();
        StageGraphModel.Node node = model == null ? null : model.nodes().get(key);
        if (node == null) return null;
        GraphPos p = node.pos();
        return new double[]{p.x(), p.y()};
    }

    /** The map's label for a stage key, or the key itself when the map does not know it. */
    String stageLabel(String key) {
        StageGraphModel model = canvas.model();
        StageGraphModel.Node node = model == null ? null : model.nodes().get(key);
        if (node == null) return key;
        return node.label() == null || node.label().isEmpty() ? node.stageId() : node.label();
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

    private void commit(List<DecorObject> before, List<DecorObject> after) {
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
            if (selected() == null) selectedId = null;
        }
        return travel.result();
    }

    public boolean canUndo() {
        return history.canUndo() || gesture != null;
    }

    public boolean canRedo() {
        return history.canRedo();
    }

    private void add(DecorObject o) {
        finishGesture();
        List<DecorObject> before = objects();
        if (before.size() >= DecorValidator.MAX_OBJECTS) {
            net.bananemdnsa.historystages.client.editor.toast.EditorToastHandler.show(
                    net.bananemdnsa.historystages.client.editor.toast.EditorToast.Level.ERROR,
                    Component.translatable("editor.historystages.graph.toast.decor_too_many.title"),
                    Component.translatable("editor.historystages.graph.toast.decor_too_many.message"));
            return;
        }
        List<DecorObject> after = new ArrayList<>(before);
        after.add(o);
        commit(before, after);
        selectedId = o.id();
    }

    public void delete(String id) {
        finishGesture();
        List<DecorObject> before = objects();
        List<DecorObject> after = new ArrayList<>(before);
        after.removeIf(o -> o.id().equals(id));
        commit(before, after);
        if (id.equals(selectedId)) selectedId = null;
    }

    private void duplicate(DecorObject o) {
        add(o.withId(freshId()).withPos(o.x() + 0.5, o.y() + 0.5));
    }

    /** Moves an object to the end (front) or the start (back) of the list; draw order follows. */
    private void reorder(String id, boolean front) {
        finishGesture();
        DecorObject o = find(id);
        if (o == null) return;
        List<DecorObject> before = objects();
        List<DecorObject> after = new ArrayList<>(before);
        after.removeIf(x -> x.id().equals(o.id()));
        if (front) after.add(o);
        else after.add(0, o);
        commit(before, after);
    }

    public void unpin(DecorObject o) {
        edit(o.id(), this::unpinned);
    }

    private String freshId() {
        int n = 1;
        for (DecorObject o : objects()) {
            if (o.id().startsWith("d")) {
                try {
                    n = Math.max(n, Integer.parseInt(o.id().substring(1)) + 1);
                } catch (NumberFormatException ignored) {
                    // a hand-written id; it simply does not take part in the numbering
                }
            }
        }
        return "d" + n;
    }

    // --- geometry ----------------------------------------------------------------------------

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
                if (o.layer() != layer) continue;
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
        if (isGesture()) return true; // a second button during a drag
        finishGesture();
        if (!canvas.within(mx, my)) return false;
        if (picking != null) {
            if (button == 0) finishPick(canvas.nodeAt(mx, my));
            else picking = null;
            return true;
        }
        DecorObject sel = selected();
        if (button == 0 && sel != null && grabHandle(sel, mx, my)) return true;
        DecorObject hit = objectAt(mx, my);
        if (button == 1) {
            if (hit != null) selectedId = hit.id();
            openMenu(hit, mx, my);
            return true;
        }
        if (button != 0) return false;
        if (hit == null) {
            selectedId = null;
            return false; // the canvas pans
        }
        selectedId = hit.id();
        beginGesture(Grab.MOVE, hit, mx, my);
        return true;
    }

    private boolean grabHandle(DecorObject o, double mx, double my) {
        float[] c = centre(o);
        if (c == null) return false;
        double hw = o.w() * canvas.cellPx() / 2, hh = o.h() * canvas.cellPx() / 2;
        float[] rot = toScreen(o, c, 0, -hh - ROTATE_ARM);
        if (near(rot, mx, my)) {
            beginGesture(Grab.ROTATE, o, mx, my);
            return true;
        }
        for (int hx = -1; hx <= 1; hx++) {
            for (int hy = -1; hy <= 1; hy++) {
                if (hx == 0 && hy == 0) continue;
                if (near(toScreen(o, c, hx * hw, hy * hh), mx, my)) {
                    handleX = hx;
                    handleY = hy;
                    beginGesture(Grab.RESIZE, o, mx, my);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean near(float[] p, double mx, double my) {
        return Math.abs(p[0] - mx) <= HANDLE_REACH && Math.abs(p[1] - my) <= HANDLE_REACH;
    }

    private void beginGesture(Grab kind, DecorObject o, double mx, double my) {
        grab = kind;
        gesture = new DecorGesture(o);
        pressX = mx;
        pressY = my;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        if (grab == Grab.NONE || button != 0) return false;
        DecorObject o = gesture.origin();
        gesture.update(switch (grab) {
            case MOVE -> o.withPos(o.x() + (mx - pressX) / canvas.cellPx(), o.y() + (my - pressY) / canvas.cellPx());
            case ROTATE -> rotated(o, mx, my);
            case RESIZE -> resized(o, mx, my);
            case NONE -> o;
        });
        setLocal(gesture.after(objects()));
        return true;
    }

    private DecorObject rotated(DecorObject o, double mx, double my) {
        float[] c = centre(o);
        if (c == null) return o;
        double deg = Math.toDegrees(Math.atan2(my - c[1], mx - c[0])) + 90;
        if (Screen.hasShiftDown()) deg = Math.round(deg / 15.0) * 15.0;
        deg %= 360;
        return o.withRotation(deg < 0 ? deg + 360 : deg);
    }

    /**
     * The grabbed handle follows the mouse while the opposite side stays put, worked out in the
     * object's own turned frame. Icons stay square.
     */
    private DecorObject resized(DecorObject o, double mx, double my) {
        float[] c = centre(o);
        if (c == null) return o;
        double cell = canvas.cellPx();
        double[] l = local(o, c, mx, my);
        double hw = o.w() * cell / 2, hh = o.h() * cell / 2;
        double cx = 0, cy = 0, w = o.w() * cell, h = o.h() * cell;
        if (handleX != 0) {
            double fixed = -handleX * hw;
            w = Math.abs(l[0] - fixed);
            cx = (l[0] + fixed) / 2;
        }
        if (handleY != 0) {
            double fixed = -handleY * hh;
            h = Math.abs(l[1] - fixed);
            cy = (l[1] + fixed) / 2;
        }
        boolean icon = o.kind() == DecorObject.Kind.ITEM || o.kind() == DecorObject.Kind.ENTITY;
        double gw = clampSize(w / cell, icon), gh = clampSize(h / cell, icon);
        if (icon) {
            double side = handleX == 0 ? gh : handleY == 0 ? gw : Math.max(gw, gh);
            gw = gh = side;
            // The centre moves by half the growth along each grabbed axis.
            cx = handleX * (side * cell / 2 - hw);
            cy = handleY * (side * cell / 2 - hh);
        }
        double rad = Math.toRadians(o.rotation());
        double dxs = cx * Math.cos(rad) - cy * Math.sin(rad), dys = cx * Math.sin(rad) + cy * Math.cos(rad);
        return o.withSize(gw, gh).withPos(o.x() + dxs / cell, o.y() + dys / cell);
    }

    /** The handle simply stops at the size range, the way a window edge stops at its minimum. */
    private static double clampSize(double v, boolean icon) {
        return Math.max(DecorValidator.MIN_SIZE, Math.min(icon ? DecorValidator.MAX_SIZE / 5 : DecorValidator.MAX_SIZE, v));
    }

    public boolean mouseReleased(int button) {
        if (grab == Grab.NONE || button != 0) return false;
        finishGesture();
        return true;
    }

    /** Once a frame, before the map is drawn. */
    public void tick() {
        if (gesture == null) return;
        if (grab == Grab.NONE && System.currentTimeMillis() - nudgedAt > NUDGE_IDLE_MS) {
            finishGesture();
            return;
        }
        // A sync may have put the object back while it is still being moved.
        DecorObject now = find(gesture.live().id());
        if (now != null && !now.equals(gesture.live())) setLocal(gesture.after(objects()));
    }

    /** Leaving the mode or the screen: a drag is dropped, arrow-key steps are kept. */
    public void leave() {
        if (isGesture()) cancelGesture();
        else finishGesture();
        picking = null;
    }

    private void finishGesture() {
        if (gesture == null) return;
        List<DecorObject> before = gesture.before(objects());
        List<DecorObject> after = gesture.after(objects());
        grab = Grab.NONE;
        gesture = null;
        if (!before.equals(after)) commit(before, after);
    }

    private void cancelGesture() {
        if (gesture != null) setLocal(gesture.before(objects()));
        grab = Grab.NONE;
        gesture = null;
    }

    public boolean keyPressed(int key) {
        if (isGesture()) {
            // Until the button is up only Esc means anything, and it takes the drag back.
            if (key != GLFW.GLFW_KEY_ESCAPE) return false;
            cancelGesture();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && (picking != null || selectedId != null)) {
            if (picking != null) picking = null;
            else selectedId = null;
            return true;
        }
        DecorObject sel = selected();
        boolean ctrl = Screen.hasControlDown();
        if (ctrl && key == GLFW.GLFW_KEY_V && clipboard != null) {
            add(clipboard.withId(freshId()).withPos(clipboard.x() + 0.5, clipboard.y() + 0.5));
            return true;
        }
        if (sel == null) return false;
        if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) {
            delete(sel.id());
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_D) {
            duplicate(sel);
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_C) {
            clipboard = sel;
            return true;
        }
        double step = Screen.hasShiftDown() ? 1.0 : NUDGE;
        double dx = key == GLFW.GLFW_KEY_LEFT ? -step : key == GLFW.GLFW_KEY_RIGHT ? step : 0;
        double dy = key == GLFW.GLFW_KEY_UP ? -step : key == GLFW.GLFW_KEY_DOWN ? step : 0;
        if (dx != 0 || dy != 0) {
            if (gesture == null || !gesture.live().id().equals(sel.id())) {
                finishGesture();
                gesture = new DecorGesture(sel);
            }
            DecorObject from = gesture.live();
            gesture.update(from.withPos(from.x() + dx, from.y() + dy));
            nudgedAt = System.currentTimeMillis();
            setLocal(gesture.after(objects()));
            return true;
        }
        return false;
    }

    private void finishPick(String stageKey) {
        PickTarget target = picking;
        picking = null;
        DecorObject o = selected();
        if (o == null || stageKey == null) return;
        if (target == PickTarget.PIN) {
            double[] stage = stagePos(stageKey);
            if (stage == null) return;
            edit(o.id(), cur -> DecorLayout.pinKeepingPlace(unpinned(cur), stageKey, stage));
        } else {
            edit(o.id(), cur -> cur.withVisibility(new DecorVisibility(conditionType, stageKey)));
        }
    }

    /** An orphan has no stage to measure from; it keeps its offset as an absolute position. */
    private DecorObject unpinned(DecorObject o) {
        if (o.pin() == null) return o;
        double[] stage = stagePos(o.pin());
        return stage == null ? o.withPin(null) : DecorLayout.unpinKeepingPlace(o, stage);
    }

    // --- menus and adding --------------------------------------------------------------------

    private void openMenu(DecorObject hit, double mx, double my) {
        ContextMenu menu = new ContextMenu();
        double gx = canvas.decorGridX(mx), gy = canvas.decorGridY(my);
        if (hit == null) {
            menu.addEntry(t("add.image"), () -> host.openTexturePicker(tex ->
                    add(DecorObject.image(freshId(), gx, gy, 2, 2, tex))));
            menu.addEntry(t("add.text"), () -> host.openTextDialog("", text -> {
                if (textFits(text)) add(DecorObject.text(freshId(), gx, gy, 6, 2, text));
            }));
            menu.addEntry(t("add.item"), () -> host.openItemPicker(id ->
                    add(DecorObject.icon(freshId(), DecorObject.Kind.ITEM, gx, gy, 1, id))));
            menu.addEntry(t("add.creature"), () -> host.openCreaturePicker(id ->
                    add(DecorObject.icon(freshId(), DecorObject.Kind.ENTITY, gx, gy, 2, id))));
            if (clipboard != null) {
                menu.addSeparator();
                // A pasted copy lands under the mouse; pinned it stays pinned, measured from its stage.
                menu.addEntry(t("paste"), () -> {
                    double[] stage = clipboard.pin() == null ? null : stagePos(clipboard.pin());
                    DecorObject copy = clipboard.withId(freshId());
                    add(stage == null ? copy.withPin(null).withPos(gx, gy) : copy.withPos(gx - stage[0], gy - stage[1]));
                });
            }
        } else {
            menu.addEntry(t("edit"), () -> editMain(hit));
            menu.addEntry(t("duplicate"), () -> duplicate(hit));
            menu.addEntry(t("copy"), () -> clipboard = hit);
            menu.addSeparator();
            menu.addEntry(t("front"), () -> reorder(hit.id(), true));
            menu.addEntry(t("back"), () -> reorder(hit.id(), false));
            menu.addEntry(t(hit.layer() == DecorObject.Layer.BELOW_LINES ? "layer.to_above" : "layer.to_below"),
                    () -> edit(hit.id(), cur -> cur.withLayer(hit.layer() == DecorObject.Layer.BELOW_LINES
                            ? DecorObject.Layer.ABOVE_LINES : DecorObject.Layer.BELOW_LINES)));
            menu.addSeparator();
            if (hit.pin() == null) menu.addEntry(t("pin"), () -> startPick(PickTarget.PIN));
            else menu.addEntry(t("unpin"), () -> unpin(hit));
            menu.addSeparator();
            menu.addDangerEntry(t("delete"), () -> delete(hit.id()));
        }
        host.showContextMenu(menu, (int) mx, (int) my);
    }

    /** What "Edit" opens: the one thing that makes the object what it is. */
    public void editMain(DecorObject o) {
        switch (o.kind()) {
            case IMAGE -> host.openTexturePicker(tex -> edit(o.id(), cur -> cur.withTexture(tex)));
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
    public void renderOverlay(GuiGraphics g, Font font) {
        DecorObject o = selected();
        canvas.enableMapScissor(g);
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        if (o != null) {
            float[] c = centre(o);
            if (c != null) {
                double hw = o.w() * canvas.cellPx() / 2, hh = o.h() * canvas.cellPx() / 2;
                float[][] corners = {toScreen(o, c, -hw, -hh), toScreen(o, c, hw, -hh),
                        toScreen(o, c, hw, hh), toScreen(o, c, -hw, hh)};
                for (int i = 0; i < 4; i++) line(g, corners[i], corners[(i + 1) % 4]);
                float[] top = toScreen(o, c, 0, -hh);
                float[] knob = toScreen(o, c, 0, -hh - ROTATE_ARM);
                line(g, top, knob);
                box(g, knob, HANDLE + 1, SELECT);
                for (int hx = -1; hx <= 1; hx++) {
                    for (int hy = -1; hy <= 1; hy++) {
                        if (hx == 0 && hy == 0) continue;
                        box(g, toScreen(o, c, hx * hw, hy * hh), HANDLE, 0xFFFFFFFF);
                    }
                }
                if (o.pin() != null) {
                    double[] stage = stagePos(o.pin());
                    if (stage != null) {
                        line(g, new float[]{canvas.decorScreenX(stage[0]), canvas.decorScreenY(stage[1])}, c);
                    }
                }
            }
        }
        if (picking != null) {
            String hint = Component.translatable("editor.historystages.graph.decor.pick.hint").getString();
            int w = font.width(hint) + 12;
            int x = canvas.decorHintX() - w / 2, y = canvas.decorHintY();
            g.fill(x, y, x + w, y + 14, 0xE0101014);
            g.renderOutline(x, y, w, 14, SELECT);
            g.drawString(font, hint, x + 6, y + 3, 0xFFFFFFFF, false);
        }
        g.pose().popPose();
        g.disableScissor();
    }

    /** A one-pixel line as a single turned quad, so its length costs nothing. */
    private static void line(GuiGraphics g, float[] a, float[] b) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        g.pose().pushPose();
        g.pose().translate(a[0], a[1], 0);
        g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        g.pose().translate(0, -0.5f, 0);
        g.fill(0, 0, (int) Math.ceil(Math.hypot(dx, dy)), 1, SELECT);
        g.pose().popPose();
    }

    private static void box(GuiGraphics g, float[] p, int r, int color) {
        int x = Math.round(p[0]), y = Math.round(p[1]);
        g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, 0xFF000000);
        g.fill(x - r, y - r, x + r, y + r, color);
    }
}
