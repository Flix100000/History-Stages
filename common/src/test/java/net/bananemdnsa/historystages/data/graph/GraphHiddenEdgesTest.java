package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GraphHiddenEdgesTest {

    private static GraphStageData.Snapshot hiding(String stageId, boolean individual, String... keys) {
        return GraphStageData.Snapshot.empty().withHiddenFrom(stageId, individual, List.of(keys));
    }

    @Test
    void aHiddenPrerequisiteIsReadFromTheFile() {
        GraphStageData.Snapshot snap = GraphStageData.fromJson("""
                { "global": { "iron_age": { "hiddenFrom": ["g:stone_age"] } }, "individual": {} }
                """);

        assertTrue(snap.isEdgeHidden("g:stone_age", "iron_age", false));
        assertFalse(snap.isEdgeHidden("g:copper_age", "iron_age", false));
        assertFalse(snap.isEdgeHidden("g:stone_age", "iron_age", true), "the trees are separate");
    }

    @Test
    void savingAStyleKeepsTheHiddenLines() {
        GraphStageData.Entry style = new GraphStageData.Entry();
        style.style = new StageStyle();
        style.style.shape = "STAR";

        GraphStageData.Snapshot snap = hiding("iron_age", false, "g:stone_age")
                .withStyle("iron_age", false, style);

        assertTrue(snap.isEdgeHidden("g:stone_age", "iron_age", false));
        assertEquals("STAR", snap.style("iron_age", false).shape);
    }

    @Test
    void editingTheDescriptionKeepsTheHiddenLines() {
        GraphStageData.Snapshot snap = hiding("iron_age", false, "g:stone_age")
                .withDescription("iron_age", false, "Text");

        assertTrue(snap.isEdgeHidden("g:stone_age", "iron_age", false));
    }

    @Test
    void assigningAndDeletingAPresetKeepsTheHiddenLines() {
        GraphStageData.Preset preset = new GraphStageData.Preset();
        preset.name = "Boss";
        GraphStageData.Snapshot snap = hiding("iron_age", false, "g:stone_age")
                .withPreset("boss", preset)
                .withAssignedPreset("iron_age", false, "boss");
        assertTrue(snap.isEdgeHidden("g:stone_age", "iron_age", false));

        snap = snap.withoutPreset("boss");
        assertTrue(snap.isEdgeHidden("g:stone_age", "iron_age", false));
    }

    @Test
    void showingEveryLineAgainDropsAnEntryWithNothingElse() {
        GraphStageData.Snapshot snap = hiding("iron_age", false, "g:stone_age")
                .withHiddenFrom("iron_age", false, List.of());

        assertFalse(snap.tree(false).containsKey("iron_age"));
    }

    @Test
    void sanitiserKeepsOnlyValidKeysOnceEach() {
        assertEquals(List.of("g:a", "i:d"),
                GraphStageData.sanitizeHiddenFrom(List.of("g:a", "g:a", "x:b", "g:../c", "i:d")));
        assertEquals(List.of(), GraphStageData.sanitizeHiddenFrom(null));
    }

    @Test
    void sanitiserCapsTheList() {
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 300; i++) many.add("g:stage_" + i);

        assertEquals(GraphStageData.MAX_HIDDEN_FROM, GraphStageData.sanitizeHiddenFrom(many).size());
        assertEquals(256, GraphStageData.MAX_HIDDEN_FROM);
    }

    @Test
    void junkInAHandEditedFileIsDroppedOnLoad() {
        GraphStageData.Snapshot snap = GraphStageData.fromJson("""
                { "global": { "iron_age": { "hiddenFrom": ["g:stone_age", "../evil", "g:stone_age"] } } }
                """);

        assertEquals(List.of("g:stone_age"), snap.tree(false).get("iron_age").hiddenFrom);
    }

    @Test
    void anIndividualStageCanHideAGlobalPrerequisiteAcrossASaveRoundTrip() {
        GraphStageData.Snapshot snap = GraphStageData.fromJson(GraphStageData.toJson(
                hiding("iron_age", true, "g:stone_age")));

        assertTrue(snap.isEdgeHidden("g:stone_age", "iron_age", true));
    }

    @Test
    void severalStagesChangeInOneStep() {
        GraphStageData.Snapshot snap = hiding("steel", false, "g:other").withHiddenFrom(List.of(
                new GraphStageData.HiddenEdges("steel", false, List.of("g:other", "g:iron")),
                new GraphStageData.HiddenEdges("rails", true, List.of("g:iron"))));

        assertTrue(snap.isEdgeHidden("g:iron", "steel", false));
        assertTrue(snap.isEdgeHidden("g:other", "steel", false));
        assertTrue(snap.isEdgeHidden("g:iron", "rails", true));
    }

    @Test
    void copyingAStyleDoesNotCarryHiddenLines() {
        GraphStageData.Entry entry = hiding("iron_age", false, "g:stone_age").tree(false).get("iron_age");

        assertNull(entry.copyStyles().hiddenFrom);
    }
}
