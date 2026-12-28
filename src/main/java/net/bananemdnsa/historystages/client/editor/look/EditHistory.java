package net.bananemdnsa.historystages.client.editor.look;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Undo and redo for an editor made of single values. A step holds the raw stored values, so a
 * setting that followed the base style follows it again instead of keeping a copy.
 */
final class EditHistory {

    static final int LIMIT = 100;
    /** Presses on the same setting closer together than this are one step. */
    private static final long MERGE_MS = 800;

    /** @param before may be null, as may {@code after}: a value that is not set at all */
    record Change(String key, String before, String after) {}

    enum Result { DONE, NOTHING, DISCARDED }

    /** @param values what to write back; empty unless {@code result} is DONE */
    record Travel(Result result, Map<String, String> values) {}

    private final Deque<List<Change>> undo = new ArrayDeque<>();
    private final Deque<List<Change>> redo = new ArrayDeque<>();
    /** The key the newest step may still grow by, or null. */
    private String openKey;
    private long openSince;

    void record(List<Change> changes, long nowMillis) {
        List<Change> step = new ArrayList<>();
        for (Change c : changes) if (!Objects.equals(c.before(), c.after())) step.add(c);
        if (step.isEmpty()) return;
        redo.clear();

        Change only = step.size() == 1 ? step.get(0) : null;
        if (only != null && only.key().equals(openKey) && nowMillis - openSince <= MERGE_MS && !undo.isEmpty()) {
            Change last = undo.peek().get(0);
            if (Objects.equals(last.after(), only.before())) {
                undo.pop();
                openSince = nowMillis;
                if (Objects.equals(last.before(), only.after())) openKey = null;
                else undo.push(List.of(new Change(only.key(), last.before(), only.after())));
                return;
            }
        }
        undo.push(List.copyOf(step));
        openKey = only == null ? null : only.key();
        openSince = nowMillis;
        while (undo.size() > LIMIT) undo.removeLast();
    }

    Travel undo(Function<String, String> current) {
        return travel(undo, redo, current, true);
    }

    Travel redo(Function<String, String> current) {
        return travel(redo, undo, current, false);
    }

    /**
     * A value that is no longer what this step left was changed by somebody else in the meantime.
     * Writing over it would wipe their change without a word, so the whole history goes instead.
     */
    private Travel travel(Deque<List<Change>> from, Deque<List<Change>> to,
                          Function<String, String> current, boolean backwards) {
        openKey = null;
        List<Change> step = from.peek();
        if (step == null) return new Travel(Result.NOTHING, Map.of());
        Map<String, String> values = new LinkedHashMap<>();
        for (Change c : step) {
            if (!Objects.equals(current.apply(c.key()), backwards ? c.after() : c.before())) {
                undo.clear();
                redo.clear();
                return new Travel(Result.DISCARDED, Map.of());
            }
            values.put(c.key(), backwards ? c.before() : c.after());
        }
        to.push(from.pop());
        return new Travel(Result.DONE, values);
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    /** What an undo would take back, or null. */
    List<Change> peekUndo() {
        return undo.peek();
    }

    List<Change> peekRedo() {
        return redo.peek();
    }
}
