package net.bananemdnsa.historystages.client.editor.check;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StageConflictsTest {

    @Test
    void stagesAfterFollowsChainsButNotEarlierStages() {
        Map<String, List<String>> requires = new LinkedHashMap<>();
        requires.put("stone", List.of());
        requires.put("iron", List.of("stone"));
        requires.put("diamond", List.of("iron"));
        requires.put("nether", List.of("diamond", "stone"));
        requires.put("side", List.of());

        assertEquals(Set.of("diamond", "nether"), StageConflicts.stagesAfter("iron", requires));
        assertTrue(StageConflicts.stagesAfter("nether", requires).isEmpty());
    }

    @Test
    void deadEndOnlyForSelfOrLaterStages() {
        Set<String> after = Set.of("diamond");
        assertEquals(List.of("iron", "diamond"),
                StageConflicts.deadEndBlockers("iron", List.of("stone", "iron", "diamond"), after));
        // Locked by an earlier stage only: reachable once that one is done.
        assertTrue(StageConflicts.deadEndBlockers("iron", List.of("stone"), after).isEmpty());
    }

    @Test
    void tagIsDeadOnlyWhenEveryMemberIsBlocked() {
        assertTrue(StageConflicts.tagDeadEndBlockers(List.of(List.of("iron"), List.of())).isEmpty());
        assertEquals(List.of("iron", "diamond"),
                StageConflicts.tagDeadEndBlockers(List.of(List.of("iron"), List.of("diamond", "iron"))));
        assertTrue(StageConflicts.tagDeadEndBlockers(List.of()).isEmpty());
    }

    @Test
    void duplicatesSkipInterchangeablePairs() {
        Map<String, List<String>> ids = new LinkedHashMap<>();
        ids.put("a", List.of("minecraft:apple"));
        ids.put("b", List.of("minecraft:apple"));
        ids.put("c", List.of("minecraft:apple", "minecraft:bread"));
        ids.put("d", List.of("minecraft:bread"));

        assertEquals(List.of("b", "c"),
                StageConflicts.alsoLockedIn("a", false, "minecraft:apple", ids, s -> s.equals("b")));
        // Both sides interchangeable: an OR group, not a duplicate.
        assertEquals(List.of("c"),
                StageConflicts.alsoLockedIn("a", true, "minecraft:apple", ids, s -> s.equals("b")));
    }
}
