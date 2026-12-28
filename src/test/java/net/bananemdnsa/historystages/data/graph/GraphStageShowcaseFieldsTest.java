package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The per-stage {@code subtitle} and {@code entityIcon} of graph_stages.json (6.4.0). */
class GraphStageShowcaseFieldsTest {

    private static final String FILE = """
            {
              "global": {
                "boss": { "subtitle": "&oInterlude Boss!", "entityIcon": "minecraft:wither", "description": "Big." }
              },
              "individual": {}
            }
            """;

    @Test
    void readsBothFields() {
        GraphStageData.Snapshot snap = GraphStageData.fromJson(FILE);
        assertEquals("&oInterlude Boss!", snap.subtitle("boss", false));
        assertEquals("minecraft:wither", snap.entityIcon("boss", false));
        assertNull(snap.subtitle("nobody", false));
        assertNull(snap.entityIcon("nobody", true));
    }

    @Test
    void withSubtitleSetsAndClears() {
        GraphStageData.Snapshot snap = GraphStageData.fromJson("{}").withSubtitle("a", false, "Boss");
        assertEquals("Boss", snap.subtitle("a", false));

        GraphStageData.Snapshot cleared = snap.withSubtitle("a", false, "  ");
        assertNull(cleared.subtitle("a", false));
        assertFalse(cleared.tree(false).containsKey("a"), "an entry left with nothing is dropped");
    }

    @Test
    void withEntityIconRoundTripsThroughTheFile() {
        GraphStageData.Snapshot snap = GraphStageData.fromJson("{}").withEntityIcon("a", true, "minecraft:blaze");
        GraphStageData.Snapshot back = GraphStageData.fromJson(GraphStageData.toJson(snap));
        assertEquals("minecraft:blaze", back.entityIcon("a", true));

        assertNull(back.withEntityIcon("a", true, null).entityIcon("a", true));
    }

    @Test
    void anEntryWithOnlyASubtitleIsNotEmpty() {
        GraphStageData.Entry entry = new GraphStageData.Entry();
        entry.subtitle = "x";
        assertFalse(entry.isEmpty());
        GraphStageData.Entry creature = new GraphStageData.Entry();
        creature.entityIcon = "minecraft:wither";
        assertFalse(creature.isEmpty());
    }

    @Test
    void everyOtherEditKeepsBothFields() {
        GraphStageData.Snapshot snap = GraphStageData.fromJson(FILE);
        StageStyle style = new StageStyle();
        style.shape = "CIRCLE";
        GraphStageData.Entry source = new GraphStageData.Entry();
        source.style = style;

        List<GraphStageData.Snapshot> edited = List.of(
                snap.withDescription("boss", false, "Other."),
                snap.withStyle("boss", false, source),
                snap.withStyle("boss", false, new GraphStageData.Entry()),
                snap.withHiddenFrom("boss", false, List.of("global:a")),
                snap.withAssignedPreset("boss", false, null),
                snap.withSubtitle("boss", false, "&oInterlude Boss!"),
                snap.withEntityIcon("boss", false, "minecraft:wither"));
        for (GraphStageData.Snapshot s : edited) {
            assertEquals("&oInterlude Boss!", s.subtitle("boss", false));
            assertEquals("minecraft:wither", s.entityIcon("boss", false));
        }
        assertEquals("Big.", snap.withSubtitle("boss", false, "New").description("boss", false));
    }

    @Test
    void theStyleWireFormCarriesNeitherField() {
        GraphStageData.Entry entry = GraphStageData.entryFromJson(
                "{\"subtitle\":\"x\",\"entityIcon\":\"minecraft:wither\",\"style\":{\"shape\":\"CIRCLE\"}}");
        assertNull(entry.subtitle, "the style packet has no permission story for text");
        assertNull(entry.entityIcon);
        assertEquals("CIRCLE", entry.style.shape);
        assertFalse(GraphStageData.entryToJson(GraphStageData.fromJson(FILE).tree(false).get("boss")).contains("Interlude"));
    }
}
