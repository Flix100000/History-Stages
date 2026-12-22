package net.bananemdnsa.historystages.data.graph.decor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Copied objects, remembered by where they stood on the map, so a stage that is gone does not matter. */
public final class DecorClipboard {

    private record Copy(DecorObject placed, String pin) {}

    private final List<Copy> copies;
    private final double midX, midY;

    private DecorClipboard(List<Copy> copies) {
        this.copies = copies;
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (Copy c : copies) {
            x0 = Math.min(x0, c.placed().x());
            y0 = Math.min(y0, c.placed().y());
            x1 = Math.max(x1, c.placed().x());
            y1 = Math.max(y1, c.placed().y());
        }
        midX = (x0 + x1) / 2;
        midY = (y0 + y1) / 2;
    }

    /** @param objects at least one */
    public static DecorClipboard of(List<DecorObject> objects, Function<String, double[]> stagePos) {
        List<Copy> out = new ArrayList<>();
        for (DecorObject o : objects) {
            double[] at = DecorLayout.position(o, stagePos);
            // A copy exists to be moved about, so it does not take the lock along.
            DecorObject free = o.withPin(null).withLocked(false);
            out.add(new Copy(at == null ? free : free.withPos(at[0], at[1]), o.pin()));
        }
        return new DecorClipboard(out);
    }

    /** The copies with their common middle at the given spot, pinned again where the stage exists. */
    public List<DecorObject> at(double x, double y, Function<String, double[]> stagePos) {
        return shifted(x - midX, y - midY, stagePos);
    }

    public List<DecorObject> shifted(double dx, double dy, Function<String, double[]> stagePos) {
        List<DecorObject> out = new ArrayList<>();
        for (Copy c : copies) {
            DecorObject o = c.placed().withPos(c.placed().x() + dx, c.placed().y() + dy);
            double[] stage = c.pin() == null ? null : stagePos.apply(c.pin());
            out.add(stage == null ? o : DecorLayout.pinKeepingPlace(o, c.pin(), stage));
        }
        return out;
    }

    public static List<DecorObject> withFreshIds(List<DecorObject> added, List<DecorObject> existing) {
        int n = 1;
        for (DecorObject o : existing) {
            if (!o.id().startsWith("d")) continue;
            try {
                n = Math.max(n, Integer.parseInt(o.id().substring(1)) + 1);
            } catch (NumberFormatException ignored) {
                // a hand-written id; it simply does not take part in the numbering
            }
        }
        List<DecorObject> out = new ArrayList<>();
        for (DecorObject o : added) out.add(o.withId("d" + n++));
        return out;
    }
}
