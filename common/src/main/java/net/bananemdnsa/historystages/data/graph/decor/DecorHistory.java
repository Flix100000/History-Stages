package net.bananemdnsa.historystages.data.graph.decor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Undo/redo for the decoration layer, kept apart from the layout history so Ctrl+Z in the
 * decoration mode never moves a stage. A step is the whole list before and after: a save sends
 * the whole list anyway, and 512 small records are cheap to keep a hundred times.
 */
public final class DecorHistory {

    public static final int LIMIT = 100;

    /** One per client, so it survives closing the graph. */
    public static final DecorHistory CLIENT = new DecorHistory();

    private record Step(List<DecorObject> before, List<DecorObject> after) {}

    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();

    public void record(List<DecorObject> before, List<DecorObject> after) {
        if (before.equals(after)) return;
        undo.push(new Step(List.copyOf(before), List.copyOf(after)));
        if (undo.size() > LIMIT) undo.removeLast();
        redo.clear();
    }

    public enum Result { DONE, NOTHING, DISCARDED }

    /** {@code list} is what to show and save now; null unless {@code DONE}. */
    public record Travel(Result result, List<DecorObject> list) {}

    public Travel undo(List<DecorObject> current) {
        return travel(undo, redo, current, true);
    }

    public Travel redo(List<DecorObject> current) {
        return travel(redo, undo, current, false);
    }

    /**
     * If the list no longer looks the way this step left it, another admin or a reload changed it
     * in the meantime. Going back would delete that without a word, so the history goes instead.
     */
    private Travel travel(Deque<Step> from, Deque<Step> to, List<DecorObject> current, boolean backwards) {
        Step step = from.peek();
        if (step == null) return new Travel(Result.NOTHING, null);
        if (!(backwards ? step.after() : step.before()).equals(current)) {
            clear();
            return new Travel(Result.DISCARDED, null);
        }
        from.pop();
        to.push(step);
        return new Travel(Result.DONE, backwards ? step.before() : step.after());
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void clear() {
        undo.clear();
        redo.clear();
    }
}
