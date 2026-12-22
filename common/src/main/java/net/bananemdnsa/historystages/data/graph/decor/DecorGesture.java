package net.bananemdnsa.historystages.data.graph.decor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Objects being dragged, resized, turned, nudged or recoloured. Only those are held here; the rest
 * of the list is always taken from the current state, so a sync that lands halfway through
 * neither undoes the gesture nor loses what the sync brought.
 */
public final class DecorGesture {

    private final List<DecorObject> origins;
    private List<DecorObject> live;

    public DecorGesture(DecorObject origin) {
        this(List.of(origin));
    }

    /** @param origins at least one object */
    public DecorGesture(List<DecorObject> origins) {
        this.origins = List.copyOf(origins);
        this.live = this.origins;
    }

    /** The first object, the one a drag was started on. */
    public DecorObject origin() {
        return origins.get(0);
    }

    public DecorObject live() {
        return live.get(0);
    }

    public List<String> ids() {
        return origins.stream().map(DecorObject::id).toList();
    }

    public void update(DecorObject moved) {
        live = List.of(moved);
    }

    /** Changes every object, each from the state it had when the gesture began. */
    public void updateAll(UnaryOperator<DecorObject> change) {
        live = origins.stream().map(change).toList();
    }

    /** Changes every object further, from where the gesture has brought it. */
    public void advance(UnaryOperator<DecorObject> change) {
        live = live.stream().map(change).toList();
    }

    /** The current list as it would be without the gesture. */
    public List<DecorObject> before(List<DecorObject> current) {
        return replaceAll(current, origins);
    }

    /** The current list with the gesture's result in it. */
    public List<DecorObject> after(List<DecorObject> current) {
        return replaceAll(current, live);
    }

    /** The list with the object of the same id swapped out; unchanged when it is gone. */
    public static List<DecorObject> replace(List<DecorObject> list, DecorObject updated) {
        return replaceAll(list, List.of(updated));
    }

    private static List<DecorObject> replaceAll(List<DecorObject> list, List<DecorObject> updated) {
        Map<String, DecorObject> byId = new HashMap<>();
        for (DecorObject u : updated) byId.put(u.id(), u);
        List<DecorObject> out = new ArrayList<>(list.size());
        for (DecorObject o : list) out.add(byId.getOrDefault(o.id(), o));
        return out;
    }
}
