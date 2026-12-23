package net.bananemdnsa.historystages.client.editor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GroupSelectionTest {

    @Test
    void followsTheGroupWhenAnEarlierOneIsRemoved() {
        List<String> groups = new ArrayList<>(List.of("a", "b", "c"));
        groups.remove(0);
        assertEquals(1, GroupSelection.after(groups, "c", 2));
    }

    @Test
    void followsTheGroupWhenACopyIsInsertedBeforeIt() {
        String open = "b";
        assertEquals(2, GroupSelection.after(List.of("a", "copy", open), open, 1));
    }

    @Test
    void anEqualCopyIsNotTheOpenGroup() {
        String open = new String("same");
        assertEquals(1, GroupSelection.after(List.of(new String("same"), open), open, 0));
    }

    @Test
    void fallsBackToANeighbourWhenTheGroupIsGone() {
        assertEquals(1, GroupSelection.after(List.of("a", "b"), "gone", 2));
        assertEquals(0, GroupSelection.after(List.of("a", "b"), "gone", 0));
        assertEquals(0, GroupSelection.after(List.of(), "gone", 3));
        assertEquals(0, GroupSelection.after(List.of("a"), null, 0));
    }
}
