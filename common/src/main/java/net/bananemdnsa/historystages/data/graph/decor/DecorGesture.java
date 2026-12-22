package net.bananemdnsa.historystages.data.graph.decor;

import java.util.ArrayList;
import java.util.List;

/**
 * One object being dragged, resized, turned or nudged. Only that object is held here; the rest
 * of the list is always taken from the current state, so a sync that lands halfway through
 * neither undoes the gesture nor loses what the sync brought.
 */
public final class DecorGesture {

    private final DecorObject origin;
    private DecorObject live;

    public DecorGesture(DecorObject origin) {
        this.origin = origin;
        this.live = origin;
    }

    public DecorObject origin() {
        return origin;
    }

    public DecorObject live() {
        return live;
    }

    public void update(DecorObject moved) {
        live = moved;
    }

    /** The current list as it would be without the gesture. */
    public List<DecorObject> before(List<DecorObject> current) {
        return replace(current, origin);
    }

    /** The current list with the gesture's result in it. */
    public List<DecorObject> after(List<DecorObject> current) {
        return replace(current, live);
    }

    /** The list with the object of the same id swapped out; unchanged when it is gone. */
    public static List<DecorObject> replace(List<DecorObject> list, DecorObject updated) {
        List<DecorObject> out = new ArrayList<>(list.size());
        for (DecorObject o : list) out.add(o.id().equals(updated.id()) ? updated : o);
        return out;
    }
}
