package net.bananemdnsa.historystages.client.editor.look;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditHistoryTest {

    private final EditHistory history = new EditHistory();
    private final Map<String, String> values = new HashMap<>();

    private static EditHistory.Change change(String key, String before, String after) {
        return new EditHistory.Change(key, before, after);
    }

    private void edit(long now, EditHistory.Change... changes) {
        for (EditHistory.Change c : changes) values.put(c.key(), c.after());
        history.record(Arrays.asList(changes), now);
    }

    private EditHistory.Result undo() {
        EditHistory.Travel t = history.undo(values::get);
        values.putAll(t.values());
        return t.result();
    }

    private EditHistory.Result redo() {
        EditHistory.Travel t = history.redo(values::get);
        values.putAll(t.values());
        return t.result();
    }

    @Test
    void undoRestoresNull() {
        edit(0, change("a", null, "1"));
        assertEquals(EditHistory.Result.DONE, undo());
        assertTrue(values.containsKey("a"));
        assertNull(values.get("a"));
        assertEquals(EditHistory.Result.NOTHING, undo());
    }

    @Test
    void redoAfterUndo() {
        edit(0, change("a", "1", "2"));
        undo();
        assertTrue(history.canRedo());
        assertEquals(EditHistory.Result.DONE, redo());
        assertEquals("2", values.get("a"));
        assertFalse(history.canRedo());
    }

    @Test
    void newEditDropsRedo() {
        edit(0, change("a", "1", "2"));
        undo();
        edit(5000, change("b", "1", "2"));
        assertFalse(history.canRedo());
    }

    @Test
    void quickStepsMerge() {
        edit(0, change("a", "1", "2"));
        edit(500, change("a", "2", "3"));
        edit(1000, change("a", "3", "4"));
        undo();
        assertEquals("1", values.get("a"));
        assertFalse(history.canUndo());
    }

    @Test
    void quickStepsBackToTheStartLeaveNothing() {
        edit(0, change("a", "1", "2"));
        edit(100, change("a", "2", "1"));
        assertFalse(history.canUndo());
    }

    @Test
    void slowStepsStaySeparate() {
        edit(0, change("a", "1", "2"));
        edit(801, change("a", "2", "3"));
        undo();
        assertEquals("2", values.get("a"));
    }

    @Test
    void differentKeysDoNotMerge() {
        edit(0, change("a", "1", "2"));
        edit(10, change("b", "1", "2"));
        undo();
        assertEquals("2", values.get("a"));
        assertEquals("1", values.get("b"));
    }

    @Test
    void editRightAfterUndoDoesNotMergeIntoTheOlderStep() {
        edit(0, change("a", "1", "2"));
        edit(900, change("a", "2", "3"));
        undo();
        edit(1000, change("a", "2", "5"));
        undo();
        assertEquals("2", values.get("a"));
    }

    @Test
    void resetIsOneStep() {
        edit(0, change("a", "1", "x"), change("b", "2", "y"));
        undo();
        assertEquals("1", values.get("a"));
        assertEquals("2", values.get("b"));
        assertFalse(history.canUndo());
    }

    @Test
    void foreignChangeDiscardsHistory() {
        edit(0, change("b", "1", "2"));
        edit(5000, change("a", "1", "2"));
        values.put("a", "foreign");
        assertEquals(EditHistory.Result.DISCARDED, undo());
        assertEquals("foreign", values.get("a"));
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
    }

    @Test
    void unchangedValueIsNoStep() {
        edit(0, change("a", "1", "1"));
        assertFalse(history.canUndo());
        edit(0, change("a", "1", "1"), change("b", "1", "2"));
        assertEquals(List.of(change("b", "1", "2")), history.peekUndo());
    }

    @Test
    void keepsHundredSteps() {
        for (int i = 0; i < 130; i++) edit(i * 1000L, change("a", "" + i, "" + (i + 1)));
        int steps = 0;
        while (undo() == EditHistory.Result.DONE) steps++;
        assertEquals(EditHistory.LIMIT, steps);
        assertEquals("30", values.get("a"));
    }
}
