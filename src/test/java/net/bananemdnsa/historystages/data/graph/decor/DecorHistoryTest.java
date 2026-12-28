package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecorHistoryTest {

    private static List<DecorObject> list(String... ids) {
        return java.util.Arrays.stream(ids)
                .map(id -> DecorObject.image(id, 0, 0, 1, 1, "minecraft:textures/block/stone.png")).toList();
    }

    @Test
    void undoGivesTheStateBeforeAndRedoTheStateAfter() {
        DecorHistory h = new DecorHistory();
        h.record(list(), list("a"));
        assertEquals(list(), h.undo(list("a")).list());
        assertEquals(list("a"), h.redo(list()).list());
    }

    @Test
    void aNewStepClearsRedo() {
        DecorHistory h = new DecorHistory();
        h.record(list(), list("a"));
        h.undo(list("a"));
        h.record(list(), list("b"));
        assertFalse(h.canRedo());
        assertEquals(DecorHistory.Result.NOTHING, h.redo(list("b")).result());
    }

    @Test
    void theOldestStepIsDroppedAtTheLimit() {
        DecorHistory h = new DecorHistory();
        for (int i = 0; i <= DecorHistory.LIMIT; i++) h.record(list("s" + i), list("s" + (i + 1)));
        int undos = 0;
        List<DecorObject> now = list("s" + (DecorHistory.LIMIT + 1));
        for (DecorHistory.Travel back = h.undo(now); back.list() != null; back = h.undo(now)) {
            now = back.list();
            undos++;
        }
        assertEquals(DecorHistory.LIMIT, undos);
    }

    @Test
    void undoOnEmptyIsANoOp() {
        DecorHistory h = new DecorHistory();
        assertFalse(h.canUndo());
        assertEquals(DecorHistory.Result.NOTHING, h.undo(list()).result());
    }

    @Test
    void aStepThatChangesNothingIsNotRecorded() {
        DecorHistory h = new DecorHistory();
        h.record(list("a"), list("a"));
        assertFalse(h.canUndo());
    }

    @Test
    void anotherAdminsChangeIsNotOverwrittenByUndo() {
        DecorHistory h = new DecorHistory();
        h.record(list(), list("a"));
        assertEquals(DecorHistory.Result.DISCARDED, h.undo(list("a", "theirs")).result());
        assertFalse(h.canUndo());
    }

    @Test
    void anotherAdminsChangeIsNotOverwrittenByRedo() {
        DecorHistory h = new DecorHistory();
        h.record(list(), list("a"));
        h.undo(list("a"));
        assertEquals(DecorHistory.Result.DISCARDED, h.redo(list("theirs")).result());
        assertFalse(h.canRedo());
    }
}
